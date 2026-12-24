package com.anxin.employee.mapper;

import com.anxin.employee.domain.AiAgentPublish;
import org.apache.ibatis.annotations.Param;

/**
 * 员工发布 Mapper。
 */
public interface AiAgentPublishMapper {

    /**
     * 按 agentCode 查询发布记录。
     */
    AiAgentPublish selectByAgentCode(@Param("agentCode") String agentCode);

    /**
     * 按主键查询发布记录。
     */
    AiAgentPublish selectById(@Param("id") String id);

    /**
     * 按 agentCode 查询发布状态。
     */
    String selectStatusByAgentCode(@Param("agentCode") String agentCode);

    /**
     * 插入发布记录。
     */
    int insert(AiAgentPublish publish);

    /**
     * 按 agentCode 更新发布信息。
     */
    int updateByAgentCode(AiAgentPublish publish);

    /**
     * 按 agentCode 仅更新 status。
     */
    int updateStatusByAgentCode(@Param("agentCode") String agentCode,
                                @Param("status") String status);

    /**
     * 按 agentCode 逻辑删除。
     */
    int logicalDeleteByAgentCode(@Param("agentCode") String agentCode);

    /**
     * 按主键逻辑删除。
     */
    int logicalDeleteById(@Param("id") String id);
}
