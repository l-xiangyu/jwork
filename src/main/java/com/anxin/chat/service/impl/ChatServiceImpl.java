package com.anxin.chat.service.impl;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.engine.AgentEngine;
import com.anxin.agent.engine.AgentRunRequest;
import com.anxin.agent.engine.EngineResult;
import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.loader.AgentLoader;
import com.anxin.chat.service.IChatService;
import com.anxin.chat.support.ChatAttachmentTurnSupport;
import com.anxin.chat.support.ChatHistoryAssembler;
import com.anxin.chat.support.ChatMcpContextTurnSupport;
import com.anxin.chat.support.ChatSkillTurnSupport;
import com.anxin.chat.support.ChatTurnPersistence;
import com.anxin.chat.support.SseEventBridge;
import com.anxin.auth.utils.UserUtils;
import com.anxin.auth.security.LoginUser;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.mcp.host.McpElicitationRegistry;
import com.anxin.mcp.host.McpSamplingRegistry;
import com.anxin.message.domain.vo.ProjectMessageVO;
import com.anxin.message.service.IProjectMessageService;
import com.anxin.project.mapper.AiChatProjectMapper;
import com.anxin.project.support.ProjectAccess;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 聊天编排实现：选员工 → 落库 → 引擎 run → SSE；interrupt / answer 直调引擎。
 */
@Service
public class ChatServiceImpl implements IChatService {

    /** SSE 超时：覆盖 ask_user 等待 + LLM 超时，0 表示不超时由 Spring 管理 */
    private static final long SSE_TIMEOUT_MS = 0L;

    private final AgentEngine agentEngine;
    private final AgentLoader agentLoader;
    private final IProjectMessageService messageService;
    private final AiChatProjectMapper projectMapper;
    private final ObjectMapper objectMapper;
    private final ChatSkillTurnSupport skillTurnSupport;
    private final ChatAttachmentTurnSupport attachmentTurnSupport;
    private final ChatMcpContextTurnSupport mcpContextTurnSupport;
    private final McpElicitationRegistry mcpElicitationRegistry;
    private final McpSamplingRegistry mcpSamplingRegistry;
    private final ExecutorService chatExecutor;

