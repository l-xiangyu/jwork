package com.anxin.employee.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * 员工 Agent 配置（ai_agent_config）。
 */
public class AiAgentConfig extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** Agent 唯一编码 */
    private String code;
    /** 展示名称 */
    private String name;
    /** 来源：system / user */
    private String source;
    /** 工具列表 JSON 文本 */
    private String tools;
    /** 技能列表 JSON 文本 */
    private String skills;
    /** 是否加载全部工作区技能：1=是 */
    private Integer workspaceSkillsAll;
    /** 角色描述 */
    private String role;
    /** 基础指令 */
    private String baseInstructions;
    /** Prompt 片段 code 列表 JSON 文本 */
    private String promptSegmentsCode;
    /** 是否允许本员工挂载 MCP 远端工具：1=是；默认 0 */
    private Integer mcpEnabled;
    /** 可选 MCP server 名白名单 JSON 数组文本；空=不额外限制 */
    private String mcpServerAllowlist;
    /** 配置状态：active / inactive */
    private String status;
    /** 删除标记：0=正常 1=已删 */
    private String delFlag;

    /**
     * 获取主键。
     */
    public String getId() {
        return id;
    }

    /**
     * 设置主键。
     */
    public void setId(String id) {
        this.id = id;
    }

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
    public String getName() {
        return name;
    }

    /**
     * 设置展示名称。
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取来源。
     */
    public String getSource() {
        return source;
    }

    /**
     * 设置来源。
     */
    public void setSource(String source) {
        this.source = source;
    }

    /**
     * 获取工具 JSON。
     */
    public String getTools() {
        return tools;
    }

    /**
     * 设置工具 JSON。
     */
    public void setTools(String tools) {
        this.tools = tools;
    }

    /**
     * 获取技能 JSON。
     */
    public String getSkills() {
        return skills;
    }

    /**
     * 设置技能 JSON。
     */
    public void setSkills(String skills) {
        this.skills = skills;
    }

    /**
     * 获取工作区技能全开标记。
     */
    public Integer getWorkspaceSkillsAll() {
        return workspaceSkillsAll;
    }

    /**
     * 设置工作区技能全开标记。
     */
    public void setWorkspaceSkillsAll(Integer workspaceSkillsAll) {
        this.workspaceSkillsAll = workspaceSkillsAll;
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
     * 获取 Prompt 片段 code JSON。
     */
    public String getPromptSegmentsCode() {
        return promptSegmentsCode;
    }

    /**
     * 设置 Prompt 片段 code JSON。
     */
    public void setPromptSegmentsCode(String promptSegmentsCode) {
        this.promptSegmentsCode = promptSegmentsCode;
    }

    /**
     * 获取 MCP 挂载开关（1=开）。
     */
    public Integer getMcpEnabled() {
        return mcpEnabled;
    }

    /**
     * 设置 MCP 挂载开关。
     */
    public void setMcpEnabled(Integer mcpEnabled) {
        this.mcpEnabled = mcpEnabled;
    }

    /**
     * 获取 MCP server 白名单 JSON。
     */
    public String getMcpServerAllowlist() {
        return mcpServerAllowlist;
    }

    /**
     * 设置 MCP server 白名单 JSON。
     */
    public void setMcpServerAllowlist(String mcpServerAllowlist) {
        this.mcpServerAllowlist = mcpServerAllowlist;
    }

    /**
     * 获取配置状态。
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置配置状态。
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * 获取删除标记。
     */
    public String getDelFlag() {
        return delFlag;
    }

    /**
     * 设置删除标记。
     */
    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
