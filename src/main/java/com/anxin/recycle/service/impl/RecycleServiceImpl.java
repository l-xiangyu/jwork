package com.anxin.recycle.service.impl;

import com.anxin.auth.utils.UserUtils;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.message.service.IProjectMessageService;
import com.anxin.project.domain.AiChatProject;
import com.anxin.project.mapper.AiChatProjectMapper;
import com.anxin.recycle.domain.vo.RecycleItemVO;
import com.anxin.recycle.service.IRecycleService;
import com.anxin.project.support.ProjectAccess;
import com.anxin.workspace.domain.AiWorkspaceFile;
import com.anxin.workspace.service.IWorkspaceFileService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 回收站实现：查原表 del_flag=1；恢复改回 0；永久删/清空才删盘+硬删行。
 */
@Service
public class RecycleServiceImpl implements IRecycleService {

    public static final String TYPE_PROJECT = "project";
    public static final String TYPE_FILE = "file";

    private final AiChatProjectMapper projectMapper;
    private final IWorkspaceFileService workspaceFileService;
    private final IProjectMessageService projectMessageService;

    public RecycleServiceImpl(AiChatProjectMapper projectMapper,
                              IWorkspaceFileService workspaceFileService,
                              IProjectMessageService projectMessageService) {
        this.projectMapper = projectMapper;
        this.workspaceFileService = workspaceFileService;
        this.projectMessageService = projectMessageService;
    }

