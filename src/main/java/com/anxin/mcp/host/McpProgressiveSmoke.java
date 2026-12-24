package com.anxin.mcp.host;

import com.anxin.config.Config;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 5 渐进发现自测（不启 Spring、不连远端 Server）。
 * 运行：mvn -q exec:java -Dexec.mainClass=com.anxin.mcp.host.McpProgressiveSmoke
 * 交付后可删；结果写入 MCP_DELIVERY_TEST_LOG。
 */
public final class McpProgressiveSmoke {

    private McpProgressiveSmoke() {
    }

    public static void main(String[] args) throws Exception {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    public static String runAll() throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append(testThresholdConfig()).append('\n');
        sb.append(testDirectMountFewTools()).append('\n');
        sb.append(testProgressiveByCount()).append('\n');
        sb.append(testSearchInspectMeta()).append('\n');
        sb.append("ALL_PASS");
        return sb.toString();
    }

    private static String testThresholdConfig() {
        int th = Config.mcpProgressiveSchemaCharThreshold();
        if (th <= 0) {
            throw new AssertionError("threshold must be > 0, got " + th);
        }
        if (McpHostSession.shouldUseProgressiveDiscovery(1, 10)) {
            throw new AssertionError("tiny catalog should not progressive");
        }
        if (!McpHostSession.shouldUseProgressiveDiscovery(Config.MCP_PROGRESSIVE_MAX_TOOLS + 1, 1)) {
            throw new AssertionError("over max tools should progressive");
        }
        if (!McpHostSession.shouldUseProgressiveDiscovery(1, th + 1)) {
            throw new AssertionError("over schema chars should progressive");
        }
        return "PASS threshold config th=" + th + " maxTools=" + Config.MCP_PROGRESSIVE_MAX_TOOLS;
    }

    private static String testDirectMountFewTools() {
        ObjectMapper om = JsonMapper.builder().build();
        Map<String, McpHostSession.CatalogEntry> cat = new LinkedHashMap<>();
        cat.put("mcp__demo__echo", McpHostSession.CatalogEntry.of(
                "mcp__demo__echo", "demo", "echo",
                "[MCP:demo] echo", "{\"type\":\"object\",\"properties\":{}}"));
        cat.put("mcp__demo__ping", McpHostSession.CatalogEntry.of(
                "mcp__demo__ping", "demo", "ping",
                "[MCP:demo] ping", "{\"type\":\"object\",\"properties\":{}}"));
        McpHostSession session = McpHostSession.forCatalogSelftest(om, cat);
        if (session.isProgressive()) {
            throw new AssertionError("few tools must direct-mount");
        }
        List<String> names = session.toolDefinitions().stream()
                .map(d -> d.name()).collect(Collectors.toList());
        if (names.size() != 2 || !names.contains("mcp__demo__echo") || !names.contains("mcp__demo__ping")) {
            throw new AssertionError("direct tools mismatch: " + names);
        }
        if (session.route("mcp__demo__echo") == null) {
            throw new AssertionError("missing route for direct tool");
        }
        return "PASS direct mount names=" + names;
    }

    private static String testProgressiveByCount() {
        ObjectMapper om = JsonMapper.builder().build();
        Map<String, McpHostSession.CatalogEntry> cat = new LinkedHashMap<>();
        int n = Config.MCP_PROGRESSIVE_MAX_TOOLS + 5;
        for (int i = 0; i < n; i++) {
            String llm = "mcp__bulk__tool" + i;
            cat.put(llm, McpHostSession.CatalogEntry.of(
                    llm, "bulk", "tool" + i,
                    "[MCP:bulk] tool " + i + " does something useful for testing progressive discovery",
                    "{\"type\":\"object\",\"properties\":{\"x\":{\"type\":\"string\"}},\"required\":[\"x\"]}"));
        }
        McpHostSession session = McpHostSession.forCatalogSelftest(om, cat);
        if (!session.isProgressive()) {
            throw new AssertionError("expected progressive for " + n + " tools");
        }
        List<String> names = session.toolDefinitions().stream()
                .map(d -> d.name()).collect(Collectors.toList());
        if (names.size() != 3
                || !names.contains(McpHostSession.META_SEARCH)
                || !names.contains(McpHostSession.META_INSPECT)
                || !names.contains(McpHostSession.META_CALL)) {
            throw new AssertionError("progressive meta tools mismatch: " + names);
        }
        if (names.stream().anyMatch(s -> s.startsWith("mcp__bulk__"))) {
            throw new AssertionError("full schemas must not be injected in progressive mode");
        }
        int schemaChars = McpHostSession.estimateSchemaChars(cat);
        return "PASS progressive catalog=" + n + " llmTools=3 schemaChars=" + schemaChars;
    }

    private static String testSearchInspectMeta() throws Exception {
        ObjectMapper om = JsonMapper.builder().build();
        Map<String, McpHostSession.CatalogEntry> cat = new LinkedHashMap<>();
        int n = Config.MCP_PROGRESSIVE_MAX_TOOLS + 3;
        for (int i = 0; i < n; i++) {
            String llm = "mcp__srv__alpha" + i;
            cat.put(llm, McpHostSession.CatalogEntry.of(
                    llm, "srv", "alpha" + i,
                    "[MCP:srv] alpha helper " + i,
                    "{\"type\":\"object\",\"properties\":{\"q\":{\"type\":\"string\"}}}"));
        }
        cat.put("mcp__crm__update_record", McpHostSession.CatalogEntry.of(
                "mcp__crm__update_record", "crm", "update_record",
                "[MCP:crm] Update fields on a CRM object",
                "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}"));
        McpHostSession session = McpHostSession.forCatalogSelftest(om, cat);
        if (!session.isProgressive()) {
            throw new AssertionError("expected progressive");
        }
        String searchJson = session.route(McpHostSession.META_SEARCH)
                .execute(Map.of("query", "crm update", "limit", 5), null);
        if (!searchJson.contains("mcp__crm__update_record")) {
            throw new AssertionError("search miss: " + searchJson);
        }
        String inspectJson = session.route(McpHostSession.META_INSPECT)
                .execute(Map.of("name", "mcp__crm__update_record"), null);
        if (!inspectJson.contains("inputSchema") || !inspectJson.contains("update_record")) {
            throw new AssertionError("inspect miss: " + inspectJson);
        }
        String callMissing = session.route(McpHostSession.META_CALL)
                .execute(Map.of("name", "mcp__crm__update_record", "arguments", Map.of("id", "1")), null);
        if (callMissing == null || !callMissing.contains("MCP 未连接")) {
            throw new AssertionError("call without client should report disconnect: " + callMissing);
        }
        return "PASS search/inspect/call-meta";
    }
}
