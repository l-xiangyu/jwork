package com.anxin.mcp.domain;

import com.anxin.framework.web.entity.BaseEntity;

/**
 * MCP 服务器配置实体，对应表 {@code ai_mcp_server}。
 * <p>
 * {@code connected} 不落库，仅在 VO / 调用时按需探测。
 */
public class AiMcpServer extends BaseEntity {

    /** 主键 UUID */
    private String id;
    /** 服务器名（同用户下与 source 组合唯一） */
    private String name;
    /** 来源：system / user */
    private String source;
    /** 传输类型：http / stdio */
    private String type;
    /** HTTP 地址 */
    private String url;
    /** stdio 启动命令 */
    private String command;
    /** stdio 参数 JSON 数组文本 */
    private String args;
    /** 环境变量 JSON 对象文本 */
    private String env;
    /** HTTP 请求头 JSON 对象文本 */
    private String headers;
    /** 配置开关：1=启用 0=停用 */
    private Integer enabled;
    /** 删除标记：0=正常 1=已删 */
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

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public String getArgs() {
        return args;
    }

    public void setArgs(String args) {
        this.args = args;
    }

    public String getEnv() {
        return env;
    }

    public void setEnv(String env) {
        this.env = env;
    }

    public String getHeaders() {
        return headers;
    }

    public void setHeaders(String headers) {
        this.headers = headers;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
