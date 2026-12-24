package com.anxin.approval.service;

import com.anxin.approval.domain.ApprovalLog;
import com.anxin.approval.domain.ApprovalStatus;

import java.util.List;

/**
 * 审批服务契约。
 * <p>
 * 职责拆分：
 * <ul>
 *   <li>内存态：供引擎高危工具 register / getStatus / submitApproval</li>
 *   <li>持久化：终态写入 {@code ai_approval_log}，供历史查询</li>
 * </ul>
 */
public interface IApprovalService {

    /**
     * 引擎触发高危工具时登记待审批（写入内存 PENDING）。
     *
     * @param requestId 审批请求 ID（由引擎生成，全局唯一）
     * @param toolName  工具名
     * @param toolArgs  工具参数 JSON/文本（过长会截断）
     * @param ownerUserId 发起会话的用户 ID（提交审批时校验归属，防越权）
     * @param ownerSessionId 发起会话 ID，可空
     */
    void register(String requestId, String toolName, String toolArgs,
                  String ownerUserId, String ownerSessionId);

    /**
     * 查询审批状态；若仍为 PENDING 且已超过超时阈值，则自动拒绝并落库。
     *
     * @param requestId 审批请求 ID
     * @return {@link ApprovalStatus#PENDING} / {@link ApprovalStatus#APPROVED} / {@link ApprovalStatus#REJECTED}
     */
    ApprovalStatus getStatus(String requestId);

    /**
     * 提交审批结果（前端 {@code POST /api/approve} 或引擎侧直接调用）。
     * <p>
     * 已终态且结果一致时幂等成功；结果冲突则抛业务异常。
     *
     * @param requestId 审批请求 ID
     * @param approved  true=批准，false=拒绝
     */
    void submitApproval(String requestId, boolean approved);

    /**
     * 查询审批历史（按 id 倒序）。
     *
     * @param limit 期望条数；≤0 用默认 50，上限 100
     * @return 历史记录列表
     */
    List<ApprovalLog> listHistory(int limit);
}
