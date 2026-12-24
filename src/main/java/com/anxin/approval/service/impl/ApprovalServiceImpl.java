package com.anxin.approval.service.impl;

import com.anxin.approval.domain.ApprovalLog;
import com.anxin.approval.domain.ApprovalStatus;
import com.anxin.approval.mapper.ApprovalLogMapper;
import com.anxin.approval.service.IApprovalService;
import com.anxin.auth.utils.UserUtils;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 审批服务实现：进程内 pending 状态机 + 终态落库。
 * <p>
 * 超时采用惰性判定（在 {@link #getStatus} / {@link #submitApproval} 入口检查），
 * 不启定时任务，避免引入定时调度依赖。
 */
@Service
public class ApprovalServiceImpl implements IApprovalService {

    /** 历史查询默认条数 */
    private static final int HISTORY_DEFAULT = 50;
    /** 历史查询上限，防止一次拉全表 */
    private static final int HISTORY_MAX = 100;
    /** 与表字段 tool_args VARCHAR(1000) 对齐 */
    private static final int TOOL_ARGS_MAX = 1000;

    private final ApprovalLogMapper approvalLogMapper;

    /** requestId → 待审批内存记录（进程内，重启丢失属预期） */
    private final Map<String, PendingApproval> pendingMap = new ConcurrentHashMap<>();

    /**
     * 构造注入 Mapper。
     *
     * @param approvalLogMapper 审批日志 Mapper
     */
    public ApprovalServiceImpl(ApprovalLogMapper approvalLogMapper) {
        this.approvalLogMapper = approvalLogMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void register(String requestId, String toolName, String toolArgs,
                         String ownerUserId, String ownerSessionId) {
        if (requestId == null || requestId.isBlank()) {
            throw new ServiceException(400, "requestId 不能为空");
        }
        if (toolName == null || toolName.isBlank()) {
            throw new ServiceException(400, "toolName 不能为空");
        }
        if (ownerUserId == null || ownerUserId.isBlank()) {
            throw new ServiceException(400, "ownerUserId 不能为空");
        }
        PendingApproval existing = pendingMap.get(requestId);
        if (existing != null) {
            throw new ServiceException(400, "审批请求已存在: " + requestId);
        }
        // 写入内存 PENDING，等待前端提交或超时
        PendingApproval pending = new PendingApproval(
            requestId.trim(),
            toolName.trim(),
            truncateArgs(toolArgs),
            ownerUserId.trim(),
            ownerSessionId != null ? ownerSessionId.trim() : null,
            ApprovalStatus.PENDING,
            System.currentTimeMillis()
        );
        pendingMap.put(pending.requestId, pending);
        LogUtils.info("[审批] 登记待审批 requestId={} tool={} owner={}", pending.requestId, pending.toolName, pending.ownerUserId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApprovalStatus getStatus(String requestId) {
        PendingApproval pending = requirePending(requestId);
        // 惰性超时：查询时若已超时则自动拒绝
        applyTimeoutIfNeeded(pending);
        return pending.status;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void submitApproval(String requestId, boolean approved) {
        PendingApproval pending = requirePending(requestId);
        requireApprovalOwner(pending);
		// 提交前先做超时判定，避免超时后仍被批准
        applyTimeoutIfNeeded(pending);

        // 已终态：同结果幂等返回，异结果报错
        if (pending.status != ApprovalStatus.PENDING) {
            ApprovalStatus expected = approved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
            if (pending.status == expected) {
                LogUtils.info("[审批] 幂等提交 requestId={} status={}", requestId, pending.status);
                return;
            }
            throw new ServiceException(400, "审批已结束: " + pending.status);
        }

        // 首次提交：更新内存态并落库
        finalizeApproval(pending, approved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED, null);
        LogUtils.info("[审批] 提交结果 requestId={} approved={}", requestId, approved);
    }

    /**
     * {@inheritDoc}
     * 超管可见全部历史；普通用户仅见自己的。
     */
    @Override
    public List<ApprovalLog> listHistory(int limit) {
        // 规范化 limit：非法用默认，过大截到上限
        int safeLimit = limit <= 0 ? HISTORY_DEFAULT : Math.min(limit, HISTORY_MAX);
        if (UserUtils.isSuperAdmin()) {
            return approvalLogMapper.selectHistory(safeLimit);
        }
        String userId = UserUtils.getUserId();
        return approvalLogMapper.selectHistoryByUser(userId, safeLimit);
    }

    /**
     * 按 requestId 取内存记录；不存在则抛 400。
     *
     * @param requestId 审批请求 ID
     * @return 非空的待审批记录
     */
    private PendingApproval requirePending(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            throw new ServiceException(400, "requestId 不能为空");
        }
        PendingApproval pending = pendingMap.get(requestId.trim());
        if (pending == null) {
            // 未 register 或进程重启后内存已清空
            throw new ServiceException(400, "未知审批请求: " + requestId);
        }
        return pending;
    }

    /**
     * 仅登记该 requestId 的会话用户可提交审批（防越权代批）。
     */
    private void requireApprovalOwner(PendingApproval pending) {
        String currentUserId = UserUtils.getUserId();
        if (!pending.ownerUserId.equals(currentUserId)) {
            throw new ServiceException(403, "无权审批该请求");
        }
    }

    /**
     * 若仍为 PENDING 且已超过 {@link Config#APPROVAL_TIMEOUT_MS}，则自动拒绝并落库。
     *
     * @param pending 内存中的审批记录
     */
    private void applyTimeoutIfNeeded(PendingApproval pending) {
        // 已终态无需再判超时
        if (pending.status != ApprovalStatus.PENDING) {
            return;
        }
        long elapsed = System.currentTimeMillis() - pending.createdAt;
        if (elapsed <= Config.APPROVAL_TIMEOUT_MS) {
            return;
        }
        // 超时视为拒绝，reason 标明超时以便历史区分
        finalizeApproval(pending, ApprovalStatus.REJECTED, "审批超时未响应，已自动拒绝");
        LogUtils.info("[审批] 超时自动拒绝 requestId={} elapsedMs={}", pending.requestId, elapsed);
    }

    /**
     * 将审批置为终态并写入 {@code ai_approval_log}。
     *
     * @param pending 内存记录
     * @param status  终态（APPROVED / REJECTED）
     * @param reason  原因；批准时可为 null（落库为空串）
     */
    private void finalizeApproval(PendingApproval pending, ApprovalStatus status, String reason) {
        pending.status = status;
        ApprovalLog row = new ApprovalLog();
        row.setRequestId(pending.requestId);
        row.setToolName(pending.toolName);
        row.setToolArgs(pending.toolArgs);
        // DB result 字段用小写字符串，与前端约定一致
        row.setResult(status == ApprovalStatus.APPROVED ? "approved" : "rejected");
        row.setReason(reason == null ? "" : reason);
        row.setUserId(pending.ownerUserId);
        approvalLogMapper.insert(row);
    }

    /**
     * 截断工具参数，避免超出表字段长度。
     *
     * @param toolArgs 原始参数
     * @return 截断后的字符串；null 转为空串
     */
    private static String truncateArgs(String toolArgs) {
        if (toolArgs == null) {
            return "";
        }
        if (toolArgs.length() <= TOOL_ARGS_MAX) {
            return toolArgs;
        }
        return toolArgs.substring(0, TOOL_ARGS_MAX);
    }

    /**
     * 单条待审批内存记录（不落库，仅进程内有效）。
     */
    private static final class PendingApproval {
        /** 审批请求 ID */
        private final String requestId;
        /** 工具名 */
        private final String toolName;
        /** 已截断的工具参数 */
        private final String toolArgs;
        /** 登记用户 ID */
        private final String ownerUserId;
        /** 登记会话 ID（可选） */
        private final String ownerSessionId;
        /** 登记时间戳（毫秒），用于超时计算 */
        private final long createdAt;
        /** 当前状态；volatile 保证跨线程可见 */
        private volatile ApprovalStatus status;

        /**
         * @param requestId 请求 ID
         * @param toolName  工具名
         * @param toolArgs  参数快照
         * @param status    初始状态（一般为 PENDING）
         * @param createdAt 登记时间
         */
        private PendingApproval(String requestId, String toolName, String toolArgs,
                                String ownerUserId, String ownerSessionId,
                                ApprovalStatus status, long createdAt) {
            this.requestId = requestId;
            this.toolName = toolName;
            this.toolArgs = toolArgs;
            this.ownerUserId = ownerUserId;
            this.ownerSessionId = ownerSessionId;
            this.status = status;
            this.createdAt = createdAt;
        }
    }
}
