package com.anxin.mcp.host;

import com.anxin.agent.tool.ToolExecutionContext;

/**
 * 工具调用线程内传递 {@link ToolExecutionContext}，供 MCP Client elicitation 回调取 listener/user。
 */
public final class McpToolCallContext {

    private static final ThreadLocal<ToolExecutionContext> CURRENT = new ThreadLocal<>();

    private McpToolCallContext() {
    }

    public static void set(ToolExecutionContext ctx) {
        CURRENT.set(ctx);
    }

    public static ToolExecutionContext get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
