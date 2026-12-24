package com.anxin.mcp.host;

import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.llm.LlmFactory;
import com.anxin.agent.llm.LlmProvider;
import com.anxin.agent.llm.LlmResponse;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * MCP Sampling：Server 请求 Host 侧 LLM（人机确认后调用，结果再确认）。
 * 依据：<a href="https://modelcontextprotocol.io/specification/2025-11-25/client/sampling">Sampling</a>。
 * <p>
 * 用户拒绝 → {@link McpError} code=-1（规范示例）。不声明 {@code sampling.tools}（SDK 2.0.0 无 tools 字段）。
 */
@Component
public class McpSamplingRegistry {

    private final LlmFactory llmFactory;
    private final Map<String, CompletableFuture<SamplingDecision>> pending = new ConcurrentHashMap<>();
    private final Map<String, String> owners = new ConcurrentHashMap<>();
    private final Map<String, String> projectSampling = new ConcurrentHashMap<>();

    public McpSamplingRegistry(LlmFactory llmFactory) {
        this.llmFactory = llmFactory;
    }

    /**
     * SDK sampling 回调入口（阻塞至用户确认 + LLM + 结果确认）。
     */
    public McpSchema.CreateMessageResult handle(ToolExecutionContext ctx,
                                                McpSchema.CreateMessageRequest request) {
        if (ctx == null || request == null) {
            throw userRejected("missing context");
        }
        if (!Config.MCP_SAMPLING_ENABLED) {
            throw userRejected("sampling disabled");
        }

        SamplingDecision reqDecision = awaitPhase(ctx, "request", request, null);
        if (!reqDecision.accepted()) {
            throw userRejected("User rejected sampling request");
        }

        String model = firstNonBlank(reqDecision.modelOverride(),
                selectModel(request.modelPreferences()),
                Config.LLM_MODEL);
        String systemPrompt = firstNonBlank(reqDecision.systemPromptOverride(), request.systemPrompt());
        List<ChatMessage> messages;
        if (reqDecision.userTextOverride() != null && !reqDecision.userTextOverride().isBlank()) {
            messages = new ArrayList<>();
            if (systemPrompt != null && !systemPrompt.isBlank()) {
                messages.add(ChatMessage.system(systemPrompt));
            }
            messages.add(ChatMessage.user(reqDecision.userTextOverride().trim()));
        } else {
            messages = toChatMessages(request.messages(), systemPrompt);
        }

        String draftText;
        try {
            LlmProvider provider = llmFactory.resolve(model);
            LlmFactory.ProviderCredentials cred = llmFactory.credentialsFor(model);
            LlmResponse resp = provider.callLlm(
                    model, messages, null, cred.apiKey(), cred.baseUrl(), Config.LLM_TIMEOUT_SECONDS);
            draftText = resp.getContent() != null ? resp.getContent() : "";
        } catch (Exception e) {
            LogUtils.warn("[mcp-sampling] LLM 失败 model={} err={}", model, e.getMessage());
            throw McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
                    .message("sampling LLM failed: " + e.getMessage())
                    .build();
        }

        SamplingDecision respDecision = awaitPhase(ctx, "response", request, draftText);
        if (!respDecision.accepted()) {
            throw userRejected("User rejected sampling response");
        }
        String finalText = firstNonBlank(respDecision.responseOverride(), draftText);
        if (finalText == null) {
            finalText = "";
        }

        return McpSchema.CreateMessageResult.builder()
                .role(McpSchema.Role.ASSISTANT)
                .content(new McpSchema.TextContent(finalText))
                .model(model)
                .stopReason(McpSchema.CreateMessageResult.StopReason.END_TURN)
                .build();
    }

