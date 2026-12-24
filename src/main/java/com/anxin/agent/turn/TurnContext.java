package com.anxin.agent.turn;

import com.anxin.agent.engine.AgentRunRequest;

import java.util.List;

/**
 * 本轮工具扩展上下文（与具体业务源无关）。
 */
public final class TurnContext {

    private final AgentRunRequest request;
    private final String turnId;

    public TurnContext(AgentRunRequest request, String turnId) {
        this.request = request;
        this.turnId = turnId != null ? turnId : "";
    }

    public AgentRunRequest request() {
        return request;
    }

    public String turnId() {
        return turnId;
    }

    public String userId() {
        return request != null ? request.getUserId() : null;
    }

    public String projectId() {
        return request != null ? request.getProjectId() : null;
    }

    public List<String> mcpServerAllowlist() {
        return request != null ? request.getMcpServerAllowlist() : null;
    }
}
