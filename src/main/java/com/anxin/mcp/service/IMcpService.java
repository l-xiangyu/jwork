package com.anxin.mcp.service;

import com.anxin.mcp.domain.vo.McpCallResult;
import com.anxin.mcp.domain.vo.McpPromptDef;
import com.anxin.mcp.domain.vo.McpResourceDef;
import com.anxin.mcp.domain.vo.McpServerVO;
import com.anxin.mcp.domain.vo.McpToolDef;

import java.util.List;
import java.util.Map;

/**
 * MCP 管理与按需调用服务（供引擎 listTools / callTool）。
 * <p>
 * 不常驻连接：工具调用为短连接；连通性由 {@link #testServer} 主动测试。
 */
public interface IMcpService {

    /**
     * 可见服务器列表（内置 + 当前用户）。不做连通探测；connected/toolCount 仅作占位。
     */
    List<McpServerVO> listServers();

    /**
     * 新增用户 MCP 配置；落库后做一次连通探测（不常驻），返回是否探测成功。
     */
    boolean addServer(Map<String, Object> body);

    /**
     * 更新用户自建 MCP（禁止改内置）。
     */
    void updateServer(Map<String, Object> body);

    /**
     * 软删用户自建 MCP（禁止删内置）。
     */
    void removeServer(String serverName);

    /**
     * 主动测试 MCP（initialize + tools/list），只读，不改 enabled。
     * 停用的也可测。返回详细报告。
     *
     * @param serverName 服务器名
     * @return 测试报告 Map
     */
    Map<String, Object> testServer(String serverName);

    /**
     * 兼容旧 connect 接口：等价于 {@link #testServer} 的精简结果（无 disconnect 语义）。
     */
    Map<String, Object> connect(String serverName, String action);

    /**
     * 批量导入用户 MCP。
     */
    int importServers(Map<String, Object> body);

    /**
     * 聚合当前用户可见且启用的 MCP 工具定义（按需短连）。
     */
    List<McpToolDef> listTools();

    /**
     * 按服务器名 + 工具名调用（供引擎）。
     */
    McpCallResult callTool(String serverName, String toolName, Map<String, Object> arguments);

    /**
     * 聚合可见启用 server 的 resources/list（短连）。
     */
    List<McpResourceDef> listResources(String serverName);

    /**
     * resources/read（短连）。
     */
    String readResource(String serverName, String uri);

    /**
     * 聚合可见启用 server 的 prompts/list（短连）。
     */
    List<McpPromptDef> listPrompts(String serverName);

    /**
     * prompts/get（短连）→ 可读文本。
     */
    String getPrompt(String serverName, String promptName, Map<String, Object> arguments);

    /**
     * 恢复本轮 MCP elicitation（form/url）。
     */
    boolean resumeElicitation(String elicitId, String action, Map<String, Object> content);

    /**
     * 恢复本轮 MCP sampling（request/response 两阶段确认）。
     */
    boolean resumeSampling(String samplingId, String action, Map<String, Object> content);
}
