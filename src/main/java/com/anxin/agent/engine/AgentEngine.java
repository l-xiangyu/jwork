package com.anxin.agent.engine;

import com.anxin.agent.context.AskUserPauseRegistry;
import com.anxin.agent.context.ChatInterruptRegistry;
import com.anxin.agent.context.EngineEventListener;
import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.llm.LlmAbortedException;
import com.anxin.agent.llm.LlmFactory;
import com.anxin.agent.llm.LlmProvider;
import com.anxin.agent.llm.LlmResponse;
import com.anxin.agent.llm.LlmStreamListener;
import com.anxin.agent.tool.ToolContextKeys;
import com.anxin.agent.tool.ToolDefinition;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.agent.tool.ToolRegistry;
import com.anxin.agent.turn.TurnContext;
import com.anxin.agent.turn.TurnToolDefinition;
import com.anxin.agent.turn.TurnToolRoute;
import com.anxin.agent.turn.TurnToolSource;
import com.anxin.agent.turn.TurnToolsJson;
import com.anxin.approval.domain.ApprovalStatus;
import com.anxin.approval.service.IApprovalService;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.skill.domain.vo.SkillMarketItemVO;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * ReAct Agent 引擎（核心完善：含 LLM token 流经 Listener 推送）。
 * <p>
 * 入口：{@link #run} / {@link #resume} / {@link #interrupt}；事件经 {@link EngineEventListener} 回调。
 */
@Component
public class AgentEngine {

    /** 运行时时间固定东八区；每轮注入，避免模型臆造「今天」。 */
    private static final ZoneId RUNTIME_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter RUNTIME_TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SELF_CHECK_HINT = """
            
            <agent_runtime_rules>
            1. 你能自行解决的问题不要问用户；没有依据、不能猜的关键事实/选择必须调用 ask_user。
            2. ask_user（对齐 Cursor 一问一答）：
               - 优先用 questions 数组：每项一个 prompt/question + 可选 options + multi/allowMultiple；多项时系统会依次弹窗。
               - 单题可用 question+options+multi；严禁把多问编号清单（1. 2. 3.）塞进单个 question。
               - 封闭/半封闭题必须把短选项放在 options（禁止写进正文）；只需一项 multi=false（默认），可多选 multi=true；开放题可不带 options。
               - 缺多项时：每次只问一题，或一次传 questions 多元素；答完再继续。
            3. 给出最终答案前请短自检：依据是否充分、是否误用工具、是否遗漏必问项、是否违规合并多问。
            4. 工作区文件请用相对路径（如 报告/初稿.md），不要假设绝对磁盘路径。
            </agent_runtime_rules>
            """;

    private final LlmFactory llmFactory;
    private final ToolRegistry toolRegistry;
    private final ChatInterruptRegistry interruptRegistry;
    private final AskUserPauseRegistry askUserPauseRegistry;
    private final RateLimiter rateLimiter;
    private final ContextCompressor contextCompressor;
    private final AuditWriter auditWriter;
    private final IApprovalService approvalService;
    private final List<TurnToolSource> turnToolSources;
    private final ObjectMapper objectMapper;

    /**
     * 构造引擎，注入 LLM、工具、中断/暂停、限流、压缩、审计、审批与本轮 tools 扩展点。
     */
    public AgentEngine(LlmFactory llmFactory,
                       ToolRegistry toolRegistry,
                       ChatInterruptRegistry interruptRegistry,
                       AskUserPauseRegistry askUserPauseRegistry,
                       RateLimiter rateLimiter,
                       ContextCompressor contextCompressor,
                       AuditWriter auditWriter,
                       IApprovalService approvalService,
                       List<TurnToolSource> turnToolSources,
                       ObjectMapper objectMapper) {
        this.llmFactory = llmFactory;
        this.toolRegistry = toolRegistry;
        this.interruptRegistry = interruptRegistry;
        this.askUserPauseRegistry = askUserPauseRegistry;
        this.rateLimiter = rateLimiter;
        this.contextCompressor = contextCompressor;
        this.auditWriter = auditWriter;
        this.approvalService = approvalService;
        this.turnToolSources = turnToolSources != null ? turnToolSources : List.of();
        this.objectMapper = objectMapper;
    }

    /**
     * 启动 ReAct 循环：LLM 推理 → 工具执行 → 直至无 tool_call 或异常/中断。
     *
     * @param request 含 agentConfig、历史、用户消息、模型与事件监听
     * @return 终态结果（DONE / ABORTED / ERROR）及消息历史
     */
    public EngineResult run(AgentRunRequest request) {
        EngineResult result = new EngineResult();
        if (request == null || request.getAgentConfig() == null) {
            result.setStatus(EngineResult.Status.ERROR);
            result.setErrorMessage("AgentRunRequest/agentConfig 不能为空");
            return result;
        }
        String projectId = request.getProjectId() != null ? request.getProjectId().trim() : "";
        EngineEventListener listener = request.getListener();
        // 新会话清除旧中断标记，并绑定当前线程便于工具内检查
        interruptRegistry.clear(projectId);
        interruptRegistry.bind(projectId);
        TurnContext turnCtx = new TurnContext(request, projectId + "-" + UUID.randomUUID());
        Map<String, TurnToolRoute> turnRoutes = new LinkedHashMap<>();
        try {
            List<ChatMessage> messages = buildMessages(request);
            result.setMessages(messages);
            String model = (request.getModel() != null && !request.getModel().isBlank())
                    ? request.getModel().trim() : Config.LLM_MODEL;
            List<String> allowedTools = toolRegistry.filterImplemented(request.getAgentConfig().getTools());
            allowedTools = applyInternetSearchGate(allowedTools, request.isInternetSearchEnabled());
            allowedTools = applyCorpusDigestToolGate(allowedTools);
            List<TurnToolDefinition> extraDefs = collectExtraTools(turnCtx, turnRoutes);
            String toolsJson = TurnToolsJson.merge(
                    toolRegistry.buildToolsJson(allowedTools), extraDefs, objectMapper);
            LlmProvider provider = llmFactory.resolve(model);
            LlmFactory.ProviderCredentials cred = llmFactory.credentialsFor(model);

            int step = 0;
            int errorRetry = 0;
            long errorWaitTotal = 0L;
            while (true) {
                step++;
                result.setSteps(step);
                // 供匿名 streamListener 捕获：本步序号写入 thinking / thinking_done
                final int stepNo = step;
                emit(listener, "step", Map.of("step", stepNo));

                if (checkAbort(projectId, result, listener)) {
                    return result;
                }
                rateLimiter.acquire();
                if (checkAbort(projectId, result, listener)) {
                    return result;
                }

                boolean compressed = contextCompressor.compressIfNeeded(messages);
                if (compressed) {
                    emit(listener, "history", Map.of(
                            "messages", messages.size(),
                            "tokens", contextCompressor.estimateTokens(messages),
                            "compressed", true));
                }

                LlmResponse response;
                try {
                    /*
                     * 将 Provider 流式回调转成引擎 SSE 事件。
                     * 思考按「本步」推送（带 step），不再跨步拼接，避免后段覆盖前段。
                     * 工具名/参数增量通用下发，不按工具名分支。
                     */
                    LlmStreamListener streamListener = new LlmStreamListener() {
                        @Override
                        public void onThinking(String cumulativeReasoning) {
                            // 只推本步累计，不与前序步骤拼接——UI/落库按段留痕
                            if (cumulativeReasoning == null || cumulativeReasoning.isBlank()) {
                                return;
                            }
                            emit(listener, "thinking", Map.of(
                                    "content", cumulativeReasoning,
                                    "step", stepNo));
                        }

                        @Override
                        public void onContent(String cumulativeContent) {
                            // 中途正文：落库侧视为 narration（人话进度），不是最终答复
                            if (cumulativeContent != null && !cumulativeContent.isBlank()) {
                                emit(listener, "content", Map.of("content", cumulativeContent));
                            }
                        }

                        @Override
                        public void onToolCallPreparing(String toolCallId, String toolName) {
                            if (toolName == null || toolName.isBlank()) {
                                return;
                            }
                            // 名先到、参数可能仍在流 → SSE tool_preparing，UI 立刻占位
                            emit(listener, "tool_preparing", Map.of(
                                    "id", toolCallId != null ? toolCallId : "",
                                    "name", toolName.trim()));
                        }

                        @Override
                        public void onToolCallArgs(String toolCallId, String toolName, String cumulativeArgumentsJson) {
                            if (toolName == null || toolName.isBlank()) {
                                return;
                            }
                            // 累计 arguments 原文；前端用 tool_args 做通用/专用预览（不在此执行工具）
                            String args = cumulativeArgumentsJson != null ? cumulativeArgumentsJson : "";
                            emit(listener, "tool_args", Map.of(
                                    "id", toolCallId != null ? toolCallId : "",
                                    "name", toolName.trim(),
                                    "arguments", args));
                        }
                    };
                    response = provider.streamLlm(
                            model, messages, toolsJson,
                            cred.apiKey(), cred.baseUrl(), Config.LLM_TIMEOUT_SECONDS,
                            streamListener,
                            () -> interruptRegistry.isInterrupted(projectId));
                    errorRetry = 0;
                    errorWaitTotal = 0L;
                    auditWriter.log("llm_call", "model", model,
                            "step=" + step + ",tools=" + (allowedTools.size() + turnRoutes.size()), "success");
                } catch (LlmAbortedException abortEx) {
                    if (checkAbort(projectId, result, listener)) {
                        return result;
                    }
                    result.setStatus(EngineResult.Status.ABORTED);
                    result.setErrorMessage("aborted");
                    emit(listener, "aborted", Map.of("projectId", projectId));
                    return result;
                } catch (Exception e) {
                    ErrorClassifier.ErrorType type = ErrorClassifier.classify(e);
                    LogUtils.warn("[AgentEngine] LLM 失败 type={} msg={}", type, e.getMessage());
                    if (!ErrorClassifier.isRetryable(type)
                            || errorRetry >= Config.MAX_ERROR_RETRIES
                            || errorWaitTotal >= Config.MAX_ERROR_WAIT_MS) {
                        result.setStatus(EngineResult.Status.ERROR);
                        result.setErrorMessage(e.getMessage());
                        emit(listener, "error", Map.of("message", String.valueOf(e.getMessage()), "type", type.name()));
                        auditWriter.log("llm_call", "model", model, e.getMessage(), "error");
                        return result;
                    }
                    long sleep = ErrorClassifier.backoffMs(errorRetry);
                    errorRetry++;
                    errorWaitTotal += sleep;
                    emit(listener, "log", Map.of("message", "LLM 重试 #" + errorRetry + " type=" + type));
                    Thread.sleep(sleep);
                    // CONTEXT_LENGTH：尝试强制压缩后再试
                    if (type == ErrorClassifier.ErrorType.CONTEXT_LENGTH) {
                        contextCompressor.compress(messages, Config.COMPRESS_KEEP_RECENT);
                    }
                    continue;
                }

                if (checkAbort(projectId, result, listener)) {
                    return result;
                }

                // 本步思考结束：独立 thinking_done，供落库/UI 把本段收成「已完成思考」
                // （与 thinking 增量分离，避免后一步覆盖前一步）
                String stepReasoning = response.getReasoningContent();
                if (stepReasoning != null && !stepReasoning.isBlank()) {
                    emit(listener, "thinking_done", Map.of(
                            "content", stepReasoning.trim(),
                            "step", stepNo));
                }

                emit(listener, "history", Map.of(
                        "messages", messages.size(),
                        "tokens", response.getPromptTokens() + response.getCompletionTokens()));

                if (!response.hasToolCalls()) {
                    // 完成判定：无 tool_call → done
                    ChatMessage assistant = ChatMessage.assistant(response.getContent());
                    assistant.setReasoningContent(response.getReasoningContent());
                    messages.add(assistant);
                    result.setStatus(EngineResult.Status.DONE);
                    result.setFinalAnswer(response.getContent());
                    emit(listener, "done", Map.of("content", response.getContent()));
                    auditWriter.log("agent_done", "project", projectId, "steps=" + step, "success");
                    return result;
                }

                // assistant + tool_calls 入历史
                ChatMessage assistantTc = ChatMessage.assistant(response.getContent());
                assistantTc.setReasoningContent(response.getReasoningContent());
                assistantTc.setToolCalls(response.getToolCalls());
                messages.add(assistantTc);

                ToolExecutionContext toolCtx = new ToolExecutionContext();
                toolCtx.setProjectId(projectId);
                toolCtx.setUserId(request.getUserId());
                toolCtx.setMessages(messages);
                toolCtx.setListener(listener);
                Map<String, Object> extras = new HashMap<>();
                if (request.getAllowedSkillNames() != null && !request.getAllowedSkillNames().isEmpty()) {
                    extras.put(ToolContextKeys.ALLOWED_SKILL_NAMES, new HashSet<>(request.getAllowedSkillNames()));
                }
                if (request.getMcpServerAllowlist() != null && !request.getMcpServerAllowlist().isEmpty()) {
                    extras.put(ToolContextKeys.MCP_SERVER_ALLOWLIST, new ArrayList<>(request.getMcpServerAllowlist()));
                }
                if (!extras.isEmpty()) {
                    toolCtx.setExtras(extras);
                }

                for (ChatMessage.ToolCall tc : response.getToolCalls()) {
                    if (checkAbort(projectId, result, listener)) {
                        return result;
                    }
                    String toolName = tc.getName() != null ? tc.getName().trim() : "";
                    Map<String, Object> args = tc.getArguments() != null ? tc.getArguments() : Map.of();
                    emit(listener, "tool_call", Map.of(
                            "id", tc.getId() != null ? tc.getId() : "",
                            "name", toolName,
                            "arguments", args));

                    String toolResultText;
                    boolean toolOk;
                    // 完整调停：平台白名单 ∪ 本轮路由表（OWASP Excessive Agency）
                    TurnToolRoute turnRoute = turnRoutes.get(toolName);
                    if (toolName.isEmpty()
                            || (turnRoute == null && !allowedTools.contains(toolName))) {
                        toolOk = false;
                        toolResultText = "无权使用该工具: " + (toolName.isEmpty() ? "(空)" : toolName);
                        LogUtils.warn("[AgentEngine] 拒绝未授权工具调用: {}", toolName);
                    } else {
                        toolOk = true;
                        try {
                            toolResultText = executeWithApprovalHook(
                                    toolName, args, toolCtx, listener, request, turnRoute);
                        } catch (Exception e) {
                            toolOk = false;
                            toolResultText = "工具执行失败: " + e.getMessage();
                            LogUtils.warn("[AgentEngine] 工具失败 {}: {}", toolName, e.getMessage());
                        }
                    }
                    emit(listener, "tool_result", Map.of(
                            "id", tc.getId() != null ? tc.getId() : "",
                            "name", toolName,
                            "result", truncate(toolResultText, 4000)));
                    auditWriter.log("tool_execute", "tool", toolName,
                            buildToolAuditDetail(args, toolResultText),
                            toolOk ? "success" : "error");
                    messages.add(ChatMessage.toolResult(
                            tc.getId() != null ? tc.getId() : UUID.randomUUID().toString(),
                            toolName,
                            toolResultText));
                }
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            result.setStatus(EngineResult.Status.ABORTED);
            result.setErrorMessage("interrupted");
            emit(listener, "aborted", Map.of("reason", "interrupted"));
            return result;
        } catch (Exception e) {
            result.setStatus(EngineResult.Status.ERROR);
            result.setErrorMessage(e.getMessage());
            emit(listener, "error", Map.of("message", String.valueOf(e.getMessage())));
            LogUtils.error("[AgentEngine] 运行异常", e);
            return result;
        } finally {
            endTurnSources(turnCtx);
            interruptRegistry.unbind();
        }
    }

    /**
     * ask_user 跨请求恢复（聊天层提交用户回答时调用）。
     *
     * @param askId  提问 ID
     * @param answer 用户回答
     * @param userId 当前登录用户（须与 beginWait 登记一致）
     * @return true 若成功唤醒等待中的引擎线程
     */
    public boolean resume(String askId, String answer, String userId) {
        return askUserPauseRegistry.resume(askId, answer, userId);
    }

    /**
     * 中断指定项目（不可恢复），并取消挂起的 ask_user。
     *
     * @param projectId 项目 ID
     */
    public void interrupt(String projectId) {
        interruptRegistry.interrupt(projectId);
        askUserPauseRegistry.cancelByProject(projectId);
        LogUtils.info("[AgentEngine] interrupt projectId={}", projectId);
    }

    /**
     * 组装首轮消息：system（含技能）+ 历史（跳过 system）+ 当前用户输入。
     *
     * @param request 运行请求
     * @return 可送入 LLM 的消息列表
     */
    private List<ChatMessage> buildMessages(AgentRunRequest request) {
        List<ChatMessage> messages = new ArrayList<>();
        AgentConfig config = request.getAgentConfig();
        StringBuilder system = new StringBuilder();
        if (config.getSystemPrompt() != null) {
            system.append(config.getSystemPrompt());
        }
        system.append(SELF_CHECK_HINT);
        appendRuntimeDatetime(system);
        appendSkillContext(system, request);
        appendInternetSearchContext(system, request);
        appendAttachedFilesContext(system, request);
        messages.add(ChatMessage.system(system.toString().trim()));
        if (request.getHistory() != null) {
            for (ChatMessage h : request.getHistory()) {
                if (h != null && !"system".equals(h.getRole())) {
                    messages.add(h);
                }
            }
        }
        if (request.getUserMessage() != null && !request.getUserMessage().isBlank()) {
            messages.add(ChatMessage.user(request.getUserMessage().trim()));
        }
        return messages;
    }

    /**
     * 每轮注入当前时间（Asia/Shanghai / UTC+8），供「今天/昨天/近一周」等相对时间锚定。
     */
    private void appendRuntimeDatetime(StringBuilder system) {
        ZonedDateTime now = ZonedDateTime.now(RUNTIME_ZONE);
        DayOfWeek dow = now.getDayOfWeek();
        String weekdayEn = dow.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String weekdayZh = dow.getDisplayName(TextStyle.FULL, Locale.CHINA);
        system.append("\n\n<runtime_context>\n");
        system.append("Current datetime: ")
                .append(RUNTIME_TIME_FMT.format(now))
                .append(" Asia/Shanghai (UTC+8), ")
                .append(weekdayEn)
                .append(" / ")
                .append(weekdayZh)
                .append('\n');
        system.append("回答「今天/昨天/近一周」等相对时间时，必须以以上时间为准，不要臆造日期。\n");
        system.append("</runtime_context>\n");
    }

    /**
     * 短目录（name+description）+ {@code @} 预加载正文；不再全文预置员工 skills。
     */
    private void appendSkillContext(StringBuilder system, AgentRunRequest request) {
        List<SkillMarketItemVO> catalog = request.getCatalogSkills();
        List<AgentRunRequest.PreloadedSkill> preloaded = request.getPreloadedSkills();
        List<String> notices = request.getSkillNotices();
        boolean hasCatalog = catalog != null && !catalog.isEmpty();
        boolean hasPreload = preloaded != null && !preloaded.isEmpty();
        boolean hasNotice = notices != null && !notices.isEmpty();
        if (!hasCatalog && !hasPreload && !hasNotice) {
            return;
        }
        system.append("\n\n<skills>\n");
        if (hasCatalog) {
            system.append("<skill_catalog>\n");
            for (SkillMarketItemVO sk : catalog) {
                if (sk == null || sk.getName() == null || sk.getName().isBlank()) {
                    continue;
                }
                system.append("- name: ").append(sk.getName().trim());
                if (sk.getDescription() != null && !sk.getDescription().isBlank()) {
                    system.append("\n  description: ").append(sk.getDescription().trim());
                }
                system.append('\n');
            }
            system.append("</skill_catalog>\n");
        }
        if (hasPreload) {
            system.append("<skill_bodies>\n");
            for (AgentRunRequest.PreloadedSkill ps : preloaded) {
                if (ps == null || ps.getName() == null) {
                    continue;
                }
                system.append("<skill name=\"").append(ps.getName().trim()).append("\">\n");
                system.append(ps.getBody() != null ? ps.getBody() : "").append("\n</skill>\n");
            }
            system.append("</skill_bodies>\n");
        }
        if (hasCatalog || hasPreload) {
            system.append("<skill_package_rules>\n");
            system.append("技能正文里出现的相对路径（如 references/*.md、agents/*）属于技能包内文件，不是工作区文件。\n");
            system.append("读取方式：调用 read_skills，传入 skill_names 与 paths（包内相对路径列表）。\n");
            system.append("禁止用 read_file / list_dir / read_files 去读技能包路径；那些工具只能访问当前项目工作区。\n");
            system.append("需要某技能 SKILL.md 全文且尚未预载时：read_skills 只传 skill_names 即可。\n");
            system.append("</skill_package_rules>\n");
        }
        if (hasNotice) {
            system.append("<skill_notices>\n");
            for (String n : notices) {
                if (n != null && !n.isBlank()) {
                    system.append("- ").append(n.trim()).append('\n');
                }
            }
            system.append("</skill_notices>\n");
        }
        system.append("</skills>\n");
    }

    /**
     * 本轮已开启联网搜索：注入通用检索策略（不改 Skill 正文；任意场景成立）。
     */
    private void appendInternetSearchContext(StringBuilder system, AgentRunRequest request) {
        if (request == null || !request.isInternetSearchEnabled()) {
            return;
        }
        system.append("\n\n<internet_search_rules>\n");
        system.append("本轮用户已开启联网搜索，工具 web_search 已挂载。\n");
        system.append("在给出「数据不足 / 信息缺口 / 无法验证 / 待补充材料」类结论之前，必须先尝试 web_search 检索公开信息，不要仅凭已有材料直接下结论。\n");
        system.append("适用：公司/产品/股东/融资/行业规模与增速/竞品/政策监管/公开新闻与公告/可公开核对的事实。\n");
        system.append("做法：按主题拆成多条精确 query 分别搜索（如公司全称+业务、行业+市场规模、竞品对比）；重要主题 count 建议 10–15；一次不够就换关键词再搜。\n");
        system.append("公开网页信息优先 web_search；不要用 http_request 随意访问非 API 网页。\n");
        system.append("检索结果写入正文并标注来源 URL；仅把检索后仍无法核实的项保留为信息缺口。\n");
        system.append("禁止编造：搜不到就明确写「检索未找到」，不要把猜测当事实。\n");
        system.append("</internet_search_rules>\n");
    }

    /**
     * 本轮 user 含附件清单：注入多文件阅读策略（不改 Skill；任意场景成立）。
     */
    private void appendAttachedFilesContext(StringBuilder system, AgentRunRequest request) {
        if (request == null) {
            return;
        }
        String user = request.getUserMessage();
        if (user == null || !user.contains("<attached_files>")) {
            return;
        }
        system.append("\n\n<attached_files_rules>\n");
        system.append("本轮用户消息含 <attached_files>。若已消化，优先读工作区 `jai_corpus/INDEX.md` 与各 `summary.md`；")
                .append("需要原文证据时再分段读对应 `extract.txt`（或源 path）。\n");
        system.append("在给出「数据不足 / 未覆盖材料 / 无法从附件得出」类结论之前，必须覆盖清单中的相关材料（summary 或 extract），禁止只读预览。\n");
        system.append("若 INDEX 缺失或材料有更新：调用 digest_workspace_files(paths=[...]) 补跑后再写报告。\n");
        system.append("大 extract 用 read_file 的 offset/max_chars 分段，直到关键段落读完；不要把截断当成全文。\n");
        system.append("优先级：jai_corpus / 工作区材料 → 公开事实缺口再 web_search（若本轮已开启联网）。\n");
        system.append("仅把「已阅读/检索后仍无法核实」的项保留为信息缺口；禁止编造未读到的内容。\n");
        system.append("</attached_files_rules>\n");
    }

    /**
     * 高危审批挂钩：Registry dangerous 或本轮路由 requiresApproval。
     */
    private String executeWithApprovalHook(String toolName,
                                           Map<String, Object> args,
                                           ToolExecutionContext ctx,
                                           EngineEventListener listener,
                                           AgentRunRequest request,
                                           TurnToolRoute turnRoute) throws Exception {
        boolean needApproval = false;
        if (turnRoute != null) {
            needApproval = turnRoute.requiresApproval();
        } else {
            ToolDefinition def = toolRegistry.get(toolName);
            needApproval = def != null && def.isDangerous();
        }
        if (needApproval) {
            String requestId = UUID.randomUUID().toString().replace("-", "");
            String argsText = String.valueOf(args);
            String ownerUserId = request != null ? request.getUserId() : null;
            if (ownerUserId == null || ownerUserId.isBlank()) {
                return "高危工具审批失败：缺少会话用户";
            }
            String ownerSessionId = request != null ? request.getSessionId() : null;
            approvalService.register(requestId, toolName, argsText, ownerUserId, ownerSessionId);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("requestId", requestId);
            payload.put("toolName", toolName);
            payload.put("arguments", args);
            emit(listener, "approval_required", payload);
            long deadline = System.currentTimeMillis() + Config.APPROVAL_TIMEOUT_MS;
            while (System.currentTimeMillis() < deadline) {
                if (interruptRegistry.isInterrupted(ctx.getProjectId())) {
                    return "已中断，取消高危工具";
                }
                ApprovalStatus status = approvalService.getStatus(requestId);
                if (status == ApprovalStatus.APPROVED) {
                    break;
                }
                if (status == ApprovalStatus.REJECTED) {
                    return "高危工具审批被拒绝: " + toolName;
                }
                Thread.sleep(500L);
            }
            ApprovalStatus finalStatus = approvalService.getStatus(requestId);
            if (finalStatus != ApprovalStatus.APPROVED) {
                return "高危工具审批超时或未通过: " + toolName;
            }
        }
        if (turnRoute != null) {
            return turnRoute.execute(args, ctx);
        }
        return toolRegistry.execute(toolName, args, ctx);
    }

    /**
     * 对话「联网」勾选：开启则本轮挂上 web_search；关闭则去掉联网搜索类工具。
     */
    private List<String> applyInternetSearchGate(List<String> allowedTools, boolean enabled) {
        List<String> out = new ArrayList<>();
        if (allowedTools != null) {
            for (String name : allowedTools) {
                if (name == null || name.isBlank()) {
                    continue;
                }
                String n = name.trim();
                if ("web_search".equals(n) || "bing_search".equals(n)) {
                    continue;
                }
                out.add(n);
            }
        }
        if (enabled && toolRegistry.get("web_search") != null) {
            out.add("web_search");
        }
        return out;
    }

    /**
     * 平台语料工具：配置开启则本轮挂载 digest_workspace_files（与员工白名单并集，去重）。
     */
    private List<String> applyCorpusDigestToolGate(List<String> allowedTools) {
        List<String> out = new ArrayList<>();
        if (allowedTools != null) {
            for (String name : allowedTools) {
                if (name == null || name.isBlank()) {
                    continue;
                }
                String n = name.trim();
                if ("digest_workspace_files".equals(n)) {
                    continue;
                }
                out.add(n);
            }
        }
        if (Config.CORPUS_DIGEST_TOOL_MOUNT && toolRegistry.get("digest_workspace_files") != null) {
            out.add("digest_workspace_files");
        }
        return out;
    }

    private List<TurnToolDefinition> collectExtraTools(TurnContext turnCtx,
                                                       Map<String, TurnToolRoute> turnRoutes) {
        List<TurnToolDefinition> extras = new ArrayList<>();
        if (turnToolSources == null || turnToolSources.isEmpty()) {
            return extras;
        }
        for (TurnToolSource source : turnToolSources) {
            if (source == null) {
                continue;
            }
            try {
                List<TurnToolDefinition> defs = source.extraTools(turnCtx);
                if (defs != null) {
                    extras.addAll(defs);
                }
                if (defs != null) {
                    for (TurnToolDefinition def : defs) {
                        if (def == null || def.name() == null) {
                            continue;
                        }
                        Optional<TurnToolRoute> route = source.route(def.name(), turnCtx);
                        route.ifPresent(r -> turnRoutes.put(r.llmName(), r));
                    }
                }
            } catch (Exception e) {
                LogUtils.warn("[AgentEngine] TurnToolSource.extraTools 失败: {}", e.getMessage());
            }
        }
        return extras;
    }

    private void endTurnSources(TurnContext turnCtx) {
        if (turnToolSources == null || turnCtx == null) {
            return;
        }
        for (TurnToolSource source : turnToolSources) {
            if (source == null) {
                continue;
            }
            try {
                source.endTurn(turnCtx);
            } catch (Exception e) {
                LogUtils.warn("[AgentEngine] TurnToolSource.endTurn 失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 检查项目是否已被中断；若已中断则设置 ABORTED 并发出事件。
     *
     * @return true 表示应立刻结束循环
     */
    private boolean checkAbort(String projectId, EngineResult result, EngineEventListener listener) {
        if (!interruptRegistry.isInterrupted(projectId)) {
            return false;
        }
        result.setStatus(EngineResult.Status.ABORTED);
        result.setErrorMessage("aborted");
        emit(listener, "aborted", Map.of("projectId", projectId));
        return true;
    }

    /**
     * 安全地向监听者派发事件（listener 为 null 时忽略）。
     */
    private static void emit(EngineEventListener listener, String event, Object data) {
        if (listener != null) {
            listener.onEvent(event, data);
        }
    }

    /**
     * 审计详情：args 摘要；spill 短引用只摘通用字段；其余结果统一截断摘要（不按工具名特判）。
     */
    private String buildToolAuditDetail(Map<String, Object> args, String result) {
        StringBuilder sb = new StringBuilder();
        sb.append("args=").append(truncate(String.valueOf(args), 300));
        if (looksLikeSpillShortRef(result)) {
            sb.append("; spilled=true");
            appendQuotedJsonField(sb, result, "tool_name", true);
            appendQuotedJsonField(sb, result, "bytes", false);
            appendQuotedJsonField(sb, result, "path", true);
        } else if (result != null && !result.isBlank()) {
            sb.append("; result=").append(truncate(firstLine(result), 80));
        }
        return truncate(sb.toString(), 1800);
    }

    /** 取首行，避免审计详情被多行正文撑爆。 */
    private static String firstLine(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int nl = text.indexOf('\n');
        return nl < 0 ? text : text.substring(0, nl);
    }

    private static void appendQuotedJsonField(StringBuilder sb, String json, String field, boolean quoted) {
        String key = "\"" + field + "\":";
        int i = json.indexOf(key);
        if (i < 0) {
            return;
        }
        int start = i + key.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        if (start >= json.length()) {
            return;
        }
        sb.append("; ").append(field).append('=');
        if (quoted && json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            if (end > start) {
                sb.append(json, start + 1, end);
            }
        } else {
            int end = start;
            while (end < json.length()) {
                char c = json.charAt(end);
                if (c == ',' || c == '}' || Character.isWhitespace(c)) {
                    break;
                }
                end++;
            }
            sb.append(json, start, end);
        }
    }

    /**
     * 工具返回是否像 spill 短引用（仅审计摘要用，不做二次落盘）。
     */
    private static boolean looksLikeSpillShortRef(String result) {
        if (result == null) {
            return false;
        }
        String t = result.trim();
        return t.startsWith("{") && t.contains("\"spilled\":true");
    }

    /**
     * 截断长文本，避免审计/事件 payload 过大。
     *
     * @return 截断后的字符串，超长时末尾加省略号
     */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
