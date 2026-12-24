package com.anxin.agent.llm;

/**
 * LLM 流式回调：推送的是累计全文（非单 token delta），便于 SSE/前端整段替换。
 * <p>
 * 工具相关回调为 default 空实现，旧调用方无需改代码；
 * AgentEngine 实现后对外转成 SSE：{@code tool_preparing} / {@code tool_args}。
 */
public interface LlmStreamListener {

    /**
     * 推理/思考累计全文更新（本步内累计，不含跨 ReAct 步骤拼接）。
     *
     * @param cumulativeReasoning 截至当前的完整 reasoning 文本
     */
    void onThinking(String cumulativeReasoning);

    /**
     * 助手正文累计全文更新。
     *
     * @param cumulativeContent 截至当前的完整 content 文本
     */
    void onContent(String cumulativeContent);

    /**
     * 工具调用名首次出现（参数可能仍在流式生成，如超长 HTML）。
     * <p>
     * 任意工具通用：此时立刻通知上层「要调哪个工具了」，便于 UI 占位，
     * 避免等完整 arguments 拼完才露名导致长时间空白。
     *
     * @param toolCallId 可能为空（流式早期尚未下发 id）
     * @param toolName   工具名（如 write_file、http_request）
     */
    default void onToolCallPreparing(String toolCallId, String toolName) {
    }

    /**
     * 工具参数 JSON 累计全文更新（字符串可能仍不完整，不可用于执行）。
     * <p>
     * 任意工具通用：仅供 UI 预览；真正执行必须等本步 stream 结束、拿到完整 tool_call。
     * 调用方可节流后再推 SSE，避免每个字符打爆前端。
     *
     * @param toolCallId               可能为空
     * @param toolName                 工具名
     * @param cumulativeArgumentsJson  截至当前的 arguments 字符串（OpenAI/Anthropic 拼出来的 JSON 文本）
     */
    default void onToolCallArgs(String toolCallId, String toolName, String cumulativeArgumentsJson) {
    }

    /** 空实现：不需要流式回调时使用 */
    LlmStreamListener NOOP = new LlmStreamListener() {
        @Override
        public void onThinking(String cumulativeReasoning) {
        }

        @Override
        public void onContent(String cumulativeContent) {
        }
    };
}
