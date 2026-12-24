package com.anxin.agent.llm;

import java.util.ArrayList;
import java.util.List;

/**
 * LLM 一次调用的统一响应。
 */
public class LlmResponse {

    private String content = "";
    private String reasoningContent = "";
    private List<ChatMessage.ToolCall> toolCalls = new ArrayList<>();
    private int promptTokens;
    private int completionTokens;
    private String finishReason = "";
    private String rawJson = "";

    /** @return 助手主文本（无 tool_call 时即最终答案） */
    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content != null ? content : "";
    }

    /** @return 推理/思考内容 */
    public String getReasoningContent() {
        return reasoningContent;
    }

    public void setReasoningContent(String reasoningContent) {
        this.reasoningContent = reasoningContent != null ? reasoningContent : "";
    }

    /** @return 模型请求调用的工具列表 */
    public List<ChatMessage.ToolCall> getToolCalls() {
        return toolCalls;
    }

    public void setToolCalls(List<ChatMessage.ToolCall> toolCalls) {
        this.toolCalls = toolCalls != null ? toolCalls : new ArrayList<>();
    }

    /** @return 是否包含至少一个 tool_call */
    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }

    /** @return 输入 token 数 */
    public int getPromptTokens() {
        return promptTokens;
    }

    public void setPromptTokens(int promptTokens) {
        this.promptTokens = promptTokens;
    }

    /** @return 输出 token 数 */
    public int getCompletionTokens() {
        return completionTokens;
    }

    public void setCompletionTokens(int completionTokens) {
        this.completionTokens = completionTokens;
    }

    /** @return 结束原因（如 stop、tool_calls） */
    public String getFinishReason() {
        return finishReason;
    }

    public void setFinishReason(String finishReason) {
        this.finishReason = finishReason != null ? finishReason : "";
    }

    /** @return 原始响应 JSON，供调试 */
    public String getRawJson() {
        return rawJson;
    }

    public void setRawJson(String rawJson) {
        this.rawJson = rawJson != null ? rawJson : "";
    }
}
