package com.anxin.agent.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 编译后的 Agent 配置，供引擎加载使用。
 */
public class AgentConfig {

    /** Agent 唯一编码 */
    private String code = "";
    /** 展示名称 */
    private String displayName = "";
    /** 配置来源路径（如 db://uuid） */
    private String sourcePath = "";
    /** 拼接后的完整系统提示词 */
    private String systemPrompt = "";
    /** 角色描述 */
    private String role = "";
    /** 基础指令 */
    private String baseInstructions = "";
    /** Prompt 片段（code → content），保持插入顺序 */
    private Map<String, String> promptSegments = new LinkedHashMap<>();
    /** 可用工具 code 列表 */
    private List<String> tools = new ArrayList<>();
    /** 系统技能 code 列表 */
    private List<String> systemSkills = new ArrayList<>();
    /** 工作区技能通配符（"*" 表示全部） */
    private String workspaceSkills = "";
    /** 是否允许本轮挂载 MCP 远端工具（闸门 1）；默认 false */
    private boolean mcpEnabled = false;
    /** 员工级 MCP server 白名单；空=不额外限制 */
    private List<String> mcpServerAllowlist = new ArrayList<>();

    /**
     * 获取 Agent 编码。
     */
    public String getCode() {
        return code;
    }

    /**
     * 设置 Agent 编码。
     */
    public void setCode(String code) {
        this.code = code;
    }

    /**
     * 获取展示名称。
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 设置展示名称。
     */
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    /**
     * 获取配置来源路径。
     */
    public String getSourcePath() {
        return sourcePath;
    }

    /**
     * 设置配置来源路径。
     */
    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath;
    }

    /**
     * 获取完整系统提示词。
     */
    public String getSystemPrompt() {
        return systemPrompt;
    }

    /**
     * 设置完整系统提示词。
     */
    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    /**
     * 获取角色描述。
     */
    public String getRole() {
        return role;
    }

    /**
     * 设置角色描述。
     */
    public void setRole(String role) {
        this.role = role;
    }

    /**
     * 获取基础指令。
     */
    public String getBaseInstructions() {
        return baseInstructions;
    }

    /**
     * 设置基础指令。
     */
    public void setBaseInstructions(String baseInstructions) {
        this.baseInstructions = baseInstructions;
    }

    /**
     * 获取 Prompt 片段映射。
     */
    public Map<String, String> getPromptSegments() {
        return promptSegments;
    }

    /**
     * 设置 Prompt 片段映射。
     */
    public void setPromptSegments(Map<String, String> promptSegments) {
        this.promptSegments = promptSegments;
    }

    /**
     * 获取工具 code 列表。
     */
    public List<String> getTools() {
        return tools;
    }

    /**
     * 设置工具 code 列表。
     */
    public void setTools(List<String> tools) {
        this.tools = tools;
    }

    /**
     * 获取系统技能 code 列表。
     */
    public List<String> getSystemSkills() {
        return systemSkills;
    }

    /**
     * 设置系统技能 code 列表。
     */
    public void setSystemSkills(List<String> systemSkills) {
        this.systemSkills = systemSkills;
    }

    /**
     * 获取工作区技能通配符。
     */
    public String getWorkspaceSkills() {
        return workspaceSkills;
    }

    /**
     * 设置工作区技能通配符。
     */
    public void setWorkspaceSkills(String workspaceSkills) {
        this.workspaceSkills = workspaceSkills;
    }

    /**
     * 是否允许挂载 MCP 远端工具。
     */
    public boolean isMcpEnabled() {
        return mcpEnabled;
    }

    /**
     * 设置 MCP 挂载开关。
     */
    public void setMcpEnabled(boolean mcpEnabled) {
        this.mcpEnabled = mcpEnabled;
    }

    /**
     * 获取员工级 MCP server 白名单。
     */
    public List<String> getMcpServerAllowlist() {
        return mcpServerAllowlist;
    }

    /**
     * 设置员工级 MCP server 白名单。
     */
    public void setMcpServerAllowlist(List<String> mcpServerAllowlist) {
        this.mcpServerAllowlist = mcpServerAllowlist != null ? mcpServerAllowlist : new ArrayList<>();
    }
}
