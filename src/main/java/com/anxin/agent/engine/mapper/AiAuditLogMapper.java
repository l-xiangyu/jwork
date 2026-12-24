package com.anxin.agent.engine.mapper;

import com.anxin.agent.engine.domain.AiAuditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 审计日志 Mapper（引擎写入；管理端分页查询）。
 */
@Mapper
public interface AiAuditLogMapper {

    /**
     * 插入一条审计日志。
     *
     * @param row 审计实体
     * @return 影响行数
     */
    int insert(AiAuditLog row);

    /**
     * 条件查询（配合 PageHelper）；参数均可空。
     */
    List<AiAuditLog> selectPage(@Param("action") String action,
                                @Param("targetType") String targetType,
                                @Param("status") String status);
}
