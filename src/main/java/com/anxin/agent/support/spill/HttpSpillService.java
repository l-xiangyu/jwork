package com.anxin.agent.support.spill;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * HTTP 大响应落盘 + 短引用生成。
 */
@Component
public class HttpSpillService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO_OFFSET = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    /** 短引用内 top_level_keys / array_hints 上限，防止畸形 JSON 撑爆 short-ref */
    private static final int PROBE_KEY_LIMIT = 48;
    private static final int PROBE_HINT_LIMIT = 24;

    private final WorkspacePathAdapter pathAdapter;
    private final ObjectMapper objectMapper;

    public HttpSpillService(WorkspacePathAdapter pathAdapter, ObjectMapper objectMapper) {
        this.pathAdapter = pathAdapter;
        this.objectMapper = objectMapper;
    }

    /**
     * 将超长响应写入工作区并返回短引用 JSON 文本。
     *
     * @param projectId   项目 ID
     * @param method      HTTP 方法
     * @param url         原始 URL（将脱敏）
     * @param httpStatus  状态码
     * @param contentType Content-Type，可空
     * @param body        完整响应正文
     * @return 短引用 JSON 字符串
     */
    public String spill(String projectId,
                        String method,
                        String url,
                        int httpStatus,
                        String contentType,
                        String body) throws Exception {
        String requestId = UUID.randomUUID().toString().replace("-", "");
        String bodyText = body != null ? body : "";
        byte[] bytes = bodyText.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > Config.HTTP_SPILL_MAX_BYTES) {
            throw new IllegalStateException(
                    "响应体超过上限 " + Config.HTTP_SPILL_MAX_BYTES + " 字节（实际 " + bytes.length + "），拒绝落盘");
        }

        OffsetDateTime now = OffsetDateTime.now(ZONE);
        OffsetDateTime expires = now.plusHours(Math.max(1, Config.HTTP_SPILL_TTL_HOURS));
        String urlRedacted = redactUrl(url);
        String sha256 = sha256Hex(bytes);
        String bodyPath = HttpSpillConstants.bodyPath(requestId);
        String metaPath = HttpSpillConstants.metaPath(requestId);

        ObjectNode meta = objectMapper.createObjectNode();
        meta.put("request_id", requestId);
        meta.put("method", method != null ? method : "");
        meta.put("url_redacted", urlRedacted);
        meta.put("http_status", httpStatus);
        meta.put("content_type", contentType != null ? contentType : "");
        meta.put("bytes", bytes.length);
        meta.put("sha256", sha256);
        meta.put("path", bodyPath);
        meta.put("created_at", ISO_OFFSET.format(now));
        meta.put("expires_at", ISO_OFFSET.format(expires));

        pathAdapter.writeText(projectId, bodyPath, bodyText);
        try {
            pathAdapter.writeText(projectId, metaPath, objectMapper.writeValueAsString(meta));
        } catch (Exception metaEx) {
            // meta 失败则回滚 body，避免 GC 扫不到的无主文件长期残留
            pathAdapter.purgeFileQuietly(projectId, bodyPath);
            throw metaEx;
        }

        ObjectNode shortRef = objectMapper.createObjectNode();
        shortRef.put("spilled", true);
        shortRef.put("request_id", requestId);
        shortRef.put("http_status", httpStatus);
        shortRef.put("content_type", contentType != null ? contentType : "");
        shortRef.put("method", method != null ? method : "");
        shortRef.put("url_redacted", urlRedacted);
        shortRef.put("bytes", bytes.length);
        shortRef.put("sha256", sha256);
        shortRef.put("path", bodyPath);
        shortRef.put("meta_path", metaPath);
        shortRef.put("expires_at", ISO_OFFSET.format(expires));
        shortRef.set("json", probeJson(bodyText, contentType));
        shortRef.put("hint", HttpSpillConstants.HINT);

        LogUtils.info("[http_spill] spilled projectId={} requestId={} bytes={} status={} path={}",
                projectId, requestId, bytes.length, httpStatus, bodyPath);
        return objectMapper.writeValueAsString(shortRef);
    }

    /**
     * 轻量 JSON 结构探测（不塞业务正文）。
     */
    ObjectNode probeJson(String body, String contentType) {
        ObjectNode json = objectMapper.createObjectNode();
        boolean looksJson = contentType != null
                && contentType.toLowerCase(Locale.ROOT).contains("json");
        String trimmed = body != null ? body.trim() : "";
        if (!looksJson && !(trimmed.startsWith("{") || trimmed.startsWith("["))) {
            json.put("probable", false);
            json.putNull("root_array_length");
            json.set("top_level_keys", objectMapper.createArrayNode());
            json.set("array_hints", objectMapper.createArrayNode());
            return json;
        }
        try {
            JsonNode root = objectMapper.readTree(trimmed);
            json.put("probable", true);
            ArrayNode keys = objectMapper.createArrayNode();
            ArrayNode hints = objectMapper.createArrayNode();
            if (root != null && root.isArray()) {
                json.put("root_array_length", root.size());
                json.set("top_level_keys", keys);
                ObjectNode hint = objectMapper.createObjectNode();
                hint.put("path", "$");
                hint.put("length", root.size());
                hints.add(hint);
                json.set("array_hints", hints);
                return json;
            }
            json.putNull("root_array_length");
            if (root != null && root.isObject()) {
                Iterator<String> it = root.propertyNames().iterator();
                List<String> keyList = new ArrayList<>();
                while (it.hasNext() && keyList.size() < PROBE_KEY_LIMIT) {
                    String k = it.next();
                    keys.add(k);
                    keyList.add(k);
                }
                for (String k : keyList) {
                    if (hints.size() >= PROBE_HINT_LIMIT) {
                        break;
                    }
                    JsonNode child = root.get(k);
                    if (child != null && child.isArray()) {
                        ObjectNode hint = objectMapper.createObjectNode();
                        hint.put("path", k);
                        hint.put("length", child.size());
                        hints.add(hint);
                    } else if (child != null && child.isObject()) {
                        // 浅层再下一层数组：data.list
                        Iterator<Map.Entry<String, JsonNode>> fields = child.properties().iterator();
                        while (fields.hasNext() && hints.size() < PROBE_HINT_LIMIT) {
                            Map.Entry<String, JsonNode> e = fields.next();
                            if (e.getValue() != null && e.getValue().isArray()) {
                                ObjectNode hint = objectMapper.createObjectNode();
                                hint.put("path", k + "." + e.getKey());
                                hint.put("length", e.getValue().size());
                                hints.add(hint);
                            }
                        }
                    }
                }
            }
            json.set("top_level_keys", keys);
            json.set("array_hints", hints);
            return json;
        } catch (Exception e) {
            json.put("probable", false);
            json.putNull("root_array_length");
            json.set("top_level_keys", objectMapper.createArrayNode());
            json.set("array_hints", objectMapper.createArrayNode());
            return json;
        }
    }

    /**
     * URL 脱敏：去掉 query/fragment，避免 token 进短引用/日志。
     */
    public static String redactUrl(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        try {
            URI uri = URI.create(url.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return truncate(url, 200);
            }
            StringBuilder sb = new StringBuilder();
            sb.append(scheme.toLowerCase(Locale.ROOT)).append("://").append(host);
            if (uri.getPort() > 0) {
                sb.append(':').append(uri.getPort());
            }
            String path = uri.getRawPath();
            if (path != null && !path.isEmpty()) {
                sb.append(path);
            }
            if (uri.getRawQuery() != null && !uri.getRawQuery().isEmpty()) {
                sb.append("?…");
            }
            return sb.toString();
        } catch (Exception e) {
            return truncate(url, 200);
        }
    }

    private static String truncate(String s, int max) {
        if (s.length() <= max) {
            return s;
        }
        return s.substring(0, max) + "…";
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(bytes);
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 供测试：构建短引用结构探测节点。
     */
    public Map<String, Object> probeJsonAsMap(String body, String contentType) {
        ObjectNode node = probeJson(body, contentType);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("probable", node.path("probable").asBoolean());
        return map;
    }
}
