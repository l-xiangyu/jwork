package com.anxin.employee.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * 员工发布记录（ai_agent_publish）。
 */
public class AiAgentPublish extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** 关联 Agent 编码 */
    private String agentCode;
    /** 展示名称（可与 config.name 不同步时兜底） */
    private String agentName;
    /** 版本号 */
    private String version;
    /** 市场描述 */
    private String description;
    /** 发布状态：published / draft / deprecated */
    private String status;
    /** 发布方：system / custom */
    private String publisher;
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
     * 获取市场描述。
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置市场描述。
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
