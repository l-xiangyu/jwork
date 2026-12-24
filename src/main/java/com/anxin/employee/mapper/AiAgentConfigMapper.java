package com.anxin.employee.mapper;

import com.anxin.employee.domain.AiAgentConfig;
import com.anxin.employee.domain.dto.EmployeeMarketRow;
import com.anxin.employee.domain.vo.AgentAdminItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 员工 Agent 配置 Mapper。
 */
public interface AiAgentConfigMapper {

    /**
     * 按 code 查询活跃配置（status=active 且未删除）。
     */
    AiAgentConfig selectActiveByCode(@Param("code") String code);

    /**
     * 按 code 查询配置（不限 status，未删除）。
     */
    AiAgentConfig selectByCode(@Param("code") String code);

    /**
     * 查询所有活跃 Agent 的 code 列表。
     */
    List<String> selectActiveCodes();

    /**
     * 查询所有启用员工的简要信息（供路由选择）。
     *
     * @return 启用中的员工列表（含 code/name/role 等）
     */
    List<AiAgentConfig> selectActiveAgents();

    /**
     * 统计活跃 Agent 数量。
     */
    int countActive();

    /**
     * 按 code 查询 tools JSON 字段。
     */
    String selectToolsByCode(@Param("code") String code);

    /**
     * 插入新配置记录。
     */
    int insert(AiAgentConfig config);

    /**
     * 按 code 更新配置（不含 code 本身）。
     */
    int updateByCode(AiAgentConfig config);

    /**
     * 按 code 仅更新 status。
     */
    int updateStatusByCode(@Param("code") String code, @Param("status") String status);

    /**
     * 按 code 逻辑删除。
     */
    int logicalDeleteByCode(@Param("code") String code);

    /**
     * 查询系统 Agent 管理列表，支持 publisher/status 过滤。
     */
    List<AgentAdminItemVO> selectSystemAgents(@Param("publisher") String publisher,
                                              @Param("status") String status);

    /**
     * 查询指定用户创建的自定义员工（含草稿/已发布）。
     *
     * @param createBy 创建人用户 ID
     */
    List<EmployeeMarketRow> selectCustomEmployees(@Param("createBy") String createBy);

    /**
     * 查询员工市场列表（仅内置且已发布）。
     */
    List<EmployeeMarketRow> selectMarketplaceItems();

    /**
     * 查询指定用户已发布的自定义员工（我雇佣的-自定义部分）。
     *
     * @param createBy 创建人用户 ID
     */
    List<EmployeeMarketRow> selectPublishedCustomByCreator(@Param("createBy") String createBy);
}
