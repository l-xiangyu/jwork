package com.anxin.mcp.host;

import com.anxin.agent.turn.TurnToolDefinition;
import com.anxin.agent.turn.TurnToolRoute;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.mcp.client.McpClient;
import com.anxin.mcp.client.McpClientFactory;
import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.domain.vo.McpCallResult;
import com.anxin.mcp.domain.vo.McpToolDef;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 单次 AgentEngine.run 内的 MCP 会话。
 * <p>
 * 工具少：全量 schema 并入本轮 tools（直挂）。
 * 工具多：渐进发现（search → inspect → call），依据
 * <a href="https://modelcontextprotocol.io/docs/develop/clients/client-best-practices">Client Best Practices</a>。
 * 元工具经 TurnToolSource 注入，不进 ToolRegistry。
 */
public final class McpHostSession implements AutoCloseable {

    /** Host 元工具名（稳定；渐进模式下 tools 数组固定，利于 prompt cache） */
    public static final String META_SEARCH = "mcp_search_tools";
    public static final String META_INSPECT = "mcp_inspect_tool";
    public static final String META_CALL = "mcp_call_tool";

    private final ObjectMapper objectMapper;
    private final McpClientFactory clientFactory;
    private final String userId;
    private final String projectId;
    private final Map<String, McpClient> clients = new LinkedHashMap<>();
    /** 内部目录（全量）；LLM 可见集见 toolsByLlmName */
    private final Map<String, CatalogEntry> catalog = new LinkedHashMap<>();
    private final Map<String, TurnToolDefinition> toolsByLlmName = new LinkedHashMap<>();
    private final Map<String, TurnToolRoute> routesByLlmName = new LinkedHashMap<>();
    private boolean published;
    private boolean progressive;
    /** Facade 完成本轮 mount 后置 true；未 finalize 前不 publish，避免空目录提前锁定。 */
    private boolean finalized;

    public McpHostSession(ObjectMapper objectMapper,
                          McpClientFactory clientFactory,
                          String userId,
                          String projectId) {
        this.objectMapper = objectMapper;
        this.clientFactory = clientFactory;
        this.userId = userId;
        this.projectId = projectId;
    }

    /** 兼容旧构造（无 projectId → 无 roots）。 */
    public McpHostSession(ObjectMapper objectMapper,
                          McpClientFactory clientFactory,
                          String userId) {
        this(objectMapper, clientFactory, userId, null);
    }

    /** 本轮是否已完成挂载并发布 tools（可直接返回，勿再 mount）。 */
    public boolean isReady() {
        return finalized && published;
    }

    /**
     * Facade 在全部 mountServer 之后调用一次：按阈值直挂或渐进发现。
     */
    public void finalizeMount() {
        finalized = true;
        publishIfNeeded();
    }

    public List<TurnToolDefinition> toolDefinitions() {
        if (!finalized) {
            return List.of();
        }
        publishIfNeeded();
        return new ArrayList<>(toolsByLlmName.values());
    }

    public TurnToolRoute route(String llmName) {
        if (!finalized) {
            return null;
        }
        publishIfNeeded();
        return routesByLlmName.get(llmName);
    }

    public boolean isProgressive() {
        if (!finalized) {
            return false;
        }
        publishIfNeeded();
        return progressive;
    }

    public int catalogSize() {
        return catalog.size();
    }

    /**
     * 连接 server 并收录 tools 目录（尚未决定直挂/渐进）。
     */
    public void mountServer(AiMcpServer row) {
        if (row == null || row.getName() == null || row.getName().isBlank()) {
            return;
        }
        String serverName = row.getName().trim();
        if (clients.containsKey(serverName)) {
            return;
        }
        McpClient client = clientFactory.forHost(row, userId, projectId);
        if (!client.connect()) {
            LogUtils.warn("[McpHost] 挂载跳过 server={} err={}", serverName, client.getLastError());
            client.close();
            return;
        }
        clients.put(serverName, client);
        List<McpToolDef> tools = client.listTools();
        for (McpToolDef tool : tools) {
            if (tool == null || tool.getName() == null || tool.getName().isBlank()) {
                continue;
            }
            String wireName = tool.getName().trim();
            String llmName = McpToolNaming.toLlmName(serverName, wireName);
            if (catalog.containsKey(llmName)) {
                llmName = llmName + "_" + catalog.size();
            }
            String paramsJson;
            try {
                paramsJson = objectMapper.writeValueAsString(
                        tool.getInputSchema() != null ? tool.getInputSchema() : Map.of());
            } catch (Exception e) {
                paramsJson = "{\"type\":\"object\",\"properties\":{}}";
            }
            String desc = tool.getDescription() != null ? tool.getDescription() : "";
            if (!desc.isBlank()) {
                desc = "[MCP:" + serverName + "] " + desc;
            } else {
                desc = "MCP tool " + wireName + " on server " + serverName;
            }
            catalog.put(llmName, new CatalogEntry(llmName, serverName, wireName, desc, paramsJson));
        }
        LogUtils.info("[McpHost] 已收录 server={} tools={}", serverName, tools.size());
    }

