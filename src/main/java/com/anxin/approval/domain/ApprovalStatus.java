package com.anxin.approval.domain;

/**
 * 审批内存态枚举，供引擎通过 {@code getStatus} 查询。
 * <p>
 * 状态流转：{@link #PENDING} → {@link #APPROVED} 或 {@link #REJECTED}（含超时自动拒绝）。
 */
public enum ApprovalStatus {

    /** 已登记，等待用户或超时处理 */
    PENDING,

    /** 用户已批准，引擎可继续执行高危工具 */
    APPROVED,

    /** 用户拒绝，或超时自动拒绝 */
    REJECTED
}
