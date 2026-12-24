package com.anxin.mcp.domain.vo;

import java.util.Map;

/**
 * MCP 工具定义（供 GET /api/mcp/tools 与引擎 listTools 使用）。
 */
public class McpToolDef {

    /** 所属服务器名 */
    private String serverName;
    /** 工具名（MCP tools/call 的 name） */
    private String name;
    /** 工具描述 */
    private String description;
    /** JSON Schema（inputSchema） */
    private Map<String, Object> inputSchema;

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Map<String, Object> getInputSchema() {
        return inputSchema;
    }

    public void setInputSchema(Map<String, Object> inputSchema) {
        this.inputSchema = inputSchema;
    }
}
