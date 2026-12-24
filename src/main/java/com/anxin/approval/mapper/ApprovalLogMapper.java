package com.anxin.approval.mapper;

import com.anxin.approval.domain.ApprovalLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 审批日志 Mapper，操作表 {@code ai_approval_log}。
 */
@Mapper
public interface ApprovalLogMapper {

    /**
     * 插入一条审批终态日志（批准 / 拒绝 / 超时拒绝）。
     *
     * @param row 待插入记录（id 由库自增回填）
     * @return 影响行数
     */
    int insert(ApprovalLog row);

    /**
     * 超管：按 id 倒序查询最近审批历史（全用户）。
     */
    List<ApprovalLog> selectHistory(@Param("limit") int limit);

    /**
     * 普通用户：仅查询自己的审批历史。
     */
    List<ApprovalLog> selectHistoryByUser(@Param("userId") String userId, @Param("limit") int limit);
}
