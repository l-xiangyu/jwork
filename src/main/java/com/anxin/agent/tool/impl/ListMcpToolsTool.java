package com.anxin.agent.tool.impl;

import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolContextKeys;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.mcp.domain.vo.McpToolDef;
import com.anxin.mcp.service.IMcpService;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * list_mcp_tools（已废弃网关路径）：Phase 2 起不再注册为 AgentTool；
 * 对话挂载改走 {@code McpHostFacade}。类保留供管理/自测直接引用逻辑时可参考，勿加回 {@code @Component}。
 */
public class ListMcpToolsTool implements AgentTool {

    private final IMcpService mcpService;
    private final ObjectMapper objectMapper;

    /**
     * @param mcpService    MCP 服务
     * @param objectMapper  JSON 序列化
     */
    public ListMcpToolsTool(IMcpService mcpService, ObjectMapper objectMapper) {
        this.mcpService = mcpService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "list_mcp_tools";
    }

    @Override
    public String description() {
        return "列出当前可见且启用的 MCP 工具";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{},"required":[]}
                """;
    }

    /**
     * 列出当前可见且启用的 MCP 工具清单；若本轮指定了 server，则只返回这些 server。
     *
     * @return JSON 数组（server、name、description）
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        Set<String> allow = mcpAllowlist(ctx);
        List<McpToolDef> tools = mcpService.listTools();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (McpToolDef t : tools) {
            if (allow != null && !allow.isEmpty()
                    && (t.getServerName() == null || !allow.contains(t.getServerName()))) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("server", t.getServerName());
            row.put("name", t.getName());
            row.put("description", t.getDescription());
            rows.add(row);
        }
        return objectMapper.writeValueAsString(rows);
    }

    static Set<String> mcpAllowlist(ToolExecutionContext ctx) {
        if (ctx == null || ctx.getExtras() == null) {
            return null;
        }
        Object raw = ctx.getExtras().get(ToolContextKeys.MCP_SERVER_ALLOWLIST);
        if (raw == null) {
            return null;
        }
        Set<String> out = new HashSet<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    out.add(String.valueOf(o).trim());
                }
            }
        }
        return out.isEmpty() ? null : out;
    }
}