    @Override
    public List<RecycleItemVO> list() {
        String userId = UserUtils.getUserId();
        List<RecycleItemVO> items = new ArrayList<>();

        List<AiChatProject> deletedProjects = UserUtils.isSuperAdmin()
                ? projectMapper.selectAllDeleted()
                : projectMapper.selectDeletedByOwner(userId);
        for (AiChatProject row : deletedProjects) {
            items.add(toProjectItem(row));
        }
        // dataId → 项目名缓存；查不到则不写 projectName
        Map<String, String> projectNameCache = new HashMap<>();
        List<AiWorkspaceFile> deletedFiles = UserUtils.isSuperAdmin()
                ? workspaceFileService.listAllDeletedRootsForRecycle()
                : workspaceFileService.listDeletedRootsForRecycle(userId);
        for (AiWorkspaceFile row : deletedFiles) {
            items.add(toFileItem(row, resolveProjectName(row.getDataId(), projectNameCache)));
        }

        items.sort(Comparator.comparing(RecycleItemVO::getDeletedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restore(String id, String type, String name) {
        ResolvedTarget target = resolveTarget(id, type, name);
        if (TYPE_PROJECT.equals(target.type)) {
            restoreProject(target.id);
        } else {
            workspaceFileService.restoreDeletedNode(target.id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePermanent(String id, String type, String name) {
        ResolvedTarget target = resolveTarget(id, type, name);
        if (TYPE_PROJECT.equals(target.type)) {
            destroyProject(target.id);
        } else {
            workspaceFileService.destroyDeletedNode(target.id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void empty() {
        String userId = UserUtils.getUserId();
		// 先清文件根（所属项目仍存活的独立删除项）
        List<AiWorkspaceFile> files = new ArrayList<>(UserUtils.isSuperAdmin()
                ? workspaceFileService.listAllDeletedRootsForRecycle()
                : workspaceFileService.listDeletedRootsForRecycle(userId));
        for (AiWorkspaceFile file : files) {
            workspaceFileService.destroyDeletedNode(file.getId());
        }
		// 再清已删项目（连带文件/消息/磁盘）
        List<AiChatProject> projects = new ArrayList<>(UserUtils.isSuperAdmin()
                ? projectMapper.selectAllDeleted()
                : projectMapper.selectDeletedByOwner(userId));
        for (AiChatProject project : projects) {
            destroyProject(project.getProjectId());
        }
    }

    private void restoreProject(String projectId) {
        AiChatProject row = requireDeletedOwnedProject(projectId);
        String userId = UserUtils.getUserId();
        workspaceFileService.restoreProjectFiles(row.getProjectId());
        projectMessageService.restoreProjectMessages(row.getProjectId());
        int n = projectMapper.restoreByProjectId(row.getProjectId(), userId);
        if (n <= 0) {
            throw new ServiceException(404, "项目不在回收站");
        }
    }

    private void destroyProject(String projectId) {
        AiChatProject row = requireDeletedOwnedProject(projectId);
        workspaceFileService.destroyProjectFiles(row.getProjectId());
        projectMessageService.destroyProjectMessages(row.getProjectId());
        projectMapper.hardDeleteByProjectId(row.getProjectId());
    }

    private AiChatProject requireDeletedOwnedProject(String projectId) {
        return ProjectAccess.requireAccessibleDeletedProject(projectMapper, projectId);
    }

    /**
     * 解析操作目标：优先 id+type；否则在回收站列表中按 id/name 唯一匹配。
     */
    private ResolvedTarget resolveTarget(String id, String type, String name) {
        String normalizedType = normalizeType(type);
        String key = firstNonBlank(id, name);
        if (key == null) {
            throw new ServiceException(400, "缺少 id 或 name");
        }

        if (normalizedType != null) {
            return new ResolvedTarget(key.trim(), normalizedType);
        }

        // 无 type：在当前回收站中唯一匹配
        List<RecycleItemVO> items = list();
        List<RecycleItemVO> matched = new ArrayList<>();
        for (RecycleItemVO item : items) {
            if (key.equals(item.getId()) || key.equals(item.getName())) {
                matched.add(item);
            }
        }
        if (matched.isEmpty()) {
            throw new ServiceException(404, "回收站中未找到该项");
        }
        if (matched.size() > 1) {
            throw new ServiceException(400, "匹配到多项，请传 id 与 type");
        }
        return new ResolvedTarget(matched.get(0).getId(), matched.get(0).getType());
    }

    private static String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        String t = type.trim().toLowerCase();
        if (TYPE_PROJECT.equals(t) || TYPE_FILE.equals(t)) {
            return t;
        }
        throw new ServiceException(400, "type 仅支持 project 或 file");
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        if (b != null && !b.isBlank()) {
            return b;
        }
        return null;
    }

    private static RecycleItemVO toProjectItem(AiChatProject row) {
        RecycleItemVO vo = new RecycleItemVO();
        vo.setId(row.getProjectId());
        vo.setName(row.getName());
        vo.setType(TYPE_PROJECT);
        vo.setDeletedAt(formatTime(row.getUpdateTime()));
        return vo;
    }

    private static RecycleItemVO toFileItem(AiWorkspaceFile row, String projectName) {
        RecycleItemVO vo = new RecycleItemVO();
        vo.setId(row.getId());
        vo.setName(row.getName());
        vo.setType(TYPE_FILE);
        vo.setDeletedAt(formatTime(row.getUpdateTime()));
        if (projectName != null && !projectName.isBlank()) {
            vo.setProjectName(projectName.trim());
        }
        return vo;
    }

    /**
     * 解析文件所属项目展示名；查不到返回 null（不展示兜底文案）。
     */
    private String resolveProjectName(String dataId, Map<String, String> cache) {
        if (dataId == null || dataId.isBlank()) {
            return null;
        }
        String key = dataId.trim();
        if (cache.containsKey(key)) {
            return cache.get(key);
        }
        AiChatProject project = projectMapper.selectByProjectId(key);
        String name = null;
        if (project != null && project.getName() != null && !project.getName().isBlank()) {
            name = project.getName().trim();
        }
        cache.put(key, name);
        return name;
    }

    private static String formatTime(Date time) {
        if (time == null) {
            return null;
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(time);
    }

    private static final class ResolvedTarget {
        private final String id;
        private final String type;

        private ResolvedTarget(String id, String type) {
            this.id = id;
            this.type = type;
        }
    }
}
