package com.anxin.employee.domain.vo;

import java.util.List;

/**
 * 员工市场条目。
 */
public class MarketplaceItemVO {

    /** 发布记录主键 */
    private String id;
    /** Agent 编码 */
    private String code;
    /** 展示名称 */
    private String name;
    /** 图标（当前用名称占位） */
    private String icon;
    /** 市场描述 */
    private String desc;
    /** 技能列表（已解析） */
    private List<String> skills;
    /** 是否系统内置 */
    private Boolean builtin;
    /** 发布状态 */
    private String status;

    /**
     * 获取发布记录主键。
     */
    public String getId() {
        return id;
    }

    /**
     * 设置发布记录主键。
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取 Agent 编码。
     */
    public String getCode() {
        return code;
    }

    /**
     * 设置 Agent 编码。
     */
    public void setCode(String code) {
        this.code = code;
    }

    /**
     * 获取展示名称。
     */
    public String getName() {
        return name;
    }

    /**
     * 设置展示名称。
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取图标。
     */
    public String getIcon() {
        return icon;
    }

    /**
     * 设置图标。
     */
    public void setIcon(String icon) {
        this.icon = icon;
    }

    /**
     * 获取市场描述。
     */
    public String getDesc() {
        return desc;
    }

    /**
     * 设置市场描述。
     */
    public void setDesc(String desc) {
        this.desc = desc;
    }

    /**
     * 获取技能列表。
     */
    public List<String> getSkills() {
        return skills;
    }

    /**
     * 设置技能列表。
     */
    public void setSkills(List<String> skills) {
        this.skills = skills;
    }

    /**
     * 获取是否系统内置。
     */
    public Boolean getBuiltin() {
        return builtin;
    }

    /**
     * 设置是否系统内置。
     */
    public void setBuiltin(Boolean builtin) {
        this.builtin = builtin;
    }

    /**
     * 获取发布状态。
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置发布状态。
     */
    public void setStatus(String status) {
        this.status = status;
    }
}
