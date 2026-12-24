package com.anxin.employee.domain.vo;

/**
 * 系统 Agent 管理列表项。
 */
public class AgentAdminItemVO {

    /** Agent 编码 */
    private String agentCode;
    /** 展示名称 */
    private String agentName;
    /** 版本号 */
    private String version;
    /** 描述 */
    private String description;
    /** 发布状态 */
    private String status;
    /** 发布方 */
    private String publisher;
    /** 最近更新时间（格式化字符串） */
    private String updatedAt;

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
    public String getAgentName() {
        return agentName;
    }

    /**
     * 设置展示名称。
     */
    public void setAgentName(String agentName) {
        this.agentName = agentName;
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
     * 获取描述。
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置描述。
     */
    public void setDescription(String description) {
        this.description = description;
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
     * 获取最近更新时间。
     */
    public String getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置最近更新时间。
     */
    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
