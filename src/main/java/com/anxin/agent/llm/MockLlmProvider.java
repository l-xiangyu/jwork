package com.anxin.agent.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/**
 * 可编程 Mock LLM，供单测/自测跑通 ReAct 循环。
 */
public class MockLlmProvider implements LlmProvider {

    private final ConcurrentLinkedQueue<LlmResponse> scripted = new ConcurrentLinkedQueue<>();
    private final AtomicInteger callCount = new AtomicInteger();

    @Override
    public String getProviderName() {
        return "mock";
    }

    /**
     * 入队脚本响应；耗尽后默认返回无工具的最终文本。
     */
    public void enqueue(LlmResponse response) {
        if (response != null) {
            scripted.offer(response);
        }
    }

    /**
     * 清空脚本队列与调用计数。
     */
    public void clear() {
        scripted.clear();
        callCount.set(0);
    }

    /**
     * 返回累计调用次数（自测断言用）。
     *
     * @return callLlm 被调用次数
     */
    public int getCallCount() {
        return callCount.get();
    }

    /**
     * 构造一次带 tool_call 的响应。
     */
    public static LlmResponse toolCall(String id, String name, String argsJson) {
        LlmResponse r = new LlmResponse();
        r.setContent("");
        ChatMessage.ToolCall tc = new ChatMessage.ToolCall();
        tc.setId(id);
        tc.setName(name);
        tc.setArgumentsJson(argsJson != null ? argsJson : "{}");
        // 简单解析 "key":"value" 供自测；复杂 JSON 由真实 Provider 填充
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        if (argsJson != null && argsJson.contains("\"text\"")) {
            int i = argsJson.indexOf("\"text\"");
            int c = argsJson.indexOf(':', i);
            int q1 = argsJson.indexOf('"', c + 1);
            int q2 = argsJson.indexOf('"', q1 + 1);
            if (q1 >= 0 && q2 > q1) {
                map.put("text", argsJson.substring(q1 + 1, q2));
            }
        }
        tc.setArguments(map);
        java.util.List<ChatMessage.ToolCall> list = new java.util.ArrayList<>();
        list.add(tc);
        r.setToolCalls(list);
        r.setPromptTokens(10);
        r.setCompletionTokens(5);
        return r;
    }

    /**
     * 构造最终文本响应（无 tool_call → done）。
     */
    public static LlmResponse text(String content) {
        LlmResponse r = new LlmResponse();
        r.setContent(content != null ? content : "");
        r.setPromptTokens(10);
        r.setCompletionTokens(5);
        return r;
    }

    /**
     * 按脚本队列返回响应；耗尽后默认返回 mock-done 文本。
     */
    @Override
    public LlmResponse callLlm(String model,
                               List<ChatMessage> messages,
                               String toolsJson,
                               String apiKey,
                               String baseUrl,
                               int timeoutSeconds) {
        callCount.incrementAndGet();
        LlmResponse next = scripted.poll();
        if (next != null) {
            return next;
        }
        return text("mock-done");
    }

    /**
     * 将脚本响应按小块推送累计全文（自测打字机）；有 tool_calls 时只推正文再返回。
     */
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
        LlmResponse response = callLlm(model, messages, toolsJson, apiKey, baseUrl, timeoutSeconds);
        emitChunks(response.getReasoningContent(), listener::onThinking, abortCheck);
        emitChunks(response.getContent(), listener::onContent, abortCheck);
        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }
        return response;
    }

    private static void emitChunks(String full,
                                   java.util.function.Consumer<String> emit,
                                   BooleanSupplier abortCheck) throws LlmAbortedException {
        if (full == null || full.isEmpty()) {
            return;
        }
        int step = Math.max(1, Math.min(8, full.length() / 4));
        for (int i = step; i < full.length(); i += step) {
            if (abortCheck != null && abortCheck.getAsBoolean()) {
                throw new LlmAbortedException();
            }
            emit.accept(full.substring(0, i));
        }
        emit.accept(full);
    }
}