    private void publishIfNeeded() {
        if (published) {
            return;
        }
        published = true;
        int schemaChars = estimateSchemaChars(catalog);
        int threshold = Config.mcpProgressiveSchemaCharThreshold();
        int maxTools = Math.max(1, Config.MCP_PROGRESSIVE_MAX_TOOLS);
        progressive = shouldUseProgressiveDiscovery(catalog.size(), schemaChars);
        if (progressive) {
            publishProgressive();
            LogUtils.info("[McpHost] 渐进发现开启 catalog={} schemaChars={} threshold={} maxTools={}",
                    catalog.size(), schemaChars, threshold, maxTools);
        } else {
            publishDirect();
            LogUtils.info("[McpHost] 直挂全部工具 catalog={} schemaChars={}",
                    catalog.size(), schemaChars);
        }
    }

    /**
     * 是否切换渐进发现。依据 Client Best Practices：工具定义占上下文过大时切换。
     */
    public static boolean shouldUseProgressiveDiscovery(int toolCount, int schemaChars) {
        int maxTools = Math.max(1, Config.MCP_PROGRESSIVE_MAX_TOOLS);
        int threshold = Config.mcpProgressiveSchemaCharThreshold();
        return toolCount > maxTools || schemaChars > threshold;
    }

    /**
     * 自测用：不连真实 Server，仅注入目录后 finalize。
     */
    public static McpHostSession forCatalogSelftest(ObjectMapper objectMapper,
                                                    Map<String, CatalogEntry> entries) {
        McpHostSession session = new McpHostSession(objectMapper, null, "selftest");
        if (entries != null) {
            session.catalog.putAll(entries);
        }
        session.finalizeMount();
        return session;
    }

    private void publishDirect() {
        for (CatalogEntry e : catalog.values()) {
            toolsByLlmName.put(e.llmName, new TurnToolDefinition(e.llmName, e.description, e.paramsJson));
            routesByLlmName.put(e.llmName, callRoute(e));
        }
    }

    private void publishProgressive() {
        toolsByLlmName.put(META_SEARCH, new TurnToolDefinition(
                META_SEARCH,
                "Search mounted MCP tools by keyword (progressive discovery). "
                        + "Returns matching names and short descriptions only. "
                        + "Then use " + META_INSPECT + " and " + META_CALL + ".",
                """
                        {"type":"object","properties":{"query":{"type":"string","description":"Keyword query"},"limit":{"type":"integer","description":"Max results, default 10"}},"required":["query"]}
                        """
        ));
        toolsByLlmName.put(META_INSPECT, new TurnToolDefinition(
                META_INSPECT,
                "Load full JSON Schema for one MCP tool (progressive discovery). "
                        + "Pass the exact name from " + META_SEARCH + ".",
                """
                        {"type":"object","properties":{"name":{"type":"string","description":"LLM tool name e.g. mcp__server__tool"}},"required":["name"]}
                        """
        ));
        toolsByLlmName.put(META_CALL, new TurnToolDefinition(
                META_CALL,
                "Call a mounted MCP tool by name (progressive discovery). "
                        + "Prefer " + META_INSPECT + " first. Arguments must match the tool schema.",
                """
                        {"type":"object","properties":{"name":{"type":"string","description":"LLM tool name"},"arguments":{"type":"object","description":"Tool arguments"}},"required":["name"]}
                        """
        ));
        routesByLlmName.put(META_SEARCH, new TurnToolRoute(META_SEARCH, false, (args, ctx) -> searchTools(args)));
        routesByLlmName.put(META_INSPECT, new TurnToolRoute(META_INSPECT, false, (args, ctx) -> inspectTool(args)));
        routesByLlmName.put(META_CALL, new TurnToolRoute(META_CALL, false, (args, ctx) -> callToolMeta(args, ctx)));
    }

