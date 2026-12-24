package com.anxin.agent.engine.domain;

import java.util.Date;

/**
 * 审计日志实体，对应 {@code ai_audit_log}。
 */
public class AiAuditLog {

    private Long id;
    private String action;
    private String operator;
    private String targetType;
    private String targetId;
    private String detail;
    private String ipAddress;
    private String status;
    private Date createdAt;

    /** @return 主键 */
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /** @return 动作类型 */
    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    /** @return 操作人 ID */
    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    /** @return 目标类型 */
    public String getTargetType() {
        return targetType;
    }

    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    /** @return 目标标识 */
    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    /** @return 详情文本 */
    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    /** @return 客户端 IP（可选） */
    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    /** @return 状态：success / error */
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    /** @return 创建时间 */
    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }
}
