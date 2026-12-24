package com.anxin.project.service;

import com.anxin.project.domain.vo.ChatProjectVO;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 聊天项目服务。
 */
public interface IChatProjectService {

    /**
     * 当前用户项目列表（按更新时间降序）。
     * <p>
     * 配合 PageHelper 使用时返回列表可能是 {@code Page} 实例；调用方勿盲目包装为普通 ArrayList。
     *
     * @param name 标题模糊匹配，空则不过滤
     * @return 项目 VO 列表
     */
    List<ChatProjectVO> listProjects(String name);

    /**
     * 创建项目：生成 id + projectId，初始化磁盘目录。
     *
     * @param name 可选名称，空则「未命名项目」
     * @return 新建项目 VO
     */
    ChatProjectVO createProject(String name);

    /**
     * 重命名项目。
     *
     * @param projectId 业务项目 ID
     * @param name      新名称
     * @return 更新后 VO
     */
    ChatProjectVO renameProject(String projectId, String name);

    /**
     * 删除项目（软删项目行 + 清理工作区文件与磁盘）。
     *
     * @param projectId 业务项目 ID
     */
    void deleteProject(String projectId);

    /**
     * LLM 智能命名并写回；失败回退截断首问。
     *
     * @param projectId 业务项目 ID
     * @param question  首问
     * @return {@code name} 映射
     */
    Map<String, String> autoRename(String projectId, String question);

    /**
     * 项目产出文件最后修改时间。
     *
     * @param projectId 业务项目 ID
     * @return 时间，无文件则 null
     */
    Date lastFileUpdatedTime(String projectId);
}