    /**
     * 构造注入依赖，并创建聊天专用线程池。
     */
    public ChatServiceImpl(AgentEngine agentEngine,
                           AgentLoader agentLoader,
                           IProjectMessageService messageService,
                           AiChatProjectMapper projectMapper,
                           ObjectMapper objectMapper,
                           ChatSkillTurnSupport skillTurnSupport,
                           ChatAttachmentTurnSupport attachmentTurnSupport,
                           ChatMcpContextTurnSupport mcpContextTurnSupport,
                           McpElicitationRegistry mcpElicitationRegistry,
                           McpSamplingRegistry mcpSamplingRegistry) {
        this.agentEngine = agentEngine;
        this.agentLoader = agentLoader;
        this.messageService = messageService;
        this.projectMapper = projectMapper;
        this.objectMapper = objectMapper;
        this.skillTurnSupport = skillTurnSupport;
        this.attachmentTurnSupport = attachmentTurnSupport;
        this.mcpContextTurnSupport = mcpContextTurnSupport;
        this.mcpElicitationRegistry = mcpElicitationRegistry;
        this.mcpSamplingRegistry = mcpSamplingRegistry;
        this.chatExecutor = Executors.newCachedThreadPool(new ThreadFactory() {
            private final AtomicInteger seq = new AtomicInteger();

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "chat-engine-" + seq.incrementAndGet());
                t.setDaemon(true);
                return t;
            }
        });
    }

    @Override
    public SseEmitter chat(Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String projectId = firstNonBlank(asString(body.get("project_id")), asString(body.get("projectId")));
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "project_id 不能为空");
        }
        projectId = projectId.trim();
        requireOwnedProject(projectId);
        // 引擎在 chat-engine 线程跑；开聊时固定主体，异步落库须带回 SecurityContext
        LoginUser loginUser = UserUtils.getLoginUser();
        if (loginUser == null) {
            throw new ServiceException(401, "未登录");
        }

        String message = asString(body.get("message"));
        if (message == null || message.isBlank()) {
            throw new ServiceException(400, "message 不能为空");
        }
        message = message.trim();

        String skill = firstNonBlank(asString(body.get("skill")), "");
        String model = firstNonBlank(asString(body.get("model")), Config.LLM_MODEL);
        // 选员工只看用户原话；附件消化挪到 SSE 建立之后，以便推送「文档识别」进度
        AgentConfig agentConfig = resolveAgent(skill, message);
        List<ChatMessage> history = resolveHistory(projectId, body);
        ChatSkillTurnSupport.ParsedMentions mentions = skillTurnSupport.parseMentions(
                body.get("mentions"), body.get("mcp_servers"));
        final Object attachmentsRaw = body.get("attachments");
        final Object mentionsRaw = body.get("mentions");
        final Object mcpContextRaw = body.get("mcp_context");
        final boolean internetSearchEnabled = parseInternetSearch(body);

        final String pid = projectId;
        final String userMessage = message;
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        java.util.concurrent.atomic.AtomicReference<ChatTurnPersistence> persistenceRef =
                new java.util.concurrent.atomic.AtomicReference<>();
        SseEventBridge bridge = new SseEventBridge(emitter, objectMapper, (event, data) -> {
            ChatTurnPersistence p = persistenceRef.get();
            if (p != null) {
                p.onEngineEvent(event, data);
            }
        });
        emitter.onCompletion(bridge::markClosed);
        emitter.onTimeout(() -> {
            bridge.markClosed();
            agentEngine.interrupt(pid);
        });
        emitter.onError(ex -> bridge.markClosed());

        executeChatAsync(loginUser, () -> {
            ChatTurnPersistence persistence = null;
            try {
                // 先挂进度通道，再消化附件（OCR 慢时前端已能收到 stage）
                com.anxin.agent.support.stage.StageProgress.bind(bridge::onEvent);
                ChatAttachmentTurnSupport.AttachPrepareResult attachResult;
                try {
                    attachResult = attachmentTurnSupport.prepare(pid, attachmentsRaw, mentionsRaw);
                } finally {
                    com.anxin.agent.support.stage.StageProgress.unbind();
                }

                String messageForModel = userMessage;
                if (attachResult.injectSuffix() != null && !attachResult.injectSuffix().isBlank()) {
                    messageForModel = userMessage + attachResult.injectSuffix();
                }
                String mcpCtxSuffix = mcpContextTurnSupport.prepareInjectSuffix(agentConfig, mcpContextRaw);
                if (mcpCtxSuffix != null && !mcpCtxSuffix.isBlank()) {
                    messageForModel = messageForModel + mcpCtxSuffix;
                }

                persistence = ChatTurnPersistence.start(
                        messageService, pid, userMessage, agentConfig.getCode(), model,
                        attachResult.boundAttachments());
                persistenceRef.set(persistence);

                AgentRunRequest request = new AgentRunRequest();
                request.setProjectId(pid);
                request.setAgentConfig(agentConfig);
                request.setUserMessage(messageForModel);
                request.setModel(model);
                request.setHistory(history);
                request.setListener(bridge);
                request.setUserId(loginUser.getUserId());
                request.setSessionId(loginUser.getSessionId());
                request.setInternetSearchEnabled(internetSearchEnabled);

                String capabilityError = skillTurnSupport.prepareSkillTurn(request, agentConfig, mentions);
                if (capabilityError != null) {
                    bridge.onEvent("content", Map.of("content", capabilityError));
                    bridge.onEvent("done", Map.of("content", capabilityError));
                    persistence.onEngineEvent("done", Map.of("content", capabilityError));
                    return;
                }

                final List<String> skillNotices = request.getSkillNotices() != null
                        ? new ArrayList<>(request.getSkillNotices()) : List.of();
                if (!skillNotices.isEmpty()) {
                    bridge.onEvent("content", Map.of("content", String.join("\n", skillNotices)));
                }

                EngineResult result = agentEngine.run(request);
                if (result != null && result.getStatus() == EngineResult.Status.ERROR
                        && !bridge.isClosed()) {
                    persistence.onEngineEvent("error",
                            Map.of("message", result.getErrorMessage() != null
                                    ? result.getErrorMessage() : "error"));
                }
            } catch (Exception e) {
                LogUtils.error("[chat] 引擎运行异常 projectId=" + pid, e);
                try {
                    bridge.onEvent("error", Map.of("message", String.valueOf(e.getMessage())));
                } catch (Exception ignored) {
                    // ignore
                }
            } finally {
                com.anxin.agent.support.stage.StageProgress.unbind();
                bridge.markClosed();
                try {
                    emitter.complete();
                } catch (Exception e) {
                    LogUtils.warn("[chat] SSE complete 失败 projectId={}: {}", pid, e.getMessage());
                }
            }
        });
        return emitter;
    }

    /**
     * 在 chat-engine 线程恢复登录主体，避免异步 upsert 读不到 SecurityContext。
     */
    private void executeChatAsync(LoginUser loginUser, Runnable task) {
        chatExecutor.execute(() -> {
            try {
                SecurityContext ctx = SecurityContextHolder.createEmptyContext();
                ctx.setAuthentication(new UsernamePasswordAuthenticationToken(
                        loginUser, null, loginUser.getAuthorities()));
                SecurityContextHolder.setContext(ctx);
                task.run();
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
    }

    @Override
    public void interrupt(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "project_id 不能为空");
        }
        ProjectAccess.requireAccessibleProject(projectMapper, projectId.trim());
        agentEngine.interrupt(projectId.trim());
        mcpElicitationRegistry.cancelByProject(projectId.trim());
        mcpSamplingRegistry.cancelByProject(projectId.trim());
    }

    @Override
    public boolean answer(String askId, String answer) {
        if (askId == null || askId.isBlank()) {
            throw new ServiceException(400, "askId 不能为空");
        }
        // 须登录；resume 内校验 askOwner == 当前用户，防他人代答
        String userId = UserUtils.getUserId();
        try {
            return agentEngine.resume(askId.trim(), answer != null ? answer : "", userId);
        } catch (SecurityException e) {
            throw new ServiceException(403, e.getMessage() != null ? e.getMessage() : "无权回答该提问");
        }
    }

    private AgentConfig resolveAgent(String skill, String userMessage) {
        if (skill != null && !skill.isBlank()) {
            AgentConfig config = agentLoader.getAgent(skill.trim());
            if (config != null) {
                return config;
            }
            LogUtils.warn("[chat] skill={} 未找到启用员工，改用 detectAgent", skill);
        }
        String code = agentLoader.detectAgent(userMessage);
        AgentConfig config = agentLoader.getAgent(code);
        if (config == null) {
            throw new ServiceException(500, "无法加载员工配置 code=" + code);
        }
        return config;
    }

    /**
     * 组装本轮送进引擎的「历史消息」。
     *
     * <p><b>为什么优先读库、不优先前端 history：</b>
     * 前端 {@code buildHistory} 为了省事往往只带 user/assistant 文字，把 tool 全扔了。
     * 下一轮模型就看不到上次 http_request 的真实 url，容易猜接口。
     * 库里按 seq 存了完整 tool 行，用 {@link ChatHistoryAssembler} 还原成 LLM 标准格式才对。
     *
     * <p>仅当库里还没有任何消息时（极少见），才退回请求体里的 history 兜底。
     */
    @SuppressWarnings("unchecked")
    private List<ChatMessage> resolveHistory(String projectId, Map<String, Object> body) {
        // 1) 权威来源：本项目已落库的全部消息（含 tool）
        List<ProjectMessageVO> rows = messageService.loadMessages(projectId);
        if (rows != null && !rows.isEmpty()) {
            // 拆开的落库行 → assistant(tool_calls) + tool 结果 + 最终正文
            return ChatHistoryAssembler.assemble(rows);
        }
        // 2) 库空：才用客户端带来的 history（兼容极端空会话）
        Object raw = body.get("history");
        if (raw instanceof List<?> list && !list.isEmpty()) {
            List<ChatMessage> fromReq = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    // 把 {role, content, ...} 转成引擎 ChatMessage
                    ChatMessage cm = fromHistoryMap((Map<String, Object>) m);
                    if (cm != null) {
                        fromReq.add(cm);
                    }
                }
            }
            if (!fromReq.isEmpty()) {
                return fromReq;
            }
        }
        // 3) 真没有历史：首轮对话
        return new ArrayList<>();
    }

    /**
     * 把请求体里单条 history Map 转成 {@link ChatMessage}（仅库空时的兜底路径）。
     * 支持 user / assistant / tool 三种 role。
     */
    private static ChatMessage fromHistoryMap(Map<String, Object> m) {
        // role 必填，没有就丢弃这条
        String role = asString(m.get("role"));
        if (role == null) {
            return null;
        }
        // content 允许空串（例如只有 tool_calls 的 assistant）
        String content = asString(m.get("content"));
        if (content == null) {
            content = "";
        }
        String r = role.trim().toLowerCase();
        return switch (r) {
            case "user" -> ChatMessage.user(content);
            case "assistant" -> {
                ChatMessage msg = ChatMessage.assistant(content);
                // 思考内容字段名兼容 snake / camel
                String reasoning = firstNonBlank(asString(m.get("reasoning_content")), asString(m.get("reasoningContent")));
                if (reasoning != null) {
                    msg.setReasoningContent(reasoning);
                }
                yield msg;
            }
            case "tool" -> ChatMessage.toolResult(
                    // tool_call_id 对不上时模型协议会乱，尽量带上
                    firstNonBlank(asString(m.get("tool_call_id")), asString(m.get("toolCallId")),
                            java.util.UUID.randomUUID().toString()),
                    firstNonBlank(asString(m.get("name")), "tool"),
                    content);
            default -> null;
        };
    }

    private void requireOwnedProject(String projectId) {
        ProjectAccess.requireAccessibleProject(projectMapper, projectId);
    }

    /**
     * 解析对话「联网搜索」勾选：internet_search / internetSearch。
     * 未传时使用 {@link Config#INTERNET_SEARCH_DEFAULT}（默认开启）。
     */
    private static boolean parseInternetSearch(Map<String, Object> body) {
        if (body == null) {
            return Config.INTERNET_SEARCH_DEFAULT;
        }
        Object raw = body.get("internet_search");
        if (raw == null) {
            raw = body.get("internetSearch");
        }
        if (raw == null) {
            return Config.INTERNET_SEARCH_DEFAULT;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) {
            return Config.INTERNET_SEARCH_DEFAULT;
        }
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
