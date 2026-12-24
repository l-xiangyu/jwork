package com.anxin.mcp.host;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.engine.AgentRunRequest;
import com.anxin.agent.turn.TurnContext;
import com.anxin.agent.turn.TurnToolDefinition;
import com.anxin.agent.turn.TurnToolRoute;
import com.anxin.agent.turn.TurnToolSource;
import com.anxin.common.utils.LogUtils;
import com.anxin.mcp.client.McpClientFactory;
import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.mapper.AiMcpServerMapper;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP Host：实现通用 {@link TurnToolSource}。
 * 闸门：员工 mcp_enabled → server enabled → 可选 @/员工 allowlist 收窄。
 */
@Component
public class McpHostFacade implements TurnToolSource {

    private final AiMcpServerMapper mcpServerMapper;
    private final ObjectMapper objectMapper;
    private final McpClientFactory clientFactory;
    /** turnId → 本轮会话 */
    private final Map<String, McpHostSession> sessions = new ConcurrentHashMap<>();

    public McpHostFacade(AiMcpServerMapper mcpServerMapper,
                         ObjectMapper objectMapper,
                         McpClientFactory clientFactory) {
        this.mcpServerMapper = mcpServerMapper;
        this.objectMapper = objectMapper;
        this.clientFactory = clientFactory;
    }

    @Override
    public List<TurnToolDefinition> extraTools(TurnContext ctx) {
        AgentRunRequest req = ctx != null ? ctx.request() : null;
        AgentConfig agent = req != null ? req.getAgentConfig() : null;
        if (agent == null || !agent.isMcpEnabled()) {
            return List.of();
        }
        String userId = ctx.userId();
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        String turnId = ctx.turnId();
        McpHostSession session = sessions.computeIfAbsent(turnId,
                id -> new McpHostSession(objectMapper, clientFactory, userId, ctx.projectId()));
        if (session.isReady()) {
            return session.toolDefinitions();
        }
        List<AiMcpServer> rows = resolveServers(userId, agent, req.getMcpServerAllowlist());
        for (AiMcpServer row : rows) {
            try {
                session.mountServer(row);
            } catch (Exception e) {
                LogUtils.warn("[McpHostFacade] mount 失败 name={} err={}",
                        row.getName(), e.getMessage());
            }
        }
        session.finalizeMount();
        return session.toolDefinitions();
    }

    @Override
    public Optional<TurnToolRoute> route(String toolName, TurnContext ctx) {
        if (ctx == null || toolName == null || toolName.isBlank()) {
            return Optional.empty();
        }
        McpHostSession session = sessions.get(ctx.turnId());
        if (session == null) {
            return Optional.empty();
        }
        TurnToolRoute r = session.route(toolName.trim());
        return Optional.ofNullable(r);
    }

    @Override
    public void endTurn(TurnContext ctx) {
        if (ctx == null || ctx.turnId() == null) {
            return;
        }
        McpHostSession session = sessions.remove(ctx.turnId());
        if (session != null) {
            session.close();
        }
    }

    private List<AiMcpServer> resolveServers(String userId,
                                             AgentConfig agent,
                                             List<String> turnAllowlist) {
        List<AiMcpServer> visible = mcpServerMapper.selectVisible(userId);
        Set<String> turnNames = toNameSet(turnAllowlist);
        Set<String> agentNames = toNameSet(agent.getMcpServerAllowlist());
        List<AiMcpServer> out = new ArrayList<>();
        for (AiMcpServer row : visible) {
            if (row == null || row.getName() == null) {
                continue;
            }
            if (row.getEnabled() == null || row.getEnabled() != 1) {
                continue;
            }
            String name = row.getName().trim();
            if (!agentNames.isEmpty() && !agentNames.contains(name)) {
                continue;
            }
            if (!turnNames.isEmpty() && !turnNames.contains(name)) {
                continue;
            }
            out.add(row);
        }
        return out;
    }

    private static Set<String> toNameSet(List<String> names) {
        Set<String> set = new LinkedHashSet<>();
        if (names == null) {
            return set;
        }
        for (String n : names) {
            if (n != null && !n.isBlank()) {
                set.add(n.trim());
            }
        }
        return set;
    }
}
