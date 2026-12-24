package com.anxin.project.mapper;

import com.anxin.project.domain.AiChatProject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 聊天项目 Mapper，操作表 {@code ai_chat_project}。
 */
@Mapper
public interface AiChatProjectMapper {

    /**
     * 按业务 project_id 查询未删除项目。
     *
     * @param projectId 业务项目 ID
     * @return 项目，不存在则 null
     */
    AiChatProject selectByProjectId(@Param("projectId") String projectId);

    /**
     * 当前用户未删除项目列表（按 update_time 降序）。
     * <p>
     * {@code name} 非空时对 {@code name} 列做模糊匹配；分页由调用方 PageHelper 拦截，本方法不写 LIMIT。
     *
     * @param createBy 创建人（当前用户）
     * @param name     标题模糊匹配，空则不过滤
     * @return 项目列表（PageHelper 开启时为 Page 子类）
     */
    List<AiChatProject> selectByOwner(@Param("createBy") String createBy, @Param("name") String name);

    /**
     * 超管：全部未删项目列表（按 update_time 降序）。
     */
    List<AiChatProject> selectAllActive(@Param("name") String name);

    /**
     * 插入项目。
     *
     * @param row 实体
     * @return 影响行数
     */
    int insert(AiChatProject row);

    /**
     * 按业务 project_id 更新名称。
     *
     * @param row 须含 projectId、name、updateBy、updateTime
     * @return 影响行数
     */
    int updateNameByProjectId(AiChatProject row);

    /**
     * 按业务 project_id 软删除。
     *
     * @param projectId 业务项目 ID
     * @param updateBy  操作人
     * @return 影响行数
     */
    int softDeleteByProjectId(@Param("projectId") String projectId, @Param("updateBy") String updateBy);

    /**
     * 按业务 project_id 查询（含已软删）。
     *
     * @param projectId 业务项目 ID
     * @return 项目，不存在则 null
     */
    AiChatProject selectByProjectIdIncludeDeleted(@Param("projectId") String projectId);

    /**
     * 当前用户已软删项目列表（回收站）。
     *
     * @param createBy 创建人
     * @return 已删项目
     */
    List<AiChatProject> selectDeletedByOwner(@Param("createBy") String createBy);

    /**
     * 超管：全部已软删项目。
     */
    List<AiChatProject> selectAllDeleted();

    /**
     * 恢复软删项目。
     *
     * @param projectId 业务项目 ID
     * @param updateBy  操作人
     * @return 影响行数
     */
    int restoreByProjectId(@Param("projectId") String projectId, @Param("updateBy") String updateBy);

    /**
     * 硬删除项目行。
     *
     * @param projectId 业务项目 ID
     * @return 影响行数
     */
    int hardDeleteByProjectId(@Param("projectId") String projectId);
}
