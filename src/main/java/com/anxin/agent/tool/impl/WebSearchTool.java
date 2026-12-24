package com.anxin.agent.tool.impl;

import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * web_search：博查 Web Search API（全网检索结果，不含博查 AI Search 总结）。
 */
@Component
public class WebSearchTool implements AgentTool {

    private static final Set<String> ALLOWED_ARG_KEYS = Set.of(
            "query", "count", "freshness", "summary");

    private static final Set<String> ALLOWED_FRESHNESS = Set.of(
            "nolimit", "oneday", "oneweek", "onemonth", "oneyear");

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public WebSearchTool(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, Config.HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS)))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public String name() {
        return "web_search";
    }

    @Override
    public List<String> aliases() {
        return List.of("bing_search");
    }

    @Override
    public String description() {
        return "联网搜索：根据关键词检索公开网页，返回标题/链接/摘要列表。"
                + "用户已开启联网时，在判定「数据不足/信息缺口」前必须先调用本工具尝试补齐公开事实。"
                + "按主题拆多条 query 分别搜；重要检索 count 建议 10–15。"
                + "用于最新信息、事实核对、行业/公司/政策等公开资料。"
                + "入参 query 必填；可选 count、freshness、summary。"
                + "公开网页检索优先本工具，不要用 http_request 随意抓网页。"
                + "不要用本工具替代工作区 read_file 或技能包 read_skills。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","additionalProperties":false,"properties":{"query":{"type":"string","description":"搜索关键词或自然语言问题"},"count":{"type":"integer","description":"返回条数 1-50，默认见配置"},"freshness":{"type":"string","description":"时间范围：noLimit/oneDay/oneWeek/oneMonth/oneYear，或日期/区间"},"summary":{"type":"boolean","description":"是否返回较长摘要，默认 true"}},"required":["query"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        String unknown = ToolArgs.rejectUnknownKeys(args, ALLOWED_ARG_KEYS, "web_search");
        if (unknown != null) {
            return unknown;
        }
        String apiKey = Config.BOCHA_API_KEY;
        if (apiKey == null || apiKey.isBlank()) {
            return "错误：未配置博查 API Key（环境变量 JAI_BOCHA_API_KEY 或 BOCHA_API_KEY）";
        }
        String query = ToolArgs.str(args, "query");
        if (query.isEmpty()) {
            return "错误：query 不能为空";
        }
        int count = parseCount(args.get("count"));
        String freshness = normalizeFreshness(ToolArgs.str(args, "freshness"));
        boolean summary = parseSummary(args.get("summary"));

        ObjectNode body = objectMapper.createObjectNode();
        body.put("query", query);
        body.put("count", count);
        body.put("summary", summary);
        if (freshness != null && !freshness.isBlank()) {
            body.put("freshness", freshness);
        }

        String base = Config.BOCHA_BASE_URL == null ? "" : Config.BOCHA_BASE_URL.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.isBlank()) {
            return "错误：博查 API 基址未配置";
        }
        String url = base + "/v1/web-search";
        int timeoutSec = Math.max(5, Config.WEB_SEARCH_TIMEOUT_SECONDS);

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        LogUtils.info("[web_search] request queryLen={} count={} freshness={}",
                query.length(), count, freshness != null ? freshness : "");

        final HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            return "错误：联网搜索超时（" + timeoutSec + "s）";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "错误：联网搜索被中断";
        } catch (Exception e) {
            return "错误：联网搜索请求失败: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }

        int status = response.statusCode();
        String raw = response.body() != null ? response.body() : "";
        if (status < 200 || status >= 300) {
            LogUtils.warn("[web_search] HTTP {} bodyPreview={}", status, preview(raw));
            return "错误：联网搜索失败 HTTP " + status + " " + preview(raw);
        }

        try {
            return objectMapper.writeValueAsString(toCompactResult(query, raw));
        } catch (Exception e) {
            return "错误：解析搜索结果失败: " + (e.getMessage() != null ? e.getMessage() : "unknown");
        }
    }

    private ObjectNode toCompactResult(String query, String raw) throws Exception {
        JsonNode root = objectMapper.readTree(raw);
        JsonNode data = root.has("data") && root.get("data").isObject() ? root.get("data") : root;
        JsonNode webPages = data.path("webPages");
        JsonNode values = webPages.path("value");
        ArrayNode results = objectMapper.createArrayNode();
        if (values.isArray()) {
            for (JsonNode item : values) {
                if (item == null || !item.isObject()) {
                    continue;
                }
                ObjectNode row = objectMapper.createObjectNode();
                putText(row, "title", firstText(item, "name", "title"));
                putText(row, "url", firstText(item, "url", "displayUrl"));
                putText(row, "snippet", firstText(item, "snippet", "description"));
                putText(row, "summary", firstText(item, "summary"));
                putText(row, "siteName", firstText(item, "siteName"));
                putText(row, "datePublished", firstText(item, "datePublished", "dateLastCrawled"));
                results.add(row);
            }
        }
        ObjectNode out = objectMapper.createObjectNode();
        out.put("query", query);
        out.set("results", results);
        out.put("result_count", results.size());
        return out;
    }

    private static void putText(ObjectNode row, String key, String value) {
        if (value != null && !value.isBlank()) {
            row.put(key, value.trim());
        }
    }

    private static String firstText(JsonNode node, String... keys) {
        if (node == null || keys == null) {
            return "";
        }
        for (String key : keys) {
            JsonNode v = node.get(key);
            if (v != null && v.isValueNode() && !v.isNull()) {
                String s = v.asText("");
                if (!s.isBlank()) {
                    return s;
                }
            }
        }
        return "";
    }

    private int parseCount(Object raw) {
        int def = Math.max(1, Math.min(50, Config.WEB_SEARCH_DEFAULT_COUNT));
        if (raw == null) {
            return def;
        }
        try {
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            if (v < 1) {
                return 1;
            }
            return Math.min(50, v);
        } catch (Exception e) {
            return def;
        }
    }

    private static boolean parseSummary(Object raw) {
        if (raw == null) {
            return true;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) {
            return true;
        }
        return !"false".equalsIgnoreCase(s) && !"0".equals(s) && !"no".equalsIgnoreCase(s);
    }

    private static String normalizeFreshness(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (ALLOWED_FRESHNESS.contains(lower)) {
            // API 文档使用 camelCase：noLimit / oneDay ...
            return switch (lower) {
                case "nolimit" -> "noLimit";
                case "oneday" -> "oneDay";
                case "oneweek" -> "oneWeek";
                case "onemonth" -> "oneMonth";
                case "oneyear" -> "oneYear";
                default -> trimmed;
            };
        }
        // 允许日期或区间原样透传
        return trimmed;
    }

    private static String preview(String text) {
        if (text == null) {
            return "";
        }
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() > 240 ? t.substring(0, 240) + "…" : t;
    }
}
