package com.anxin.employee.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * Prompt 片段（ai_prompt_segment）。
 */
public class AiPromptSegment extends BaseEntity {

    /** 主键 */
    private String id;
    /** 片段唯一编码 */
    private String code;
    /** 片段正文内容 */
    private String content;
    /** 删除标记：0=正常 1=已删 */
    private String delFlag;

    /**
     * 获取主键。
     */
    public String getId() {
        return id;
    }

    /**
     * 设置主键。
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取片段编码。
     */
    public String getCode() {
        return code;
    }

    /**
     * 设置片段编码。
     */
    public void setCode(String code) {
        this.code = code;
    }

    /**
     * 获取片段内容。
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置片段内容。
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * 获取删除标记。
     */
    public String getDelFlag() {
        return delFlag;
    }

    /**
     * 设置删除标记。
     */
    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