    /**
     * 自测：跳过 HITL，直接用给定文本（或空则调 Mock/真实 LLM）生成结果。
     */
    public McpSchema.CreateMessageResult executeApprovedForSelftest(
            McpSchema.CreateMessageRequest request,
            String model,
            String finalText) {
        String useModel = firstNonBlank(model, selectModel(request.modelPreferences()), Config.LLM_MODEL);
        String text = finalText;
        if (text == null) {
            try {
                List<ChatMessage> messages = toChatMessages(request.messages(), request.systemPrompt());
                LlmProvider provider = llmFactory.resolve(useModel);
                LlmFactory.ProviderCredentials cred = llmFactory.credentialsFor(useModel);
                LlmResponse resp = provider.callLlm(
                        useModel, messages, null, cred.apiKey(), cred.baseUrl(), Config.LLM_TIMEOUT_SECONDS);
                text = resp.getContent() != null ? resp.getContent() : "";
            } catch (Exception e) {
                throw new IllegalStateException("selftest LLM failed: " + e.getMessage(), e);
            }
        }
        return McpSchema.CreateMessageResult.builder()
                .role(McpSchema.Role.ASSISTANT)
                .content(new McpSchema.TextContent(text))
                .model(useModel)
                .stopReason(McpSchema.CreateMessageResult.StopReason.END_TURN)
                .build();
    }

    /**
     * 用户提交：phase=request|response；action=accept|decline|cancel。
     * content 可含 systemPrompt / userText / model / responseText。
     */
    public boolean resume(String samplingId, String action, Map<String, Object> content, String currentUserId) {
        if (samplingId == null || samplingId.isBlank()) {
            return false;
        }
        String id = samplingId.trim();
        String owner = owners.get(id);
        if (owner == null) {
            return false;
        }
        if (currentUserId == null || currentUserId.isBlank() || !owner.equals(currentUserId.trim())) {
            throw new SecurityException("无权回答该 MCP sampling");
        }
        CompletableFuture<SamplingDecision> future = pending.get(id);
        if (future == null) {
            return false;
        }
        boolean accept = action != null && "accept".equalsIgnoreCase(action.trim());
        Map<String, Object> body = content != null ? content : Map.of();
        SamplingDecision decision = new SamplingDecision(
                accept,
                str(body.get("systemPrompt")),
                str(body.get("userText")),
                str(body.get("model")),
                str(body.get("responseText")));
        boolean ok = future.complete(decision);
        if (ok) {
            LogUtils.info("[mcp-sampling] resume samplingId={} accept={} userId={}", id, accept, currentUserId);
        }
        return ok;
    }

    public void cancelByProject(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        String id = projectSampling.remove(projectId.trim());
        if (id == null) {
            return;
        }
        owners.remove(id);
        CompletableFuture<SamplingDecision> future = pending.remove(id);
        if (future != null) {
            future.complete(SamplingDecision.rejected());
        }
    }

    public static McpError userRejected(String message) {
        return McpError.builder(-1)
                .message(message != null ? message : "User rejected sampling request")
                .build();
    }

