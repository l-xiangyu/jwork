package com.anxin.skill.domain.vo;

/**
 * 用户已添加技能项（GET /api/user/skills 的 skills 元素）。
 */
public class UserSkillItemVO {

    private String skillName;

    public UserSkillItemVO() {
    }

    /**
     * @param skillName 技能名
     */
    public UserSkillItemVO(String skillName) {
        this.skillName = skillName;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }
}