    private String searchTools(Map<String, Object> args) {
        String query = args != null && args.get("query") != null
                ? String.valueOf(args.get("query")).trim().toLowerCase(Locale.ROOT) : "";
        int limit = 10;
        if (args != null && args.get("limit") != null) {
            try {
                limit = Math.max(1, Math.min(50, Integer.parseInt(String.valueOf(args.get("limit")))));
            } catch (NumberFormatException ignored) {
                limit = 10;
            }
        }
        List<Map<String, String>> hits = new ArrayList<>();
        String[] tokens = query.isEmpty() ? new String[0] : query.split("\\s+");
        for (CatalogEntry e : catalog.values()) {
            if (matchesQuery(e, tokens)) {
                Map<String, String> hit = new LinkedHashMap<>();
                hit.put("name", e.llmName);
                hit.put("server", e.serverName);
                hit.put("description", shortDesc(e.description));
                hits.add(hit);
                if (hits.size() >= limit) {
                    break;
                }
            }
        }
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "mode", "progressive",
                    "query", query,
                    "totalCatalog", catalog.size(),
                    "matches", hits));
        } catch (Exception ex) {
            return "{\"matches\":[]}";
        }
    }

    private String inspectTool(Map<String, Object> args) {
        String name = args != null && args.get("name") != null
                ? String.valueOf(args.get("name")).trim() : "";
        CatalogEntry e = catalog.get(name);
        if (e == null) {
            return "{\"error\":\"tool not found: " + name + "\"}";
        }
        try {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("name", e.llmName);
            out.put("server", e.serverName);
            out.put("wireName", e.wireName);
            out.put("description", e.description);
            out.put("inputSchema", objectMapper.readTree(e.paramsJson));
            out.put("hint", "Call via " + META_CALL + " with {\"name\":\"" + e.llmName + "\",\"arguments\":{...}}");
            return objectMapper.writeValueAsString(out);
        } catch (Exception ex) {
            return "{\"error\":\"inspect failed\"}";
        }
    }

    private String callToolMeta(Map<String, Object> args,
                                com.anxin.agent.tool.ToolExecutionContext ctx) {
        String name = args != null && args.get("name") != null
                ? String.valueOf(args.get("name")).trim() : "";
        CatalogEntry e = catalog.get(name);
        if (e == null) {
            return "MCP tool not found: " + name + " (use " + META_SEARCH + ")";
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> toolArgs = Map.of();
        if (args != null && args.get("arguments") instanceof Map<?, ?> m) {
            toolArgs = (Map<String, Object>) m;
        }
        return executeEntry(e, toolArgs, ctx);
    }

    private TurnToolRoute callRoute(CatalogEntry e) {
        return new TurnToolRoute(e.llmName, false, (args, ctx) -> executeEntry(e, args, ctx));
    }

    private String executeEntry(CatalogEntry e,
                                Map<String, Object> args,
                                com.anxin.agent.tool.ToolExecutionContext ctx) {
        McpClient c = clients.get(e.serverName);
        if (c == null || !c.isConnected()) {
            return "MCP 未连接: " + e.serverName;
        }
        McpToolCallContext.set(ctx);
        try {
            McpCallResult result = c.callTool(e.wireName, args);
            return result.getContent();
        } finally {
            McpToolCallContext.clear();
        }
    }

    static int estimateSchemaChars(Map<String, CatalogEntry> catalog) {
        int n = 0;
        for (CatalogEntry e : catalog.values()) {
            n += e.llmName.length();
            n += e.description != null ? e.description.length() : 0;
            n += e.paramsJson != null ? e.paramsJson.length() : 0;
            n += 64; // OpenAI function wrapper 粗估
        }
        return n;
    }

    private static boolean matchesQuery(CatalogEntry e, String[] tokens) {
        if (tokens == null || tokens.length == 0) {
            return true;
        }
        String hay = (e.llmName + " " + e.wireName + " " + e.serverName + " " + e.description)
                .toLowerCase(Locale.ROOT);
        for (String t : tokens) {
            if (t == null || t.isBlank()) {
                continue;
            }
            if (!hay.contains(t.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    private static String shortDesc(String desc) {
        if (desc == null) {
            return "";
        }
        String d = desc.replace('\n', ' ').trim();
        return d.length() > 160 ? d.substring(0, 157) + "..." : d;
    }

    @Override
    public void close() {
        for (McpClient client : clients.values()) {
            try {
                client.close();
            } catch (Exception e) {
                LogUtils.warn("[McpHost] close 失败: {}", e.getMessage());
            }
        }
        clients.clear();
        catalog.clear();
        toolsByLlmName.clear();
        routesByLlmName.clear();
        published = false;
        progressive = false;
        finalized = false;
    }

    /** 目录项（Host 侧缓存，不进模型除非直挂或 inspect）。 */
    public static final class CatalogEntry {
        final String llmName;
        final String serverName;
        final String wireName;
        final String description;
        final String paramsJson;

        CatalogEntry(String llmName, String serverName, String wireName,
                     String description, String paramsJson) {
            this.llmName = llmName;
            this.serverName = serverName;
            this.wireName = wireName;
            this.description = description;
            this.paramsJson = paramsJson;
        }

        public static CatalogEntry of(String llmName, String serverName, String wireName,
                                      String description, String paramsJson) {
            return new CatalogEntry(llmName, serverName, wireName, description, paramsJson);
        }
    }
}
