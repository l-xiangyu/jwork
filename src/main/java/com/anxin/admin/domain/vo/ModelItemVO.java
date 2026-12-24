package com.anxin.admin.domain.vo;

/**
 * 模型列表项（GET /api/admin/models）。
 */
public class ModelItemVO {

    private String id;
    private String name;
    /** 对外字段名 provider，对应库列 provider_type */
    private String provider;
    private String baseUrl;
    private String status;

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

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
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
}
