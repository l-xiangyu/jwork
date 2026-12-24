package com.anxin.mcp.domain.vo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MCP Prompt 目录项（prompts/list）。
 */
public class McpPromptDef {

    private String serverName;
    private String name;
    private String title;
    private String description;
    private List<Map<String, Object>> arguments = new ArrayList<>();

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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Map<String, Object>> getArguments() {
        return arguments;
    }

    public void setArguments(List<Map<String, Object>> arguments) {
        this.arguments = arguments != null ? arguments : new ArrayList<>();
    }
}
