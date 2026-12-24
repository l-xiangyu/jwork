package com.anxin.skill.service;

import com.anxin.skill.domain.vo.SkillMarketItemVO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Map;

/**
 * 技能管理服务接口。
 * <p>
 * 技能正文存文件系统（{@link com.anxin.config.Config#SKILLS_DIR}），元数据存 {@code ai_skill_package}，
 * 用户「已添加」关系存 {@code ai_user_skill}。
 */
public interface ISkillService {

    /**
     * 技能市场列表：查 {@code ai_skill_package}（内置 source=system + 当前用户 source=user）。
     * <p>
     * 禁止运行时扫盘列内置；磁盘仅在重载同步或读正文时使用。
     *
     * @return 市场展示项（含 source/nameCn/description/status）
     */
    List<SkillMarketItemVO> listMarketplace();

    /**
     * 页面「我的技能 → 从技能库添加」同一集合：内置=启用且已添加；自建=启用。
     *
     * @return 可用技能元数据（查库）
     */
    List<SkillMarketItemVO> listLibraryAddableSkills();

    /**
     * 本员工本轮可用技能。
     * <ul>
     *   <li>员工 {@code skills} 空 → 等同「从技能库添加」可用集</li>
     *   <li>非空 → 按配置名逐个查库：不存在 / {@code inactive} 直接丢掉；
     *       仍须落在「从技能库添加」规则内（如内置未添加不可用）</li>
     * </ul>
     *
     * @param agentSkillNames 员工配置 skills 列表，可空
     * @return 本轮可用技能元数据
     */
    List<SkillMarketItemVO> resolveAllowedSkills(List<String> agentSkillNames);

    /**
     * 按技能名加载正文：查库取 {@code file_path} 再读盘；路径空则回退约定路径。
     *
     * @param name 技能名
     * @return SKILL.md 全文
     */
    String loadSkillBody(String name);

    /**
     * 按需读取技能包内相对路径文件（相对该技能目录，如 {@code references/foo.md}）。
     * 可见性/启停校验与 {@link #loadSkillBody(String)} 相同；路径须落在该技能目录内。
     *
     * @param name         技能名
     * @param relativePath 包内相对路径
     * @return UTF-8 文本内容
     */
    String loadSkillPackageFile(String name, String relativePath);

    /**
     * 管理端技能列表：仅系统内置（目录扫描 + DB {@code source=system}），可按 status 过滤。
     * 不包含用户个人创建（{@code source=user}）。
     *
     * @param status 可选状态过滤（active/inactive），空则不过滤
     * @return {@code { skills: [...] }}
     */
    Map<String, Object> listAdminSkills(String status);

    /**
     * 手动重载：扫描技能目录，将元数据同步进 {@code ai_skill_package}。
     * 不加载引擎内存，仅 DB 同步。
     */
    void reloadFromDirectory();

    /**
     * 删除技能（用户创建的可删；系统内置目录技能禁止删除）。
     *
     * @param name 技能名
     */
    void deleteSkill(String name);

    /**
     * 启停技能。
     *
     * @param name   技能名
     * @param action enable / disable
     */
    void toggleSkill(String name, String action);

    /**
     * 管理端导入技能（multipart），导入为 system 来源。
     *
     * @param file 上传的 .md 或 .zip
     * @return 导入后的技能名
     */
    String importAdminSkill(MultipartFile file) throws IOException;

    /**
     * 用户端导入技能（二进制 + X-Filename 头），导入为 user 来源并自动加入「我的技能」。
     *
     * @param data     文件二进制
     * @param filename 原始文件名（用于推断技能名）
     * @return {@code { name: "skill-name" }}
     */
    Map<String, Object> importUserSkill(byte[] data, String filename) throws IOException;

    /**
     * 读取 SKILL.md 全文（实时读文件，不走缓存）。
     *
     * @param name 技能名
     * @return {@code { content: "..." }}
     */
    Map<String, Object> getSkillContent(String name);

    /**
     * 启停当前用户自己创建的技能（仅 source=user 且 create_by=当前用户）。
     *
     * @param name   技能名
     * @param action enable / disable
     */
    void toggleUserCreatedSkill(String name, String action);

    /**
     * 保存技能内容：写文件 + 更新 DB 元数据 + 加入当前用户技能库。
     *
     * @param name    技能名
     * @param content SKILL.md 全文
     */
    void saveSkill(String name, String content);

    /**
     * 导出当前用户创建的技能为 zip（仅 source=user）。
     *
     * @param outputStream HTTP 响应输出流
     */
    void exportUserCreatedZip(OutputStream outputStream) throws IOException;

    /**
     * 导出技能目录下所有文件为 zip 流。
     *
     * @param outputStream HTTP 响应输出流
     */
    void exportZip(OutputStream outputStream) throws IOException;

    /**
     * 当前用户已添加的技能列表。
     *
     * @return {@code { skills: [{ skillName }] }}
     */
    Map<String, Object> listUserSkills();

    /**
     * 添加或移除用户技能关联。
     *
     * @param skillName 技能名
     * @param action    add / remove
     */
    void updateUserSkill(String skillName, String action);
}
