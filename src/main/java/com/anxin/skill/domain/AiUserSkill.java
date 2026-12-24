package com.anxin.skill.domain;

import java.util.Date;

/**
 * 用户已添加技能（表 ai_user_skill）。
 * <p>
 * 记录用户从技能库「添加」到「我的技能」的关联，与技能正文存储无关。
 */
public class AiUserSkill {

    /** 主键 UUID */
    private String id;
    /** 用户 ID */
    private String userId;
    /** 技能名 */
    private String skillName;
    /** 关联状态：active / inactive */
    private String status;
    private String createBy;
    private Date createTime;
    private String updateBy;
    private Date updateTime;
    /** 删除标记：0=有效 1=已移除 */
    private String delFlag;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public Date getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
