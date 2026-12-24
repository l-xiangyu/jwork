package com.anxin.project.support;

import com.anxin.auth.utils.UserUtils;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.project.domain.AiChatProject;
import com.anxin.project.mapper.AiChatProjectMapper;
import com.anxin.workspace.WorkspaceConstants;

/**
 * 项目数据范围：owner 隔离 + 超管全局旁路。
 */
public final class ProjectAccess {

    private ProjectAccess() {
    }

    /**
     * 当前用户是否可访问指定 owner 的数据（超管可全局）。
     */
    public static boolean canAccessOwner(String ownerId) {
        if (UserUtils.isSuperAdmin()) {
            return true;
        }
        String userId = UserUtils.getUserId();
        return userId.equals(ownerId);
    }

    /**
     * 校验 owner 归属；超管跳过。
     */
    public static void requireOwnedOrSuperAdmin(String ownerId) {
        if (!canAccessOwner(ownerId)) {
            throw new ServiceException(403, "无权操作该项目");
        }
    }

    /**
     * 校验未删项目存在且当前用户可访问。
     */
    public static AiChatProject requireAccessibleProject(AiChatProjectMapper mapper, String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "projectId 不能为空");
        }
        AiChatProject row = mapper.selectByProjectId(projectId.trim());
        if (row == null) {
            throw new ServiceException(404, "项目不存在");
        }
        requireOwnedOrSuperAdmin(row.getCreateBy());
        return row;
    }

    /**
     * 校验回收站项目存在且当前用户可访问。
     */
    public static AiChatProject requireAccessibleDeletedProject(AiChatProjectMapper mapper, String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "id 不能为空");
        }
        AiChatProject row = mapper.selectByProjectIdIncludeDeleted(projectId.trim());
        if (row == null) {
            throw new ServiceException(404, "项目不存在");
        }
        if (!WorkspaceConstants.DEL_FLAG_DELETED.equals(row.getDelFlag())) {
            throw new ServiceException(400, "该项目不在回收站");
        }
        requireOwnedOrSuperAdmin(row.getCreateBy());
        return row;
    }
}
