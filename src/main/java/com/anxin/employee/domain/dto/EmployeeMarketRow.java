package com.anxin.employee.domain.dto;

/**
 * 市场/员工列表查询行（skills 为 JSON 文本）。
 */
public class EmployeeMarketRow {

    /** 发布记录主键 */
    private String id;
    /** Agent 编码 */
    private String agentCode;
    /** 展示名称 */
    private String name;
    /** 角色描述 */
    private String role;
    /** 员工描述（base_instructions） */
    private String description;
    /** 版本号 */
    private String version;
    /** 技能 JSON 文本 */
    private String skills;
    /** 发布状态 */
    private String status;
    /** 发布方 */
    private String publisher;
    /** 市场图标（当前用名称占位） */
    private String icon;
    /** 市场描述 */
    private String itemDesc;

    /**
     * 获取发布记录主键。
     */
    public String getId() {
        return id;
    }

    /**
     * 设置发布记录主键。
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取 Agent 编码。
     */
    public String getAgentCode() {
        return agentCode;
    }

    /**
     * 设置 Agent 编码。
     */
    public void setAgentCode(String agentCode) {
        this.agentCode = agentCode;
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
     * 获取用户描述。
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置用户描述。
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取版本号。
     */
    public String getVersion() {
        return version;
    }

    /**
     * 设置版本号。
     */
    public void setVersion(String version) {
        this.version = version;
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
     * 获取发布状态。
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置发布状态。
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * 获取发布方。
     */
    public String getPublisher() {
        return publisher;
    }

    /**
     * 设置发布方。
     */
    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    /**
     * 获取市场图标。
     */
    public String getIcon() {
        return icon;
    }

    /**
     * 设置市场图标。
     */
    public void setIcon(String icon) {
        this.icon = icon;
    }

    /**
     * 获取市场描述。
     */
    public String getItemDesc() {
        return itemDesc;
    }

    /**
     * 设置市场描述。
     */
    public void setItemDesc(String itemDesc) {
        this.itemDesc = itemDesc;
    }
}
