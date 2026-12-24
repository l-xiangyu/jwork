package com.anxin.message.service.impl;

import com.anxin.auth.utils.UserUtils;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.message.domain.AiChatProjectMessage;
import com.anxin.message.domain.vo.ProjectMessageVO;
import com.anxin.message.mapper.AiChatProjectMessageMapper;
import com.anxin.message.service.IProjectMessageService;
import com.anxin.message.support.MessageRollbackStore;
import com.anxin.message.support.MessageRollbackStore.StatusSnapshot;
import com.anxin.project.domain.AiChatProject;
import com.anxin.project.support.ProjectAccess;
import com.anxin.project.mapper.AiChatProjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 项目消息服务实现。
 */
@Service
public class ProjectMessageServiceImpl implements IProjectMessageService {

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String STATUS_REVOKED = "revoked";
    private static final String ROLE_USER = "user";
    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 200;
    /** 可撤回的最近用户消息轮数上限 */
    private static final int ROLLBACK_USER_TURN_LIMIT = 10;

    private final AiChatProjectMessageMapper messageMapper;
    private final AiChatProjectMapper projectMapper;
    private final ObjectMapper objectMapper;

    public ProjectMessageServiceImpl(AiChatProjectMessageMapper messageMapper,
                                     AiChatProjectMapper projectMapper,
                                     ObjectMapper objectMapper) {
        this.messageMapper = messageMapper;
        this.projectMapper = projectMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProjectMessageVO upsertMessage(String projectId, Map<String, Object> message) {
        requireOwnedProject(projectId);
        if (message == null || message.isEmpty()) {
            throw new ServiceException(400, "message 不能为空");
        }
        String id = firstNonBlank(asString(message.get("id")));
        Date now = new Date();
        String userId = UserUtils.getUserId();

        if (id != null) {
            AiChatProjectMessage existing = messageMapper.selectByProjectAndId(projectId, id);
            if (existing != null) {
                mergeInto(existing, message);
                existing.setUpdateBy(userId);
                existing.setUpdateTime(now);
                messageMapper.updateById(existing);
                return toVo(existing);
            }
        } else {
            id = UUID.randomUUID().toString();
        }

        AiChatProjectMessage row = buildNewRow(projectId, id, message, userId, now);
        messageMapper.insert(row);
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProjectMessageVO appendMessage(String projectId, Map<String, Object> message) {
        requireOwnedProject(projectId);
        if (message == null || message.isEmpty()) {
            throw new ServiceException(400, "message 不能为空");
        }
        String id = firstNonBlank(asString(message.get("id")));
        if (id != null) {
            AiChatProjectMessage existing = messageMapper.selectByProjectAndId(projectId, id);
            if (existing != null) {
                return toVo(existing);
            }
        } else {
            id = UUID.randomUUID().toString();
        }
        Date now = new Date();
        String userId = UserUtils.getUserId();
        AiChatProjectMessage row = buildNewRow(projectId, id, message, userId, now);
        messageMapper.insert(row);
        return toVo(row);
    }

    @Override
    public Map<String, Object> queryMessages(String projectId, String pageToken, int limit, String order) {
        requireOwnedProject(projectId);
        boolean orderAsc = order != null && "asc".equalsIgnoreCase(order.trim());
        int safeLimit = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        Long cursorSeq = parseCursor(pageToken);

        // 多取 1 条判断是否还有下一页
        List<AiChatProjectMessage> rows = messageMapper.selectPageByProject(
            projectId, orderAsc, cursorSeq, safeLimit + 1);

        boolean hasMore = rows.size() > safeLimit;
        if (hasMore) {
            rows = new ArrayList<>(rows.subList(0, safeLimit));
        }

        List<ProjectMessageVO> messages = new ArrayList<>(rows.size());
        for (AiChatProjectMessage row : rows) {
            messages.add(toVo(row));
        }

        String nextToken = "";
        if (hasMore && !rows.isEmpty()) {
            Long lastSeq = rows.get(rows.size() - 1).getSeq();
            nextToken = lastSeq == null ? "" : String.valueOf(lastSeq);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("messages", messages);
        result.put("page_token", nextToken);
        return result;
    }

    @Override
    public List<ProjectMessageVO> loadMessages(String projectId) {
        requireOwnedProject(projectId);
        List<AiChatProjectMessage> rows = messageMapper.selectAllByProject(projectId);
        List<ProjectMessageVO> list = new ArrayList<>(rows.size());
        for (AiChatProjectMessage row : rows) {
            list.add(toVo(row));
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void purgeProjectMessages(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        messageMapper.softDeleteByProjectId(projectId.trim(), UserUtils.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreProjectMessages(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        messageMapper.restoreByProjectId(projectId.trim(), UserUtils.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void destroyProjectMessages(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        messageMapper.hardDeleteByProjectId(projectId.trim());
    }

    @Override
    public Map<String, Object> checkRollback(String projectId, String targetMessageId) {
        requireOwnedProject(projectId);
        boolean can = canRollback(projectId, targetMessageId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("can_rollback", can);
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> startRollback(String projectId, String targetMessageId) {
        requireOwnedProject(projectId);
        if (!canRollback(projectId, targetMessageId)) {
            throw new ServiceException(400, "不可撤回");
        }
        AiChatProjectMessage target = messageMapper.selectByProjectAndId(projectId, targetMessageId.trim());
        List<AiChatProjectMessage> fromTarget = messageMapper.selectFromSeq(projectId, target.getSeq());
        if (fromTarget.isEmpty()) {
            throw new ServiceException(400, "无可撤回消息");
        }

        String userId = UserUtils.getUserId();
        List<StatusSnapshot> snapshots = new ArrayList<>(fromTarget.size());
        for (AiChatProjectMessage row : fromTarget) {
            snapshots.add(new StatusSnapshot(row.getId(), row.getStatus()));
            messageMapper.updateStatusById(row.getId(), STATUS_REVOKED, userId);
        }
        MessageRollbackStore.put(projectId, snapshots);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "success");
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> undoRollback(String projectId) {
        requireOwnedProject(projectId);
        List<StatusSnapshot> snapshots = MessageRollbackStore.take(projectId);
        if (snapshots == null || snapshots.isEmpty()) {
            throw new ServiceException(400, "没有可取消的撤回");
        }
        String userId = UserUtils.getUserId();
        for (StatusSnapshot snap : snapshots) {
            messageMapper.updateStatusById(snap.getId(), snap.getStatus(), userId);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "success");
        return data;
    }

    /**
     * 撤回判定：目标存在、属本项目、role=user、未删、且在最近 N 条用户消息内；
     * 目标及之后至少有一条尚未全部为 revoked（允许再次撤回同一段）。
     */
    private boolean canRollback(String projectId, String targetMessageId) {
        if (targetMessageId == null || targetMessageId.isBlank()) {
            return false;
        }
        AiChatProjectMessage target = messageMapper.selectByProjectAndId(projectId, targetMessageId.trim());
        if (target == null) {
            return false;
        }
        if (!ROLE_USER.equalsIgnoreCase(target.getRole())) {
            return false;
        }
        List<AiChatProjectMessage> all = messageMapper.selectAllByProject(projectId);
        List<AiChatProjectMessage> userMsgs = new ArrayList<>();
        for (AiChatProjectMessage row : all) {
            if (ROLE_USER.equalsIgnoreCase(row.getRole())) {
                userMsgs.add(row);
            }
        }
        int idx = -1;
        for (int i = 0; i < userMsgs.size(); i++) {
            if (target.getId().equals(userMsgs.get(i).getId())) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return false;
        }
        // 目标必须在最近 ROLLBACK_USER_TURN_LIMIT 条用户消息内
        if (userMsgs.size() - idx > ROLLBACK_USER_TURN_LIMIT) {
            return false;
        }
        return true;
    }

    private AiChatProjectMessage buildNewRow(String projectId, String id, Map<String, Object> message,
                                             String userId, Date now) {
        String role = firstNonBlank(asString(message.get("role")));
        if (role == null) {
            throw new ServiceException(400, "role 不能为空");
        }
        Long maxSeq = messageMapper.selectMaxSeq(projectId);
        long nextSeq = (maxSeq == null ? 0L : maxSeq) + 1L;

        AiChatProjectMessage row = new AiChatProjectMessage();
        row.setId(id);
        row.setProjectId(projectId);
        row.setSeq(nextSeq);
        row.setRole(role.trim());
        row.setContent(asString(message.get("content")));
        row.setReasoningContent(asString(message.get("reasoningContent")));
        if (row.getReasoningContent() == null) {
            row.setReasoningContent(asString(message.get("reasoning_content")));
        }
        row.setStatus(firstNonBlank(asString(message.get("status")), "finished"));
        String turnId = firstNonBlank(asString(message.get("turnId")), asString(message.get("turn_id")));
        row.setTurnId(turnId);
        row.setPayload(toPayloadText(message.get("payload")));
        row.setCreateBy(userId);
        row.setCreateTime(now);
        row.setUpdateBy(userId);
        row.setUpdateTime(now);
        row.setDelFlag(DEL_FLAG_NORMAL);
        return row;
    }

    private void mergeInto(AiChatProjectMessage existing, Map<String, Object> message) {
        String role = firstNonBlank(asString(message.get("role")));
        if (role != null) {
            existing.setRole(role.trim());
        }
        if (message.containsKey("content")) {
            existing.setContent(asString(message.get("content")));
        }
        if (message.containsKey("reasoningContent") || message.containsKey("reasoning_content")) {
            String reasoning = asString(message.get("reasoningContent"));
            if (reasoning == null) {
                reasoning = asString(message.get("reasoning_content"));
            }
            existing.setReasoningContent(reasoning);
        }
        if (message.containsKey("status")) {
            existing.setStatus(asString(message.get("status")));
        }
        if (message.containsKey("turnId") || message.containsKey("turn_id")) {
            String turnId = firstNonBlank(asString(message.get("turnId")), asString(message.get("turn_id")));
            existing.setTurnId(turnId);
        }
        if (message.containsKey("payload")) {
            existing.setPayload(toPayloadText(message.get("payload")));
        }
    }

    private AiChatProject requireOwnedProject(String projectId) {
        return ProjectAccess.requireAccessibleProject(projectMapper, projectId);
    }

    private ProjectMessageVO toVo(AiChatProjectMessage row) {
        ProjectMessageVO vo = new ProjectMessageVO();
        vo.setId(row.getId());
        vo.setProjectId(row.getProjectId());
        vo.setSeq(row.getSeq());
        vo.setRole(row.getRole());
        vo.setContent(row.getContent());
        vo.setReasoningContent(row.getReasoningContent());
        vo.setStatus(row.getStatus());
        vo.setTurnId(row.getTurnId());
        vo.setPayload(parsePayload(row.getPayload()));
        vo.setCreateTime(row.getCreateTime());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    private String toPayloadText(Object payload) {
        if (payload == null) {
            return null;
        }
        if (payload instanceof String s) {
            String trimmed = s.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JacksonException e) {
            throw new ServiceException(400, "payload 无法序列化");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, new TypeReference<Map<String, Object>>() {
            });
        } catch (JacksonException e) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("raw", payload);
            return raw;
        }
    }

    private static Long parseCursor(String pageToken) {
        if (pageToken == null || pageToken.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(pageToken.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(400, "page_token 无效");
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }
}
