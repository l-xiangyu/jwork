package com.anxin.project.service.impl;

import com.anxin.auth.utils.UserUtils;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.message.service.IProjectMessageService;
import com.anxin.project.domain.AiChatProject;
import com.anxin.project.domain.vo.ChatProjectVO;
import com.anxin.project.mapper.AiChatProjectMapper;
import com.anxin.project.service.IChatProjectService;
import com.anxin.project.support.ProjectAccess;
import com.anxin.project.support.ProjectAutoRenameHelper;
import com.anxin.workspace.service.IWorkspaceFileService;
import com.github.pagehelper.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 聊天项目服务实现。
 */
@Service
public class ChatProjectServiceImpl implements IChatProjectService {

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEFAULT_NAME = "未命名项目";

    private final AiChatProjectMapper projectMapper;
    private final IWorkspaceFileService workspaceFileService;
    private final IProjectMessageService projectMessageService;

    public ChatProjectServiceImpl(AiChatProjectMapper projectMapper,
                                  IWorkspaceFileService workspaceFileService,
                                  IProjectMessageService projectMessageService) {
        this.projectMapper = projectMapper;
        this.workspaceFileService = workspaceFileService;
        this.projectMessageService = projectMessageService;
    }

    /**
     * 当前用户项目列表（按更新时间降序）。
     * <p>
     * {@code name} 非空时按标题 LIKE；在 PageHelper 已 {@code startPage} 时，返回值需保留 {@link Page}
     * 包装，否则 Controller {@code getDataTable} 会拿不到正确 total。
     *
     * @param name 标题模糊匹配，空或空白则不过滤
     * @return 项目 VO 列表；分页场景下为 {@link Page}{@code <ChatProjectVO>}
     */
    @Override
    public List<ChatProjectVO> listProjects(String name) {
        // 空白关键字视为不过滤，避免 LIKE '%%' 误伤语义（虽结果等价，但意图更清晰）
        String nameFilter = name == null ? null : name.trim();
        if (nameFilter != null && nameFilter.isEmpty()) {
            nameFilter = null;
        }
        List<AiChatProject> rows = UserUtils.isSuperAdmin()
                ? projectMapper.selectAllActive(nameFilter)
                : projectMapper.selectByOwner(UserUtils.getUserId(), nameFilter);
        List<ChatProjectVO> list = new ArrayList<>(rows.size());
        for (AiChatProject row : rows) {
            list.add(toVo(row));
        }
        // PageHelper 的 select 结果是 Page 子类；若 new ArrayList 拷贝会丢掉 total
        if (rows instanceof Page) {
            Page<AiChatProject> src = (Page<AiChatProject>) rows;
            Page<ChatProjectVO> page = new Page<>(src.getPageNum(), src.getPageSize());
            // 把 count 查询得到的总条数带到 VO 页对象上
            page.setTotal(src.getTotal());
            page.addAll(list);
            return page;
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatProjectVO createProject(String name) {
        String displayName = normalizeName(name, DEFAULT_NAME);
        Date now = new Date();
        String userId = UserUtils.getUserId();
        AiChatProject row = new AiChatProject();
        row.setId(newUuid());
        row.setProjectId(newUuid());
        row.setName(displayName);
        row.setCreateBy(userId);
        row.setCreateTime(now);
        row.setUpdateBy(userId);
        row.setUpdateTime(now);
        row.setDelFlag(DEL_FLAG_NORMAL);
        projectMapper.insert(row);
        // 初始化磁盘目录（与工作区 data_id 对齐）
        workspaceFileService.ensureProjectDir(row.getProjectId());
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatProjectVO renameProject(String projectId, String name) {
        AiChatProject existing = requireOwnedProject(projectId);
        String displayName = normalizeName(name, null);
        if (displayName == null) {
            throw new ServiceException(400, "name 不能为空");
        }
        Date now = new Date();
        existing.setName(displayName);
        existing.setUpdateBy(UserUtils.getUserId());
        existing.setUpdateTime(now);
        projectMapper.updateNameByProjectId(existing);
        return toVo(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(String projectId) {
        requireOwnedProject(projectId);
        String userId = UserUtils.getUserId();
        // 进回收站：文件软删留盘 + 消息软删 + 项目软删（同一链路，避免孤儿）
        workspaceFileService.softDeleteProjectFiles(projectId);
        projectMessageService.purgeProjectMessages(projectId);
        int n = projectMapper.softDeleteByProjectId(projectId, userId);
        if (n <= 0) {
            throw new ServiceException(404, "项目不存在");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> autoRename(String projectId, String question) {
        requireOwnedProject(projectId);
        if (question == null || question.isBlank()) {
            throw new ServiceException(400, "question 不能为空");
        }
        String name = ProjectAutoRenameHelper.generateName(question);
        ChatProjectVO vo = renameProject(projectId, name);
        Map<String, String> data = new LinkedHashMap<>();
        data.put("name", vo.getName());
        return data;
    }

    @Override
    public Date lastFileUpdatedTime(String projectId) {
        requireOwnedProject(projectId);
        return workspaceFileService.lastFileUpdatedTime(projectId);
    }

    /**
     * 校验项目存在且属于当前用户。
     *
     * @param projectId 业务项目 ID
     * @return 实体
     */
    private AiChatProject requireOwnedProject(String projectId) {
        return ProjectAccess.requireAccessibleProject(projectMapper, projectId);
    }

    private static ChatProjectVO toVo(AiChatProject row) {
        ChatProjectVO vo = new ChatProjectVO();
        vo.setId(row.getId());
        vo.setProjectId(row.getProjectId());
        vo.setName(row.getName());
        vo.setCreateTime(row.getCreateTime());
        vo.setUpdatedAt(row.getUpdateTime());
        return vo;
    }

    /**
     * 规范化名称；blankDefault 非 null 时 blank 用默认值；blankDefault 为 null 时 blank 返回 null。
     */
    private static String normalizeName(String name, String blankDefault) {
        if (name == null || name.isBlank()) {
            return blankDefault;
        }
        String trimmed = name.trim();
        if (trimmed.length() > 200) {
            throw new ServiceException(400, "name 过长");
        }
        return trimmed;
    }

    private static String newUuid() {
        return UUID.randomUUID().toString();
    }
}
