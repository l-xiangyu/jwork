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
import java.util.function.BooleanSupplier;

/**
 * Anthropic Messages API；响应转为统一 {@link LlmResponse}（OpenAI 语义）。
 */
public class AnthropicProvider implements LlmProvider {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    /**
     * 构造 Anthropic HTTP 客户端。
     *
     * @param objectMapper JSON 序列化器
     */
    public AnthropicProvider(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Override
    public String getProviderName() {
        return "anthropic";
    }

    @Override
    public LlmResponse callLlm(String model,
                               List<ChatMessage> messages,
                               String toolsJson,
                               String apiKey,
                               String baseUrl,
                               int timeoutSeconds) throws Exception {
        String url = normalizeBase(baseUrl) + "/messages";
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", 8192);
        String system = extractSystem(messages);
        if (!system.isEmpty()) {
            body.put("system", system);
        }
        body.set("messages", toAnthropicMessages(messages));
        if (toolsJson != null && !toolsJson.isBlank() && !"[]".equals(toolsJson.trim())) {
            body.set("tools", toAnthropicTools(toolsJson));
        }
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .header("Content-Type", "application/json")
                .header("x-api-key", apiKey != null ? apiKey : "")
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Anthropic HTTP " + response.statusCode() + ": " + truncate(response.body(), 500));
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
        String url = normalizeBase(baseUrl) + "/messages";
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", 8192);
        body.put("stream", true);
        String system = extractSystem(messages);
        if (!system.isEmpty()) {
            body.put("system", system);
        }
        body.set("messages", toAnthropicMessages(messages));
        if (toolsJson != null && !toolsJson.isBlank() && !"[]".equals(toolsJson.trim())) {
            body.set("tools", toAnthropicTools(toolsJson));
        }
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .header("Content-Type", "application/json")
                .header("x-api-key", apiKey != null ? apiKey : "")
                .header("anthropic-version", "2023-06-01")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String errBody = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
            throw new IllegalStateException("Anthropic HTTP " + response.statusCode() + ": " + truncate(errBody, 500));
        }

        StringBuilder textBuf = new StringBuilder();
        List<ChatMessage.ToolCall> toolCalls = new ArrayList<>();
        ChatMessage.ToolCall currentTool = null;
        StringBuilder currentToolArgs = null;
        // 节流状态：[0]=上次推送时间 ms，[1]=上次已推送的 args 长度
        long[] toolArgsEmitState = new long[]{0L, 0L};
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
                if (line.isEmpty() || line.startsWith("event:")) {
                    continue;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String payload = line.substring(5).trim();
                if (payload.isEmpty()) {
                    continue;
                }
                JsonNode root;
                try {
                    root = objectMapper.readTree(payload);
                } catch (Exception e) {
                    LogUtils.warn("[Anthropic-stream] 跳过非法 chunk: {}", e.getMessage());
                    continue;
                }
                String type = text(root.get("type"));
                if ("content_block_start".equals(type)) {
                    JsonNode block = root.get("content_block");
                    if (block != null && "tool_use".equals(text(block.get("type")))) {
                        // 新 tool_use 块：先记下 id/name，参数走后续 input_json_delta
                        currentTool = new ChatMessage.ToolCall();
                        currentTool.setId(text(block.get("id")));
                        currentTool.setName(text(block.get("name")));
                        currentToolArgs = new StringBuilder();
                        if (currentTool.getName() != null && !currentTool.getName().isBlank()) {
                            // 名先到：立刻 preparing，避免大参数流期间 UI 空白
                            listener.onToolCallPreparing(
                                    currentTool.getId() != null ? currentTool.getId() : "",
                                    currentTool.getName());
                        }
                    }
                } else if ("content_block_delta".equals(type)) {
                    JsonNode delta = root.get("delta");
                    if (delta == null) {
                        continue;
                    }
                    String deltaType = text(delta.get("type"));
                    if ("text_delta".equals(deltaType)) {
                        String piece = text(delta.get("text"));
                        if (!piece.isEmpty()) {
                            textBuf.append(piece);
                            listener.onContent(textBuf.toString());
                        }
                    } else if ("input_json_delta".equals(deltaType) && currentToolArgs != null) {
                        // 参数碎片追加后节流推给上层做预览
                        currentToolArgs.append(text(delta.get("partial_json")));
                        maybeEmitAnthropicToolArgs(listener, currentTool, currentToolArgs, toolArgsEmitState, false);
                    } else if ("thinking_delta".equals(deltaType)) {
                        // Anthropic extended thinking（若开通）
                        // 此处无单独 reasoning 缓冲时并入 thinking 通道需累计；简化：忽略或拼入
                    }
                } else if ("content_block_stop".equals(type)) {
                    if (currentTool != null) {
                        String argsJson = currentToolArgs != null && currentToolArgs.length() > 0
                                ? currentToolArgs.toString() : "{}";
                        // 块结束：强制再推一次，避免节流丢掉尾部
                        maybeEmitAnthropicToolArgs(listener, currentTool, currentToolArgs, toolArgsEmitState, true);
                        currentTool.setArgumentsJson(argsJson);
                        currentTool.setArguments(parseArgsMap(argsJson));
                        toolCalls.add(currentTool);
                        currentTool = null;
                        currentToolArgs = null;
                        // 重置节流状态，供下一个 tool_use 块使用
                        toolArgsEmitState[0] = 0L;
                        toolArgsEmitState[1] = 0L;
                    }
                } else if ("message_delta".equals(type)) {
                    JsonNode delta = root.get("delta");
                    if (delta != null) {
                        String sr = text(delta.get("stop_reason"));
                        if (!sr.isEmpty()) {
                            finishReason = sr;
                        }
                    }
                    JsonNode usage = root.get("usage");
                    if (usage != null && usage.isObject()) {
                        completionTokens = asInt(usage.get("output_tokens"));
                    }
                } else if ("message_start".equals(type)) {
                    JsonNode message = root.get("message");
                    if (message != null) {
                        JsonNode usage = message.get("usage");
                        if (usage != null && usage.isObject()) {
                            promptTokens = asInt(usage.get("input_tokens"));
                        }
                    }
                }
            }
        }

        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }

        LlmResponse out = new LlmResponse();
        out.setContent(textBuf.toString());
        out.setToolCalls(toolCalls);
        out.setFinishReason(finishReason);
        out.setPromptTokens(promptTokens);
        out.setCompletionTokens(completionTokens);
        // 流式过程中已推 content；不再整段重推，避免落库/UI 重复人话段
        return out;
    }

    /**
     * 解析 Anthropic Messages API 响应为统一 {@link LlmResponse}。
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
            out.setPromptTokens(asInt(usage.get("input_tokens")));
            out.setCompletionTokens(asInt(usage.get("output_tokens")));
        }
        out.setFinishReason(text(root.get("stop_reason")));
        JsonNode content = root.get("content");
        if (content == null || !content.isArray()) {
            return out;
        }
        StringBuilder textBuf = new StringBuilder();
        List<ChatMessage.ToolCall> toolCalls = new ArrayList<>();
        for (JsonNode block : content) {
            String type = text(block.get("type"));
            if ("text".equals(type)) {
                if (!textBuf.isEmpty()) {
                    textBuf.append('\n');
                }
                textBuf.append(text(block.get("text")));
            } else if ("tool_use".equals(type)) {
                ChatMessage.ToolCall call = new ChatMessage.ToolCall();
                call.setId(text(block.get("id")));
                call.setName(text(block.get("name")));
                JsonNode input = block.get("input");
                String argsJson = input != null ? objectMapper.writeValueAsString(input) : "{}";
                call.setArgumentsJson(argsJson);
                call.setArguments(parseArgsMap(argsJson));
                toolCalls.add(call);
            }
        }
        out.setContent(textBuf.toString());
        out.setToolCalls(toolCalls);
        return out;
    }

    /**
     * 从消息列表提取所有 system 角色内容，拼为 Anthropic 的 system 字段。
     */
    private String extractSystem(List<ChatMessage> messages) {
        if (messages == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ChatMessage m : messages) {
            if (m != null && "system".equals(m.getRole()) && m.getContent() != null) {
                if (!sb.isEmpty()) {
                    sb.append("\n\n");
                }
                sb.append(m.getContent());
            }
        }
        return sb.toString();
    }

    /**
     * 将统一消息列表转为 Anthropic messages 数组（含 tool_use / tool_result 块）。
     */
    private ArrayNode toAnthropicMessages(List<ChatMessage> messages) throws Exception {
        ArrayNode arr = objectMapper.createArrayNode();
        if (messages == null) {
            return arr;
        }
        // 将连续 tool 结果合并为一条 user message（Anthropic 要求）
        List<ChatMessage> pendingTools = new ArrayList<>();
        for (ChatMessage m : messages) {
            if (m == null || m.getRole() == null || "system".equals(m.getRole())) {
                continue;
            }
            if ("tool".equals(m.getRole())) {
                pendingTools.add(m);
                continue;
            }
            flushToolResults(arr, pendingTools);
            pendingTools.clear();
            if ("assistant".equals(m.getRole())) {
                ObjectNode node = objectMapper.createObjectNode();
                node.put("role", "assistant");
                ArrayNode content = objectMapper.createArrayNode();
                if (m.getContent() != null && !m.getContent().isEmpty()) {
                    ObjectNode text = objectMapper.createObjectNode();
                    text.put("type", "text");
                    text.put("text", m.getContent());
                    content.add(text);
                }
                if (m.getToolCalls() != null) {
                    for (ChatMessage.ToolCall tc : m.getToolCalls()) {
                        ObjectNode toolUse = objectMapper.createObjectNode();
                        toolUse.put("type", "tool_use");
                        toolUse.put("id", tc.getId() != null ? tc.getId() : "");
                        toolUse.put("name", tc.getName() != null ? tc.getName() : "");
                        JsonNode input = objectMapper.readTree(
                                tc.getArgumentsJson() != null ? tc.getArgumentsJson() : "{}");
                        toolUse.set("input", input);
                        content.add(toolUse);
                    }
                }
                if (content.isEmpty()) {
                    ObjectNode text = objectMapper.createObjectNode();
                    text.put("type", "text");
                    text.put("text", "");
                    content.add(text);
                }
                node.set("content", content);
                arr.add(node);
            } else {
                ObjectNode node = objectMapper.createObjectNode();
                node.put("role", "user");
                node.put("content", m.getContent() != null ? m.getContent() : "");
                arr.add(node);
            }
        }
        flushToolResults(arr, pendingTools);
        return arr;
    }

    /**
     * 将累积的 tool 结果合并为一条 user message（Anthropic 协议要求）。
     */
    private void flushToolResults(ArrayNode arr, List<ChatMessage> pendingTools) {
        if (pendingTools == null || pendingTools.isEmpty()) {
            return;
        }
        ObjectNode node = objectMapper.createObjectNode();
        node.put("role", "user");
        ArrayNode content = objectMapper.createArrayNode();
        for (ChatMessage m : pendingTools) {
            ObjectNode block = objectMapper.createObjectNode();
            block.put("type", "tool_result");
            block.put("tool_use_id", m.getToolCallId() != null ? m.getToolCallId() : "");
            block.put("content", m.getContent() != null ? m.getContent() : "");
            content.add(block);
        }
        node.set("content", content);
        arr.add(node);
    }

    /**
     * 将 OpenAI 风格 tools JSON 转为 Anthropic tools 数组。
     */
    private ArrayNode toAnthropicTools(String toolsJson) throws Exception {
        JsonNode openaiTools = objectMapper.readTree(toolsJson);
        ArrayNode out = objectMapper.createArrayNode();
        if (!openaiTools.isArray()) {
            return out;
        }
        for (JsonNode t : openaiTools) {
            JsonNode fn = t.get("function");
            if (fn == null || !fn.isObject()) {
                continue;
            }
            ObjectNode tool = objectMapper.createObjectNode();
            tool.put("name", text(fn.get("name")));
            tool.put("description", text(fn.get("description")));
            JsonNode params = fn.get("parameters");
            tool.set("input_schema", params != null ? params : objectMapper.createObjectNode());
            out.add(tool);
        }
        return out;
    }

    /** 将工具参数字符串解析为 Map，失败时返回空 Map */
    private Map<String, Object> parseArgsMap(String argsJson) {
        try {
            JsonNode node = objectMapper.readTree(argsJson == null || argsJson.isBlank() ? "{}" : argsJson);
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.convertValue(node, Map.class);
            return map != null ? map : new LinkedHashMap<>();
        } catch (Exception e) {
            LogUtils.warn("[Anthropic] 工具参数解析失败: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /** 去掉 baseUrl 末尾斜杠，便于拼接路径 */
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
    private static final long ARGS_EMIT_MIN_INTERVAL_MS = 200L;
    private static final int ARGS_EMIT_MIN_CHARS = 400;

    /**
     * 节流推送工具参数累计 JSON，供前端通用参数预览（任意工具）。
     * emitState[0]=上次推送时间 ms；emitState[1]=上次已推长度。
     *
     * @param listener  流式回调（可为 null）
     * @param tool      当前 tool_use
     * @param argsBuf   累计 partial_json
     * @param emitState 节流状态二元组
     * @param force     true 时忽略节流（content_block_stop 补尾）
     */
    private static void maybeEmitAnthropicToolArgs(LlmStreamListener listener,
                                                   ChatMessage.ToolCall tool,
                                                   StringBuilder argsBuf,
                                                   long[] emitState,
                                                   boolean force) {
        if (listener == null || tool == null || argsBuf == null || argsBuf.length() == 0) {
            return;
        }
        String name = tool.getName();
        if (name == null || name.isBlank()) {
            return;
        }
        int len = argsBuf.length();
        long now = System.currentTimeMillis();
        // 非强制：增量不够且间隔不够 → 跳过，降低 SSE 频率
        if (!force
                && len - emitState[1] < ARGS_EMIT_MIN_CHARS
                && now - emitState[0] < ARGS_EMIT_MIN_INTERVAL_MS) {
            return;
        }
        if (len == emitState[1]) {
            return; // 无新增
        }
        emitState[0] = now;
        emitState[1] = len;
        listener.onToolCallArgs(
                tool.getId() != null ? tool.getId() : "",
                name,
                argsBuf.toString()); // 累计全文，前端整段替换
    }

    private static int asInt(JsonNode n) {
        return n != null && n.isNumber() ? n.asInt() : 0;
    }

    /** 安全读取 JSON 文本节点，null 返回空串 */
    private static String text(JsonNode n) {
        if (n == null || n.isNull()) {
            return "";
        }
        return n.asText();
    }

    /** 截断错误信息，避免异常消息过长 */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
