package com.anxin.agent.turn;

import com.anxin.agent.tool.ToolExecutionContext;

import java.util.Map;

/**
 * 本轮工具调用路由：命中后由 handler 执行（不经 ToolRegistry 永久注册）。
 */
public final class TurnToolRoute {

    private final String llmName;
    private final boolean requiresApproval;
    private final TurnToolHandler handler;

    public TurnToolRoute(String llmName, boolean requiresApproval, TurnToolHandler handler) {
        if (llmName == null || llmName.isBlank() || handler == null) {
            throw new IllegalArgumentException("llmName/handler required");
        }
        this.llmName = llmName.trim();
        this.requiresApproval = requiresApproval;
        this.handler = handler;
    }

    public String llmName() {
        return llmName;
    }

    public boolean requiresApproval() {
        return requiresApproval;
    }

    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        return handler.execute(args, ctx);
    }

    @FunctionalInterface
    public interface TurnToolHandler {
        String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception;
    }
}
