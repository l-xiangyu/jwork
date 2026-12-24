package com.anxin.agent.tool.impl;

import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.agent.support.spill.HttpSpillService;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * http_request：Agent 通用 HTTP 客户端（JSON / REST）。
 * <p>
 * <b>职责</b>：Skill / 模型通过本工具调用外部业务接口（查字典、保存表单、删除等）。
 * URL、Token、路径均由调用方传入，工具内不写死业务地址。
 * <p>
 * <b>边界</b>：仅处理常规 HTTP 文本/JSON；multipart 文件上传请用 {@link UploadFileTool}。
 * <p>
 * <b>安全与行为</b>：
 * <ul>
 *   <li>仅允许 {@code http}/{@code https}</li>
 *   <li>不跟随重定向（{@link HttpClient.Redirect#NEVER}），降低 SSRF 经 302 跳入内网的风险</li>
 *   <li>不限制目标主机（由部署侧网络策略约束）</li>
 *   <li>响应体超过阈值时落盘并回短引用，避免撑爆模型上下文且不截断丢源</li>
 * </ul>
 */
@Component
public class HttpRequestTool implements AgentTool {

    /** schema 允许的参数名（其它键一律拒绝，避免模型用 data 等静默空发） */
    private static final Set<String> ALLOWED_ARG_KEYS = Set.of(
            "method", "url", "headers", "body", "query", "timeout_seconds");

    /** 允许的 HTTP 方法（REST 常规集合） */
    private static final Set<String> ALLOWED_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");

    /** 有 body 且调用方未指定 Content-Type 时的默认值 */
    private static final String DEFAULT_JSON_CONTENT_TYPE = "application/json; charset=utf-8";

    /** 单次请求超时上限（秒），防止模型传入过大 timeout_seconds */
    private static final int MAX_TIMEOUT_SECONDS = 600;

    /** 将 Map/List 等 object body 序列化为合法 JSON（禁止用 Object#toString） */
    private final ObjectMapper objectMapper;

    /** 复用连接；连接超时与重定向策略见构造器 */
    private final HttpClient httpClient;

    private final HttpSpillService httpSpillService;

    /**
     * @param objectMapper     Spring 注入的 JSON 序列化器
     * @param httpSpillService 大响应落盘
     */
    public HttpRequestTool(ObjectMapper objectMapper, HttpSpillService httpSpillService) {
        this.objectMapper = objectMapper;
        this.httpSpillService = httpSpillService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, Config.HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS)))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public String name() {
        return "http_request";
    }

    @Override
    public String description() {
        return "发起 HTTP 请求（GET/POST/PUT/PATCH/DELETE）。"
                + "用于调用外部 JSON/REST 接口；multipart 文件上传请用 upload_file。"
                + "参数仅允许：method、url、headers、body、query、timeout_seconds（其它键会报错）。"
                + "url 须为完整 http(s) 地址。"
                + "headers/query：对象或 JSON 对象字符串均可。"
                + "body：要发送的请求体（JSON 对象或 JSON 字符串）；不要用 data 等其它名字。"
                + "timeout_seconds 可选。默认不跟随重定向。"
                + "响应体过长时会落盘到 jai_spill 并返回短引用，请用 query_json_file 再取字段。";
    }

    /**
     * Function Calling 参数 JSON Schema（仅 url 必填；method 缺省按 GET）。
     */
    @Override
    public String parametersJson() {
        return """
                {"type":"object","additionalProperties":false,"properties":{"method":{"type":"string","description":"GET/POST/PUT/PATCH/DELETE，默认 GET"},"url":{"type":"string","description":"完整 http(s) URL"},"headers":{"description":"请求头：对象或 JSON 对象字符串，如 Authorization、Content-Type"},"body":{"description":"要发送的请求体（非响应）：JSON 对象或 JSON 字符串；GET 忽略；勿使用 data 等别名"},"query":{"description":"查询参数：对象或 JSON 对象字符串，拼接到 url"},"timeout_seconds":{"type":"integer","description":"本请求超时秒数，默认见配置"}},"required":["url"]}
                """;
    }

    /**
     * 执行一次 HTTP 调用。
     * <p>
     * 返回约定：成功为 {@code HTTP {status}\n{body}}；参数/网络失败返回以「错误：」开头的可读说明，
     * 尽量不把堆栈抛给模型（超时、中断、连接失败在本方法内吞掉并转成字符串）。
     *
     * @param args 模型传入的参数 Map（method/url/headers/body/query/timeout_seconds）
     * @param ctx  引擎上下文（本工具不依赖工作区，可为 null）
     * @return 状态码 + 响应体，或可读错误说明
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        String unknown = ToolArgs.rejectUnknownKeys(args, ALLOWED_ARG_KEYS, "http_request");
        if (unknown != null) {
            return unknown;
        }

        // ── 1) method：缺省 GET，统一大写后做白名单校验 ──
        String method = ToolArgs.str(args, "method");
        if (method.isEmpty()) {
            method = "GET";
        }
        method = method.toUpperCase(Locale.ROOT);
        if (!ALLOWED_METHODS.contains(method)) {
            return "错误：method 仅支持 GET/POST/PUT/PATCH/DELETE，当前=" + method;
        }

        // ── 2) url + 可选 query 拼接 ──
        String rawUrl = ToolArgs.str(args, "url");
        if (rawUrl.isEmpty()) {
            return "错误：url 不能为空";
        }

        String finalUrl;
        try {
            // query 对象或 JSON 对象字符串 → Map 后安全 URL 编码追加
            finalUrl = appendQuery(rawUrl, coerceObjectMap(args == null ? null : args.get("query"), "query"));
        } catch (IllegalArgumentException e) {
            return "错误：" + e.getMessage();
        }

        URI uri;
        try {
            uri = URI.create(finalUrl);
        } catch (Exception e) {
            return "错误：url 非法：" + e.getMessage();
        }
        // 协议与 host 校验：拦住 file:/、无 scheme、相对路径等
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return "错误：仅支持 http/https，当前 scheme=" + (scheme.isEmpty() ? "(空)" : scheme);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            return "错误：url 缺少 host";
        }

        // ── 3) body：string 原样；object/array → JSON；GET 强制无 body ──
        String bodyText;
        try {
            bodyText = serializeBody(args == null ? null : args.get("body"));
        } catch (Exception e) {
            return "错误：body 序列化失败：" + e.getMessage();
        }
        boolean hasBody = bodyText != null;
        if ("GET".equals(method) && hasBody) {
            // 多数服务端忽略 GET body，且易误用；直接丢弃，不发 BodyPublisher
            bodyText = null;
            hasBody = false;
        }

        // ── 4) headers：对象或 JSON 对象字符串均可；规范化后去重 ──
        Object rawHeadersArg = args == null ? null : args.get("headers");
        Map<String, String> headers;
        try {
            headers = normalizeHeaders(rawHeadersArg);
        } catch (IllegalArgumentException e) {
            return "错误：" + e.getMessage();
        }
        // 大小写不敏感检测，避免再追加第二个 Content-Type
        boolean callerSetContentType = headers.keySet().stream()
                .anyMatch("content-type"::equalsIgnoreCase);

        // ── 5) 组装 HttpRequest ──
        int timeoutSec = parseTimeoutSeconds(args);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(timeoutSec)); // 等待响应超时（含读 body）

        for (Map.Entry<String, String> e : headers.entrySet()) {
            builder.header(e.getKey(), e.getValue());
        }

        HttpRequest.BodyPublisher publisher;
        if (hasBody) {
            publisher = HttpRequest.BodyPublishers.ofString(bodyText, StandardCharsets.UTF_8);
            if (!callerSetContentType) {
                // 调用方未声明时补默认 JSON Content-Type（仅追加一次）
                builder.header("Content-Type", DEFAULT_JSON_CONTENT_TYPE);
            }
        } else {
            publisher = HttpRequest.BodyPublishers.noBody();
        }

        // DELETE/PATCH 走 method(...) 以便可选带 body；GET 永不带 body
        switch (method) {
            case "GET" -> builder.GET();
            case "POST" -> builder.POST(publisher);
            case "PUT" -> builder.PUT(publisher);
            case "DELETE" -> builder.method("DELETE", publisher);
            case "PATCH" -> builder.method("PATCH", publisher);
            default -> {
                return "错误：不支持的 method=" + method;
            }
        }

        // 调试鉴权/401：打出实际发出的请求形态（Authorization 脱敏，保留前后缀与长度）
        LogUtils.info("[http_request] request method={} url={} timeout={}s bodyBytes={} bodyPreview={} rawHeadersType={} rawHeadersPreview={} normalizedHeaders={}",
                method,
                finalUrl,
                timeoutSec,
                hasBody ? bodyText.getBytes(StandardCharsets.UTF_8).length : 0,
                previewForLog(bodyText, 300),
                rawHeadersArg == null ? "null" : rawHeadersArg.getClass().getName(),
                previewRawHeadersArgForLog(rawHeadersArg),
                formatHeadersForLog(headers));

        // ── 6) 发送；将常见异常转成模型可读错误串 ──
        HttpResponse<String> resp;
        try {
            resp = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            return "错误：请求超时（" + timeoutSec + "s）：" + method + " " + finalUrl;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 恢复中断标志，供上层协作取消
            return "错误：请求被中断：" + method + " " + finalUrl;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            return "错误：请求失败：" + msg;
        }

        // ── 7) 小响应直接回；大响应落盘短引用 ──
        String respBody = resp.body() != null ? resp.body() : "";
        String contentType = resp.headers().firstValue("content-type").orElse("");
        int threshold = Config.HTTP_SPILL_THRESHOLD_CHARS;
        LogUtils.info("[http_request] response method={} url={} -> HTTP {} chars={} bodyPreview={}",
                method, finalUrl, resp.statusCode(), respBody.length(), previewForLog(respBody, 400));
        if (respBody.contains("认证失败") || respBody.contains("\"code\":401") || resp.statusCode() == 401) {
            LogUtils.warn("[http_request] auth-suspect HTTP {} url={} normalizedHeaders={} bodyPreview={}",
                    resp.statusCode(), finalUrl, formatHeadersForLog(headers), previewForLog(respBody, 400));
        }
        if (threshold > 0 && respBody.length() > threshold) {
            byte[] utf8 = respBody.getBytes(StandardCharsets.UTF_8);
            if (utf8.length > Config.HTTP_SPILL_MAX_BYTES) {
                return "错误：响应体超过上限 " + Config.HTTP_SPILL_MAX_BYTES
                        + " 字节（实际 " + utf8.length + "），拒绝落盘与回灌。url="
                        + HttpSpillService.redactUrl(finalUrl);
            }
            String projectId = ctx != null ? ctx.getProjectId() : null;
            if (projectId == null || projectId.isBlank()) {
                return "错误：响应体超长（" + respBody.length() + " 字符），且缺少 projectId，无法落盘。"
                        + "请在项目对话中调用 http_request。";
            }
            try {
                return httpSpillService.spill(
                        projectId, method, finalUrl, resp.statusCode(), contentType, respBody);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                LogUtils.warn("[http_request] spill 失败: {}", msg);
                return "错误：响应体超长且落盘失败：" + msg;
            }
        }
        return "HTTP " + resp.statusCode() + "\n" + respBody;
    }

    /**
     * 将已归一的 query Map 安全拼接到 url。
     * <ul>
     *   <li>键值均做 UTF-8 百分号编码；空格用 {@code %20}（不用 {@code +}）</li>
     *   <li>url 已有 {@code ?} 则用 {@code &} 追加</li>
     *   <li>若存在 {@code #fragment}，参数插在 fragment 之前</li>
     * </ul>
     *
     * @param url      原始完整 URL
     * @param queryMap 已归一的 query；null/空则原样返回
     * @return 拼接后的 URL
     */
    static String appendQuery(String url, Map<String, Object> queryMap) {
        if (queryMap == null || queryMap.isEmpty()) {
            return url;
        }
        StringBuilder qs = new StringBuilder();
        for (Map.Entry<String, Object> e : queryMap.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                continue;
            }
            String name = String.valueOf(e.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            if (!qs.isEmpty()) {
                qs.append('&');
            }
            // URLEncoder 默认空格→+，对 query path 更通用的是 %20
            qs.append(URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"));
            qs.append('=');
            qs.append(URLEncoder.encode(String.valueOf(e.getValue()), StandardCharsets.UTF_8).replace("+", "%20"));
        }
        if (qs.isEmpty()) {
            return url;
        }
        // 把 query 插到 #fragment 前，避免破坏锚点
        int hash = url.indexOf('#');
        String base = hash >= 0 ? url.substring(0, hash) : url;
        String frag = hash >= 0 ? url.substring(hash) : "";
        char sep = base.contains("?") ? '&' : '?';
        return base + sep + qs + frag;
    }

    /**
     * 将模型传入的 body 转为请求体字符串。
     * <p>
     * 关键：Function Calling 常把 JSON 解析成 Map/List；若直接 {@code String.valueOf(map)}
     * 会得到 Java toString（如 {@code {a=b}}），不是合法 JSON，外部接口会静默失败。
     *
     * @param raw null 表示无 body；String 原样发送；Number/Boolean 文本化；其它走 Jackson
     * @return 请求体文本；{@code null} 表示不发送 body
     */
    String serializeBody(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof String s) {
            return s; // 已是 JSON 字符串或纯文本，原样发
        }
        if (raw instanceof Number || raw instanceof Boolean) {
            return String.valueOf(raw);
        }
        // Map / List / POJO → 标准 JSON
        return objectMapper.writeValueAsString(raw);
    }

    /**
     * 规范化 headers：接受 Map 或 JSON 对象字符串（经 {@link ToolArgs#asObjectMap}）。
     * <ul>
     *   <li>跳过空键 / null 值</li>
     *   <li>同名头大小写不敏感合并，保留最后一次的值与首次出现的键名写法</li>
     * </ul>
     */
    Map<String, String> normalizeHeaders(Object headersObj) {
        Map<String, Object> map = coerceObjectMap(headersObj, "headers");
        Map<String, String> out = new LinkedHashMap<>();
        if (map == null || map.isEmpty()) {
            return out;
        }
        // lower → 当前 out 中使用的真实键名，用于去重替换
        Map<String, String> lowerToKey = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                continue;
            }
            String name = String.valueOf(e.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            String existingKey = lowerToKey.get(lower);
            if (existingKey != null) {
                out.remove(existingKey); // 去掉旧键，避免重复 Content-Type 等
            }
            lowerToKey.put(lower, name);
            out.put(name, String.valueOf(e.getValue()));
        }
        return out;
    }

    /**
     * headers / query 等对象参数的通用归一（委托 {@link ToolArgs#asObjectMap}）。
     */
    Map<String, Object> coerceObjectMap(Object raw, String paramName) {
        return ToolArgs.asObjectMap(raw, objectMapper, paramName);
    }

    /**
     * 日志用：截断预览，去掉换行便于单行检索。
     */
    static String previewForLog(String text, int maxChars) {
        if (text == null) {
            return "null";
        }
        String oneLine = text.replace('\n', ' ').replace('\r', ' ');
        if (oneLine.length() <= maxChars) {
            return oneLine;
        }
        return oneLine.substring(0, Math.max(0, maxChars)) + "...(len=" + text.length() + ")";
    }

    /**
     * 原始 headers 入参预览（Map 走脱敏；String 也尽量脱敏 Bearer）。
     */
    static String previewRawHeadersArgForLog(Object rawHeadersArg) {
        if (rawHeadersArg == null) {
            return "null";
        }
        if (rawHeadersArg instanceof Map<?, ?> map) {
            Map<String, String> tmp = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() == null) {
                    continue;
                }
                tmp.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue()));
            }
            return formatHeadersForLog(tmp);
        }
        String s = String.valueOf(rawHeadersArg);
        // 粗脱敏：Bearer 后长 token
        s = s.replaceAll("(?i)(Bearer\\s+)[A-Za-z0-9._\\-]{20,}", "$1***");
        return previewForLog(s, 400);
    }

    /**
     * 日志用：输出规范化后的请求头；Authorization / token 类做脱敏。
     */
    static String formatHeadersForLog(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            String name = e.getKey();
            String value = e.getValue() == null ? "" : e.getValue();
            String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
            if (lower.contains("authorization") || lower.contains("token") || lower.contains("api-key")
                    || lower.contains("apikey") || lower.contains("secret")) {
                sb.append(name).append('=').append(redactSecretForLog(value));
            } else {
                sb.append(name).append('=').append(previewForLog(value, 120));
            }
        }
        sb.append('}');
        return sb.toString();
    }

    /**
     * 脱敏密钥：保留 Bearer 前缀与首尾若干字符 + 总长度，便于对照是否传对。
     */
    static String redactSecretForLog(String value) {
        if (value == null) {
            return "null";
        }
        String v = value.trim();
        String prefix = "";
        String token = v;
        if (v.regionMatches(true, 0, "Bearer ", 0, 7)) {
            prefix = v.substring(0, 7);
            token = v.substring(7).trim();
        }
        if (token.isEmpty()) {
            return prefix + "(empty) rawLen=" + value.length();
        }
        if (token.length() <= 16) {
            return prefix + "*** len=" + token.length() + " rawLen=" + value.length();
        }
        return prefix + token.substring(0, 12) + "..." + token.substring(token.length() - 8)
                + " tokenLen=" + token.length() + " rawLen=" + value.length();
    }

    /**
     * 解析本请求超时秒数：优先 {@code timeout_seconds}，否则用配置默认值；均封顶 {@link #MAX_TIMEOUT_SECONDS}。
     */
    private static int parseTimeoutSeconds(Map<String, Object> args) {
        int def = Config.HTTP_REQUEST_TOOL_TIMEOUT_SECONDS;
        if (def <= 0) {
            def = 60;
        }
        if (args == null || args.get("timeout_seconds") == null) {
            return Math.min(def, MAX_TIMEOUT_SECONDS);
        }
        Object raw = args.get("timeout_seconds");
        try {
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            if (v <= 0) {
                return Math.min(def, MAX_TIMEOUT_SECONDS);
            }
            return Math.min(v, MAX_TIMEOUT_SECONDS);
        } catch (Exception e) {
            // 非法数字：回退默认，不让一次脏参数打崩工具
            return Math.min(def, MAX_TIMEOUT_SECONDS);
        }
    }
}
