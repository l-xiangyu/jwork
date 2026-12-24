package com.anxin.agent.engine;

import com.anxin.agent.engine.domain.AiAuditLog;
import com.anxin.agent.engine.mapper.AiAuditLogMapper;
import com.anxin.auth.utils.UserUtils;
import com.anxin.common.utils.LogUtils;
import org.springframework.stereotype.Component;

/**
 * 极简审计写入：失败仅打日志，不打断主流程。
 */
@Component
public class AuditWriter {

    private static final int DETAIL_MAX = 1800;

    private final AiAuditLogMapper auditLogMapper;

    /**
     * @param auditLogMapper 审计表 Mapper
     */
    public AuditWriter(AiAuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    /**
     * 写入一条审计记录；失败仅打日志，不中断主流程。
     *
     * @param action     动作类型，如 llm_call / tool_execute
     * @param targetType 目标类型
     * @param targetId   目标标识
     * @param detail     详情文本（超长截断）
     * @param status     success / error
     */
    public void log(String action, String targetType, String targetId, String detail, String status) {
        try {
            AiAuditLog row = new AiAuditLog();
            row.setAction(action != null ? action : "unknown");
            try {
                row.setOperator(UserUtils.getUserId());
            } catch (Exception ignored) {
                row.setOperator("system");
            }
            row.setTargetType(targetType);
            row.setTargetId(truncate(targetId, 100));
            row.setDetail(truncate(detail, DETAIL_MAX));
            row.setStatus(status != null ? status : "success");
            auditLogMapper.insert(row);
        } catch (Exception e) {
            LogUtils.warn("[audit] 写入失败: {}", e.getMessage());
        }
    }

    /** 截断详情字段，满足库表长度限制 */
    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
