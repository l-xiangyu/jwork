package com.anxin.employee.domain.vo;

import java.util.List;

/**
 * 自定义员工列表项。
 */
public class EmployeeItemVO {

    /** 发布记录主键 */
    private String id;
    /** Agent 编码 */
    private String agentCode;
    /** 展示名称 */
    private String name;
    /** 用户填写的角色（从 role 解析或原样返回） */
    private String title;
    /** 完整角色 prompt（存库字段） */
    private String role;
    /** 用户填写的描述（base_instructions） */
    private String description;
    /** 版本号 */
    private String version;
    /** 技能列表（已解析） */
    private List<String> skills;
    /** 发布状态 */
    private String status;
    /** 发布方 */
    private String publisher;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAgentCode() {
        return agentCode;
    }

    public void setAgentCode(String agentCode) {
        this.agentCode = agentCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public List<String> getSkills() {
        return skills;
    }

    public void setSkills(List<String> skills) {
        this.skills = skills;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }
}
