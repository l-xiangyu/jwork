package com.anxin.admin.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * 聊天模型配置，对应表 {@code ai_chat_model_config}。
 */
public class AiChatModelConfig extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** 模型名（聊天选用） */
    private String name;
    /** 协议类型：openai-compatible / anthropic / mock */
    private String providerType;
    /** 调用地址，可空 */
    private String baseUrl;
    /** active / inactive */
    private String status;
    /** 0=正常 1=已删 */
    private String delFlag;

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

    public String getProviderType() {
        return providerType;
    }

    public void setProviderType(String providerType) {
        this.providerType = providerType;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
