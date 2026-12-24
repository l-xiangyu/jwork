package com.anxin.message.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * 项目消息实体，对应表 {@code ai_chat_project_message}。
 * <p>
 * 主键 {@code id} 即对外消息 ID（撤回 target_message_id、流式 upsert 键）。
 */
public class AiChatProjectMessage extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** 业务项目 ID */
    private String projectId;
    /** 项目内递增序号 */
    private Long seq;
    /** 角色：user / assistant / tool / system */
    private String role;
    /** 正文 */
    private String content;
    /** 思考过程 */
    private String reasoningContent;
    /** 状态：running / finished / error / revoked / aborted / suspended */
    private String status;
    /** 同轮关联 ID */
    private String turnId;
    /** 扩展 JSON 文本 */
    private String payload;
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

    public Long getSeq() {
        return seq;
    }

    public void setSeq(Long seq) {
        this.seq = seq;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getReasoningContent() {
        return reasoningContent;
    }

    public void setReasoningContent(String reasoningContent) {
        this.reasoningContent = reasoningContent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTurnId() {
        return turnId;
    }

    public void setTurnId(String turnId) {
        this.turnId = turnId;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
