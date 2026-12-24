package com.anxin.agent.tool;

import com.anxin.agent.context.EngineEventListener;
import com.anxin.agent.llm.ChatMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 单次工具执行上下文（由引擎注入）。
 */
public class ToolExecutionContext {

    private String projectId;
    /** 发起本轮引擎的用户 ID（ask_user 归属） */
    private String userId;
    private List<ChatMessage> messages = new ArrayList<>();
    private EngineEventListener listener = EngineEventListener.NOOP;
    private Map<String, Object> extras;

    /** @return 当前项目 ID */
    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    /** @return 当前对话消息（工具可读写，如压缩历史） */
    public List<ChatMessage> getMessages() {
        return messages;
    }

    public void setMessages(List<ChatMessage> messages) {
        this.messages = messages != null ? messages : new ArrayList<>();
    }

    /** @return 事件监听器，永不为 null */
    public EngineEventListener getListener() {
        return listener != null ? listener : EngineEventListener.NOOP;
    }

    public void setListener(EngineEventListener listener) {
        this.listener = listener;
    }

    /** @return 扩展字段（可选） */
    public Map<String, Object> getExtras() {
        return extras;
    }

    public void setExtras(Map<String, Object> extras) {
        this.extras = extras;
    }
}
