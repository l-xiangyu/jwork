package com.anxin.agent.tool.impl;

import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.mcp.domain.vo.McpCallResult;
import com.anxin.mcp.service.IMcpService;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * call_mcp_tool（已废弃网关路径）：Phase 2 起不再注册为 AgentTool；
 * 对话调用改走 Host 挂载的 {@code mcp__server__tool}。勿加回 {@code @Component}。
 */
public class CallMcpTool implements AgentTool {

    private final IMcpService mcpService;
    private final ObjectMapper objectMapper;

    /**
     * @param mcpService    MCP 服务
     * @param objectMapper  JSON 序列化
     */
    public CallMcpTool(IMcpService mcpService, ObjectMapper objectMapper) {
        this.mcpService = mcpService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "call_mcp_tool";
    }

    @Override
    public String description() {
        return "调用 MCP 工具";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"server_name":{"type":"string"},"tool_name":{"type":"string"},"arguments":{"type":"object"}},"required":["server_name","tool_name"]}
                """;
    }

    /**
     * 调用指定 MCP 服务器的工具，兼容 snake_case / camelCase 参数名。
     *
     * @return JSON 格式的 success + content
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        String server = ToolArgs.str(args, "server_name");
        if (server.isEmpty()) {
            server = ToolArgs.str(args, "serverName");
        }
        String tool = ToolArgs.str(args, "tool_name");
        if (tool.isEmpty()) {
            tool = ToolArgs.str(args, "toolName");
        }
        Set<String> allow = ListMcpToolsTool.mcpAllowlist(ctx);
        if (allow != null && !allow.isEmpty() && (server.isEmpty() || !allow.contains(server))) {
            Map<String, Object> denied = new LinkedHashMap<>();
            denied.put("success", false);
            denied.put("content", "本轮未点名该 MCP 服务器，禁止调用: " + server);
            return objectMapper.writeValueAsString(denied);
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> arguments = args.get("arguments") instanceof Map
                ? (Map<String, Object>) args.get("arguments")
                : Map.of();
        McpCallResult result = mcpService.callTool(server, tool, arguments);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", result.isSuccess());
        out.put("content", result.getContent());
        return objectMapper.writeValueAsString(out);
    }
}
