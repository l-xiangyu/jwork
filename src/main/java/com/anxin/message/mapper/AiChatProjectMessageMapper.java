package com.anxin.message.mapper;

import com.anxin.message.domain.AiChatProjectMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 项目消息 Mapper。
 */
@Mapper
public interface AiChatProjectMessageMapper {

    /**
     * 按主键查询未删除消息。
     */
    AiChatProjectMessage selectById(@Param("id") String id);

    /**
     * 按项目 + 主键查询未删除消息。
     */
    AiChatProjectMessage selectByProjectAndId(@Param("projectId") String projectId,
                                             @Param("id") String id);

    /**
     * 项目内最大 seq（无消息返回 null）。
     */
    Long selectMaxSeq(@Param("projectId") String projectId);

    /**
     * 按 seq 游标分页查询。
     *
     * @param projectId 项目 ID
     * @param orderAsc  true=升序，false=降序
     * @param cursorSeq 游标：升序时取 seq &gt; cursor；降序时取 seq &lt; cursor；null 表示首页
     * @param limit     条数
     */
    List<AiChatProjectMessage> selectPageByProject(@Param("projectId") String projectId,
                                                   @Param("orderAsc") boolean orderAsc,
                                                   @Param("cursorSeq") Long cursorSeq,
                                                   @Param("limit") int limit);

    /**
     * 项目内全部未删除消息（按 seq 升序）。
     */
    List<AiChatProjectMessage> selectAllByProject(@Param("projectId") String projectId);

    /**
     * 从指定 seq 起（含）的未删除消息，按 seq 升序。
     */
    List<AiChatProjectMessage> selectFromSeq(@Param("projectId") String projectId,
                                             @Param("fromSeq") long fromSeq);

    /**
     * 插入。
     */
    int insert(AiChatProjectMessage row);

    /**
     * 按主键更新可变字段。
     */
    int updateById(AiChatProjectMessage row);

    /**
     * 更新单条 status。
     */
    int updateStatusById(@Param("id") String id,
                         @Param("status") String status,
                         @Param("updateBy") String updateBy);

    /**
     * 项目消息软删。
     */
    int softDeleteByProjectId(@Param("projectId") String projectId,
                              @Param("updateBy") String updateBy);

    /**
     * 恢复项目下已软删消息。
     */
    int restoreByProjectId(@Param("projectId") String projectId,
                           @Param("updateBy") String updateBy);

    /**
     * 硬删项目下全部消息。
     */
    int hardDeleteByProjectId(@Param("projectId") String projectId);
}
