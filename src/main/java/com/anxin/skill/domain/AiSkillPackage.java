package com.anxin.skill.domain;

import java.util.Date;

/**
 * 技能包元数据（表 ai_skill_package）。
 * <p>
 * 一行对应一个技能；正文在文件系统，此处仅存描述、来源、状态等。
 */
public class AiSkillPackage {

    /** 自增主键 */
    private Integer id;
    /** 技能唯一名（与目录名 / frontmatter name 对齐） */
    private String skillName;
    /** 展示版本号 */
    private String version;
    /** 描述摘要（通常取 frontmatter description 首行） */
    private String description;
    /** 作者/发布方 */
    private String author;
    /** SKILL.md 相对技能根目录的路径 */
    private String filePath;
    /** 来源：system=内置目录扫描，user=用户创建 */
    private String source;
    /** 创建人用户 ID（用户技能时有值） */
    private String createBy;
    /** 状态：active / inactive */
    private String status;
    /** 下载次数（预留） */
    private Integer downloadCount;
    private Date createdAt;
    private Date updatedAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(Integer downloadCount) {
        this.downloadCount = downloadCount;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }
}
