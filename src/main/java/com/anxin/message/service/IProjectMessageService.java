package com.anxin.message.service;

import com.anxin.message.domain.vo.ProjectMessageVO;

import java.util.List;
import java.util.Map;

/**
 * 项目消息服务：历史查询、撤回、供聊天流式落库。
 */
public interface IProjectMessageService {

    /**
     * 有则按 id 更新，无则插入（分配 seq）。供聊天流式落库。
     *
     * @param projectId 业务项目 ID
     * @param message   消息字段（id 可选，缺省则生成；role 必填）
     * @return 落库后的消息 VO
     */
    ProjectMessageVO upsertMessage(String projectId, Map<String, Object> message);

    /**
     * 追加新消息；若 id 已存在则跳过并返回已有记录。
     *
     * @param projectId 业务项目 ID
     * @param message   消息字段
     * @return 消息 VO
     */
    ProjectMessageVO appendMessage(String projectId, Map<String, Object> message);

    /**
     * 分页查询项目消息。
     *
     * @param projectId 业务项目 ID
     * @param pageToken seq 游标，空为首页
     * @param limit     条数，默认 100，最大 200
     * @param order     asc / desc，默认 desc
     * @return {@code messages} + {@code page_token}
     */
    Map<String, Object> queryMessages(String projectId, String pageToken, int limit, String order);

    /**
     * 项目全部未删除消息（seq 升序）。供引擎/聊天读上下文。
     */
    List<ProjectMessageVO> loadMessages(String projectId);

    /**
     * 软删项目下全部消息。供项目删除衔接。
     */
    void purgeProjectMessages(String projectId);

    /**
     * 恢复项目下已软删消息。供回收站恢复项目。
     */
    void restoreProjectMessages(String projectId);

    /**
     * 硬删项目下全部消息。供回收站永久删除/清空。
     */
    void destroyProjectMessages(String projectId);

    /**
     * 检查是否可撤回。
     *
     * @param projectId       业务项目 ID
     * @param targetMessageId 目标消息主键 id
     * @return {@code can_rollback}
     */
    Map<String, Object> checkRollback(String projectId, String targetMessageId);

    /**
     * 执行撤回：从目标消息起后续消息 status 置为 revoked，并保存 undo 快照。
     */
    Map<String, Object> startRollback(String projectId, String targetMessageId);

    /**
     * 取消最近一次撤回，恢复 status。
     */
    Map<String, Object> undoRollback(String projectId);
}
