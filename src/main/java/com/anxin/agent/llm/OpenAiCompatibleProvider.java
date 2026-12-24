package com.anxin.agent.llm;

import com.anxin.common.utils.LogUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

/**
 * OpenAI 兼容协议（DashScope / OpenAI / DeepSeek 等）。
 */
public class OpenAiCompatibleProvider implements LlmProvider {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    /**
     * 构造 OpenAI 兼容 HTTP 客户端。
     *
     * @param objectMapper JSON 序列化器
     */
    public OpenAiCompatibleProvider(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Override
    public String getProviderName() {
        return "openai-compatible";
    }

    @Override
    public LlmResponse callLlm(String model,
                               List<ChatMessage> messages,
                               String toolsJson,
                               String apiKey,
                               String baseUrl,
                               int timeoutSeconds) throws Exception {
        String url = normalizeBase(baseUrl) + "/chat/completions";
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("messages", toMessagesArray(messages));
        if (toolsJson != null && !toolsJson.isBlank() && !"[]".equals(toolsJson.trim())) {
            body.set("tools", objectMapper.readTree(toolsJson));
        }
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + (apiKey != null ? apiKey : ""))
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("LLM HTTP " + response.statusCode() + ": " + truncate(response.body(), 500));
        }
        return parseResponse(response.body());
    }

    @Override
    public LlmResponse streamLlm(String model,
                                 List<ChatMessage> messages,
                                 String toolsJson,
                                 String apiKey,
                                 String baseUrl,
                                 int timeoutSeconds,
                                 LlmStreamListener streamListener,
                                 BooleanSupplier abortCheck) throws Exception {
        LlmStreamListener listener = streamListener != null ? streamListener : LlmStreamListener.NOOP;
        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }
        String url = normalizeBase(baseUrl) + "/chat/completions";
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("stream", true);
        body.set("messages", toMessagesArray(messages));
        if (toolsJson != null && !toolsJson.isBlank() && !"[]".equals(toolsJson.trim())) {
            body.set("tools", objectMapper.readTree(toolsJson));
        }
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + (apiKey != null ? apiKey : ""))
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String errBody = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
            throw new IllegalStateException("LLM HTTP " + response.statusCode() + ": " + truncate(errBody, 500));
        }

        StringBuilder contentBuf = new StringBuilder();
        StringBuilder reasoningBuf = new StringBuilder();
        Map<Integer, PartialToolCall> toolParts = new TreeMap<>();
        String finishReason = "";
        int promptTokens = 0;
        int completionTokens = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (abortCheck != null && abortCheck.getAsBoolean()) {
                    throw new LlmAbortedException();
                }
                if (line.isEmpty()) {
                    continue;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String payload = line.substring(5).trim();
                if (payload.isEmpty() || "[DONE]".equals(payload)) {
                    if ("[DONE]".equals(payload)) {
                        break;
                    }
                    continue;
                }
                JsonNode root;
                try {
                    root = objectMapper.readTree(payload);
                } catch (Exception e) {
                    LogUtils.warn("[OpenAI-stream] 跳过非法 chunk: {}", e.getMessage());
                    continue;
                }
                JsonNode usage = root.get("usage");
                if (usage != null && usage.isObject()) {
                    promptTokens = asInt(usage.get("prompt_tokens"));
                    completionTokens = asInt(usage.get("completion_tokens"));
                }
                JsonNode choices = root.get("choices");
                if (choices == null || !choices.isArray() || choices.isEmpty()) {
                    continue;
                }
                JsonNode choice0 = choices.get(0);
                String fr = text(choice0.get("finish_reason"));
                if (!fr.isEmpty()) {
                    finishReason = fr;
                }
                JsonNode delta = choice0.get("delta");
                if (delta == null || !delta.isObject()) {
                    continue;
                }
                String contentDelta = text(delta.get("content"));
                if (!contentDelta.isEmpty()) {
                    contentBuf.append(contentDelta);
                    listener.onContent(contentBuf.toString());
                }
                String reasoningDelta = firstNonEmpty(
                        text(delta.get("reasoning_content")),
                        text(delta.get("reasoning")));
                if (!reasoningDelta.isEmpty()) {
                    reasoningBuf.append(reasoningDelta);
                    listener.onThinking(reasoningBuf.toString());
                }
                JsonNode toolCalls = delta.get("tool_calls");
                if (toolCalls != null && toolCalls.isArray()) {
                    for (JsonNode tc : toolCalls) {
                        // OpenAI 用 index 区分并行 tool_call；按 index 累加同一调用
                        int idx = tc.has("index") ? asInt(tc.get("index")) : 0;
                        PartialToolCall part = toolParts.computeIfAbsent(idx, k -> new PartialToolCall());
                        String id = text(tc.get("id"));
                        if (!id.isEmpty()) {
                            part.id = id;
                        }
                        JsonNode fn = tc.get("function");
                        if (fn != null && fn.isObject()) {
                            String name = text(fn.get("name"));
                            if (!name.isEmpty()) {
                                boolean firstName = part.name == null || part.name.isBlank();
                                part.name = name;
                                if (firstName) {
                                    // 名字首次出现：通知上层立刻占位（参数可能还在流）
                                    listener.onToolCallPreparing(
                                            part.id != null ? part.id : "",
                                            name);
                                }
                            }
                            String argsPiece = text(fn.get("arguments"));
                            if (!argsPiece.isEmpty()) {
                                part.argumentsJson.append(argsPiece); // 按 delta 拼接累计 JSON
                                part.maybeEmitArgs(listener); // 节流推 UI 预览（任意工具）
                            }
                        }
                    }
                }
            }
        }
        // 流结束前再推一次完整参数，避免节流漏掉尾部
        for (PartialToolCall part : toolParts.values()) {
            part.emitArgsForce(listener);
        }

        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }

        LlmResponse out = new LlmResponse();
        out.setContent(contentBuf.toString());
        out.setReasoningContent(reasoningBuf.toString());
        out.setFinishReason(finishReason);
        out.setPromptTokens(promptTokens);
        out.setCompletionTokens(completionTokens);
        List<ChatMessage.ToolCall> list = new ArrayList<>();
        for (PartialToolCall part : toolParts.values()) {
            ChatMessage.ToolCall call = new ChatMessage.ToolCall();
            call.setId(part.id != null ? part.id : "");
            call.setName(part.name != null ? part.name : "");
            String argsJson = part.argumentsJson.length() > 0 ? part.argumentsJson.toString() : "{}";
            call.setArgumentsJson(argsJson);
            call.setArguments(parseArgsMap(argsJson));
            list.add(call);
        }
        out.setToolCalls(list);
        // 流式过程中已推 thinking/content；此处不再整段重推，避免落库/UI 再开一段重复
        return out;
    }

    /**
     * 流式拼装单个 tool_call。
     * <p>
     * OpenAI chat/completions 流式下 arguments 是字符串碎片，这里按 index 累加；
     * 同时节流调用 {@link LlmStreamListener#onToolCallArgs}，供前端参数预览（任意工具通用）。
     * 注意：此处推送的 JSON 可能不完整，禁止拿来执行工具。
     */
    private static final class PartialToolCall {
        /** 两次 args 推送的最小时间间隔（毫秒） */
        private static final long ARGS_EMIT_MIN_INTERVAL_MS = 200L;
        /** 两次 args 推送之间至少新增的字符数 */
        private static final int ARGS_EMIT_MIN_CHARS = 400;

        /** 厂商下发的 tool_call id（可能稍后才到） */
        String id = "";
        /** 工具名（首次出现时触发 onToolCallPreparing） */
        String name = "";
        /** arguments JSON 累计缓冲区 */
        final StringBuilder argumentsJson = new StringBuilder();
        /** 上次成功推送 args 的时间戳 */
        long lastArgsEmitAt;
        /** 上次已推送的 arguments 长度（用于判断有无新增） */
        int lastEmittedLen;

        /**
         * 未达节流阈值则跳过；达到则推累计 arguments。
         *
         * @param listener 流式回调；null 则忽略
         */
        void maybeEmitArgs(LlmStreamListener listener) {
            if (listener == null || name == null || name.isBlank()) {
                return;
            }
            int len = argumentsJson.length();
            long now = System.currentTimeMillis();
            // 增量字符不够 且 时间间隔不够 → 等下次，降低 SSE 频率
            if (len - lastEmittedLen < ARGS_EMIT_MIN_CHARS
                    && now - lastArgsEmitAt < ARGS_EMIT_MIN_INTERVAL_MS) {
                return;
            }
            emitArgsForce(listener);
        }

        /**
         * 强制推一次累计 arguments（流结束补尾部）；无新增则 no-op。
         *
         * @param listener 流式回调；null 则忽略
         */
        void emitArgsForce(LlmStreamListener listener) {
            if (listener == null || name == null || name.isBlank()) {
                return;
            }
            if (argumentsJson.length() == 0) {
                return;
            }
            if (argumentsJson.length() == lastEmittedLen) {
                return; // 与上次相同，无需再推
            }
            lastEmittedLen = argumentsJson.length();
            lastArgsEmitAt = System.currentTimeMillis();
            listener.onToolCallArgs(
                    id != null ? id : "",
                    name,
                    argumentsJson.toString()); // 累计全文，前端整段替换
        }
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.isEmpty()) {
            return a;
        }
        return b != null ? b : "";
    }

    /**
     * 解析 chat/completions 响应为统一 {@link LlmResponse}。
     *
     * @param raw 原始 JSON 响应体
     * @return 统一格式响应
     */
    LlmResponse parseResponse(String raw) throws Exception {
        LlmResponse out = new LlmResponse();
        out.setRawJson(raw);
        JsonNode root = objectMapper.readTree(raw);
        JsonNode usage = root.get("usage");
        if (usage != null && usage.isObject()) {
            out.setPromptTokens(asInt(usage.get("prompt_tokens")));
            out.setCompletionTokens(asInt(usage.get("completion_tokens")));
        }
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            return out;
        }
        JsonNode choice0 = choices.get(0);
        out.setFinishReason(text(choice0.get("finish_reason")));
        JsonNode message = choice0.get("message");
        if (message == null || !message.isObject()) {
            return out;
        }
        out.setContent(text(message.get("content")));
        // 部分兼容网关把思考放在 reasoning_content
        out.setReasoningContent(text(message.get("reasoning_content")));
        JsonNode toolCalls = message.get("tool_calls");
        if (toolCalls != null && toolCalls.isArray()) {
            List<ChatMessage.ToolCall> list = new ArrayList<>();
            for (JsonNode tc : toolCalls) {
                ChatMessage.ToolCall call = new ChatMessage.ToolCall();
                call.setId(text(tc.get("id")));
                JsonNode fn = tc.get("function");
                if (fn != null && fn.isObject()) {
                    call.setName(text(fn.get("name")));
                    String argsJson = text(fn.get("arguments"));
                    call.setArgumentsJson(argsJson.isEmpty() ? "{}" : argsJson);
                    call.setArguments(parseArgsMap(call.getArgumentsJson()));
                }
                list.add(call);
            }
            out.setToolCalls(list);
        }
        return out;
    }

    /**
     * 将统一消息列表转为 OpenAI messages 数组（含 tool / tool_calls）。
     */
    private ArrayNode toMessagesArray(List<ChatMessage> messages) {
        ArrayNode arr = objectMapper.createArrayNode();
        if (messages == null) {
            return arr;
        }
        for (ChatMessage m : messages) {
            if (m == null || m.getRole() == null) {
                continue;
            }
            ObjectNode node = objectMapper.createObjectNode();
            node.put("role", m.getRole());
            if ("tool".equals(m.getRole())) {
                if (m.getToolCallId() != null) {
                    node.put("tool_call_id", m.getToolCallId());
                }
                if (m.getName() != null) {
                    node.put("name", m.getName());
                }
                node.put("content", m.getContent() != null ? m.getContent() : "");
            } else if ("assistant".equals(m.getRole()) && m.getToolCalls() != null && !m.getToolCalls().isEmpty()) {
                if (m.getContent() != null) {
                    node.put("content", m.getContent());
                } else {
                    node.putNull("content");
                }
                ArrayNode tcs = objectMapper.createArrayNode();
                for (ChatMessage.ToolCall tc : m.getToolCalls()) {
                    ObjectNode tcNode = objectMapper.createObjectNode();
                    tcNode.put("id", tc.getId() != null ? tc.getId() : "");
                    tcNode.put("type", "function");
                    ObjectNode fn = objectMapper.createObjectNode();
                    fn.put("name", tc.getName() != null ? tc.getName() : "");
                    fn.put("arguments", tc.getArgumentsJson() != null ? tc.getArgumentsJson() : "{}");
                    tcNode.set("function", fn);
                    tcs.add(tcNode);
                }
                node.set("tool_calls", tcs);
            } else {
                node.put("content", m.getContent() != null ? m.getContent() : "");
            }
            arr.add(node);
        }
        return arr;
    }

    /** 将工具参数字符串解析为 Map，失败时返回空 Map */
    private Map<String, Object> parseArgsMap(String argsJson) {
        try {
            JsonNode node = objectMapper.readTree(argsJson == null || argsJson.isBlank() ? "{}" : argsJson);
            if (node == null || !node.isObject()) {
                return new LinkedHashMap<>();
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.convertValue(node, Map.class);
            return map != null ? map : new LinkedHashMap<>();
        } catch (Exception e) {
            LogUtils.warn("[OpenAI] 工具参数 JSON 解析失败: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /** 去掉 baseUrl 末尾斜杠 */
    private static String normalizeBase(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "";
        }
        String b = baseUrl.trim();
        while (b.endsWith("/")) {
            b = b.substring(0, b.length() - 1);
        }
        return b;
    }

    /** 安全读取 JSON 数字节点 */
    private static int asInt(JsonNode n) {
        return n != null && n.isNumber() ? n.asInt() : 0;
    }

    /** 安全读取 JSON 文本节点 */
    private static String text(JsonNode n) {
        if (n == null || n.isNull()) {
            return "";
        }
        return n.asText();
    }

    /** 截断错误信息 */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
