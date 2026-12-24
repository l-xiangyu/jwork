package com.anxin.approval.domain;

import java.util.Date;

/**
 * 审批日志实体，对应表 {@code ai_approval_log}。
 * <p>
 * 仅在审批进入终态（批准 / 拒绝 / 超时拒绝）时落库一条记录。
 */
public class ApprovalLog {

    /** 自增主键 */
    private Integer id;
    /** 审批请求 ID（由引擎生成，与内存态 pending 对应） */
    private String requestId;
    /** 触发审批的工具名，如 shell_exec */
    private String toolName;
    /** 工具参数快照（入库前可能截断至 1000 字符） */
    private String toolArgs;
    /** 终态结果：approved / rejected */
    private String result;
    /** 拒绝或超时等原因说明；批准时可为空串 */
    private String reason;
    /** 发起审批的用户 ID */
    private String userId;
    /** 落库时间 */
    private Date createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getToolArgs() {
        return toolArgs;
    }

    public void setToolArgs(String toolArgs) {
        this.toolArgs = toolArgs;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }
}
