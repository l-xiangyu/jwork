package com.anxin.project.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * 聊天项目实体，对应表 {@code ai_chat_project}（一项目一会话，无话题）。
 */
public class AiChatProject extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** 业务项目 ID（API / 目录 / data_id） */
    private String projectId;
    /** 项目名称 */
    private String name;
    /** 删除标记：0=正常 1=已删 */
    private String delFlag;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