    /**
     * 将 MCP SamplingMessage 转为平台 ChatMessage；非文本 content 降级为标注。
     */
    public static List<ChatMessage> toChatMessages(List<McpSchema.SamplingMessage> samplingMessages,
                                                  String systemPrompt) {
        List<ChatMessage> out = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            out.add(ChatMessage.system(systemPrompt.trim()));
        }
        if (samplingMessages == null) {
            return out;
        }
        for (McpSchema.SamplingMessage sm : samplingMessages) {
            if (sm == null) {
                continue;
            }
            String role = sm.role() == McpSchema.Role.ASSISTANT ? "assistant" : "user";
            out.add(new ChatMessage(role, contentToText(sm.content())));
        }
        return out;
    }

    /**
     * 按 hints 子串匹配已配置模型；否则回退 {@link Config#LLM_MODEL}。
     */
    public static String selectModel(McpSchema.ModelPreferences prefs) {
        if (prefs == null || prefs.hints() == null || prefs.hints().isEmpty()) {
            return Config.LLM_MODEL;
        }
        String defaultModel = Config.LLM_MODEL;
        for (McpSchema.ModelHint hint : prefs.hints()) {
            if (hint == null || hint.name() == null || hint.name().isBlank()) {
                continue;
            }
            String h = hint.name().trim().toLowerCase(Locale.ROOT);
            if (defaultModel.toLowerCase(Locale.ROOT).contains(h) || h.contains(defaultModel.toLowerCase(Locale.ROOT))) {
                return defaultModel;
            }
            // 提示名本身可作为模型名尝试（由 LlmFactory 解析）
            return hint.name().trim();
        }
        return defaultModel;
    }

    private SamplingDecision awaitPhase(ToolExecutionContext ctx,
                                        String phase,
                                        McpSchema.CreateMessageRequest request,
                                        String draftResponse) {
        if (ctx.getUserId() == null || ctx.getUserId().isBlank()) {
            return SamplingDecision.rejected();
        }
        String samplingId = newId();
        CompletableFuture<SamplingDecision> future = new CompletableFuture<>();
        pending.put(samplingId, future);
        owners.put(samplingId, ctx.getUserId().trim());
        if (ctx.getProjectId() != null && !ctx.getProjectId().isBlank()) {
            projectSampling.put(ctx.getProjectId().trim(), samplingId);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("samplingId", samplingId);
        payload.put("phase", phase);
        payload.put("projectId", ctx.getProjectId());
        payload.put("systemPrompt", request.systemPrompt() != null ? request.systemPrompt() : "");
        payload.put("maxTokens", request.maxTokens());
        payload.put("messagesPreview", previewMessages(request.messages()));
        if (draftResponse != null) {
            payload.put("draftResponse", draftResponse);
        }
        if (request.modelPreferences() != null) {
            payload.put("modelPreferences", String.valueOf(request.modelPreferences()));
        }
        ctx.getListener().onEvent("mcp_sampling_required", payload);
        ctx.getListener().onEvent("log", Map.of(
                "message", "waiting_mcp_sampling",
                "samplingId", samplingId,
                "phase", phase));

        try {
            return future.get(Config.MCP_SAMPLING_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            LogUtils.warn("[mcp-sampling] 超时 samplingId={} phase={}", samplingId, phase);
            return SamplingDecision.rejected();
        } catch (Exception e) {
            LogUtils.warn("[mcp-sampling] 等待失败 samplingId={} err={}", samplingId, e.getMessage());
            return SamplingDecision.rejected();
        } finally {
            pending.remove(samplingId);
            owners.remove(samplingId);
        }
    }

    private static List<Map<String, String>> previewMessages(List<McpSchema.SamplingMessage> messages) {
        List<Map<String, String>> out = new ArrayList<>();
        if (messages == null) {
            return out;
        }
        for (McpSchema.SamplingMessage sm : messages) {
            if (sm == null) {
                continue;
            }
            Map<String, String> row = new LinkedHashMap<>();
            row.put("role", sm.role() != null ? sm.role().name().toLowerCase(Locale.ROOT) : "user");
            String text = contentToText(sm.content());
            row.put("text", text.length() > 2000 ? text.substring(0, 1997) + "..." : text);
            out.add(row);
        }
        return out;
    }

    private static String contentToText(McpSchema.Content content) {
        if (content instanceof McpSchema.TextContent text) {
            return text.text() != null ? text.text() : "";
        }
        if (content instanceof McpSchema.ImageContent img) {
            return "[image mimeType=" + img.mimeType() + "]";
        }
        if (content instanceof McpSchema.AudioContent audio) {
            return "[audio mimeType=" + audio.mimeType() + "]";
        }
        return content != null ? String.valueOf(content) : "";
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private record SamplingDecision(boolean accepted,
                                    String systemPromptOverride,
                                    String userTextOverride,
                                    String modelOverride,
                                    String responseOverride) {
        static SamplingDecision rejected() {
            return new SamplingDecision(false, null, null, null, null);
        }
    }
}
