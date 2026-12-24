package com.anxin.agent.llm;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * LLM 提供商抽象：AgentEngine 不感知协议差异。
 */
public interface LlmProvider {

    /**
     * 同步调用大模型。
     *
     * @param model           模型名
     * @param messages        对话消息
     * @param toolsJson       OpenAI 风格 tools JSON 数组文本；空则不传 tools
     * @param apiKey          API Key
     * @param baseUrl         服务根地址
     * @param timeoutSeconds  超时秒
     * @return 统一响应
     */
    LlmResponse callLlm(String model,
                        List<ChatMessage> messages,
                        String toolsJson,
                        String apiKey,
                        String baseUrl,
                        int timeoutSeconds) throws Exception;

    /**
     * 流式调用：过程中通过 {@link LlmStreamListener} 推送 thinking/content<strong>累计全文</strong>；
     * 返回与同步调用同等语义的完整 {@link LlmResponse}（含 tool_calls）。
     * <p>
     * 默认实现：走 {@link #callLlm} 后各推一次（非真流式）；真实 Provider 应覆盖。
     *
     * @param streamListener 流式回调，null 视为 NOOP
     * @param abortCheck     返回 true 时中止并抛 {@link LlmAbortedException}；null 不检查
     */
    default LlmResponse streamLlm(String model,
                                  List<ChatMessage> messages,
                                  String toolsJson,
                                  String apiKey,
                                  String baseUrl,
                                  int timeoutSeconds,
                                  LlmStreamListener streamListener,
                                  BooleanSupplier abortCheck) throws Exception {
        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }
        LlmResponse response = callLlm(model, messages, toolsJson, apiKey, baseUrl, timeoutSeconds);
        if (abortCheck != null && abortCheck.getAsBoolean()) {
            throw new LlmAbortedException();
        }
        LlmStreamListener listener = streamListener != null ? streamListener : LlmStreamListener.NOOP;
        if (response.getReasoningContent() != null && !response.getReasoningContent().isBlank()) {
            listener.onThinking(response.getReasoningContent());
        }
        if (response.getContent() != null && !response.getContent().isBlank()) {
            listener.onContent(response.getContent());
        }
        return response;
    }

    /**
     * 从原始响应 JSON 提取 token 用量（可在 callLlm 内已填）。
     *
     * @param rawJson 原始响应
     * @param target  待填充的 LlmResponse
     */
    default void extractTokenUsage(String rawJson, LlmResponse target) {
        // 默认空实现；各 Provider 自行解析
    }

    /**
     * 提供商标识，如 openai-compatible / anthropic / mock。
     *
     * @return 唯一 provider 名称
     */
    String getProviderName();
}
