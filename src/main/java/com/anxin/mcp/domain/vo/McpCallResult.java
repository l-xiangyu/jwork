package com.anxin.mcp.domain.vo;

/**
 * MCP 工具调用结果（供引擎 callTool 使用）。
 */
public class McpCallResult {

    private final boolean success;
    private final String content;

    public McpCallResult(boolean success, String content) {
        this.success = success;
        this.content = content != null ? content : "";
    }

    public boolean isSuccess() {
        return success;
    }

    public String getContent() {
        return content;
    }
}
