package com.anxin.skill.domain.vo;

/**
 * 技能市场列表项（GET /api/skillmarket 的 data 元素）。
 */
public class SkillMarketItemVO {

    /** 技能英文名（frontmatter name） */
    private String name;
    /** 中文名（frontmatter name-cn） */
    private String nameCn;
    /** 描述摘要 */
    private String description;
    /** active / inactive */
    private String status;
    /** system=内置技能库，user=用户创建 */
    private String source;
    /** 展示版本 */
    private String version;
    /** 作者/发布方 */
    private String author;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNameCn() {
        return nameCn;
    }

    public void setNameCn(String nameCn) {
        this.nameCn = nameCn;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }
}
