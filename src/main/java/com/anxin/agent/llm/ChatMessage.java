package com.anxin.agent.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 统一 LLM 对话消息（对引擎暴露；协议差异由 Provider 消化）。
 */
public class ChatMessage {

    private String role;
    private String content;
    private String name;
    private String toolCallId;
    private String reasoningContent;
    private List<ToolCall> toolCalls = new ArrayList<>();

    /** 无参构造，供反序列化使用 */
    public ChatMessage() {
    }

    /**
     * @param role    消息角色：system / user / assistant / tool
     * @param content 文本内容
     */
    public ChatMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }

    /** 构造 system 消息 */
    public static ChatMessage system(String content) {
        return new ChatMessage("system", content);
    }

    /** 构造 user 消息 */
    public static ChatMessage user(String content) {
        return new ChatMessage("user", content);
    }

    /** 构造 assistant 消息（无 tool_calls） */
    public static ChatMessage assistant(String content) {
        return new ChatMessage("assistant", content);
    }

    /**
     * 构造 tool 结果消息，供下一轮 LLM 消费。
     *
     * @param toolCallId 对应的 tool_call id
     * @param name       工具名
     * @param content    工具返回文本
     */
    public static ChatMessage toolResult(String toolCallId, String name, String content) {
        ChatMessage m = new ChatMessage("tool", content);
        m.setToolCallId(toolCallId);
        m.setName(name);
        return m;
    }

    /** @return 消息角色 */
    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    /** @return 主文本内容 */
    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    /** @return 工具名（role=tool 时） */
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    /** @return 关联的 tool_call id（role=tool 时） */
    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    /** @return 推理/思考内容（部分模型单独字段） */
    public String getReasoningContent() {
        return reasoningContent;
    }

    public void setReasoningContent(String reasoningContent) {
        this.reasoningContent = reasoningContent;
    }

    /** @return assistant 消息附带的 tool_calls */
    public List<ToolCall> getToolCalls() {
        return toolCalls;
    }

    public void setToolCalls(List<ToolCall> toolCalls) {
        this.toolCalls = toolCalls != null ? toolCalls : new ArrayList<>();
    }

    /**
     * 单次工具调用。
     */
    public static class ToolCall {
        private String id;
        private String name;
        private String argumentsJson;
        private Map<String, Object> arguments;

        /** @return tool_call 唯一 id */
        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        /** @return 工具函数名 */
        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        /** @return 原始 JSON 参数字符串 */
        public String getArgumentsJson() {
            return argumentsJson;
        }

        public void setArgumentsJson(String argumentsJson) {
            this.argumentsJson = argumentsJson;
        }

        /** @return 已解析的参数 Map */
        public Map<String, Object> getArguments() {
            return arguments;
        }

        public void setArguments(Map<String, Object> arguments) {
            this.arguments = arguments;
        }
    }
}
