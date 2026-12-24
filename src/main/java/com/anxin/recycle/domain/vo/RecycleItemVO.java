package com.anxin.recycle.domain.vo;

/**
 * 回收站列表项。
 */
public class RecycleItemVO {

    /** 恢复/永久删用的业务 id：项目为 project_id，文件为节点 id */
    private String id;

    /** 展示名 */
    private String name;

    /** project | file */
    private String type;

    /** 删除时间（软删时的 update_time） */
    private String deletedAt;

    /**
     * 文件项所属项目展示名；查不到则为 null（前端不展示）。
     * 仅 type=file 时有意义。
     */
    private String projectName;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(String deletedAt) {
        this.deletedAt = deletedAt;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }
}
