package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * upload_file：标准 multipart/form-data 上传（工作区文件 → 任意 URL）。
 * <p>
 * 一次调用一次 HTTP；{@code paths} 可多文件同请求。URL / Token / 表单字段均由调用方传入，不写死业务地址。
 */
@Component
public class UploadFileTool implements AgentTool {

    private static final String DEFAULT_FILE_FIELD = "file";
    /** 本工具自负响应体积：超长截断并标注，不向引擎/Registry 甩锅。 */
    private static final int RESPONSE_TRUNCATE = 8000;

    private final WorkspacePathAdapter pathAdapter;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    /**
     * @param pathAdapter  工作区路径适配（读字节）
     * @param objectMapper JSON（headers/fields 字符串对象归一）
     */
    public UploadFileTool(WorkspacePathAdapter pathAdapter, ObjectMapper objectMapper) {
        this.pathAdapter = pathAdapter;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "upload_file";
    }

    @Override
    public String description() {
        return "以标准 multipart/form-data POST 上传工作区文件到指定 url。"
                + "支持 paths 多文件同一请求；file_field 为文件表单字段名（默认 file）；"
                + "fields/headers 可为对象或 JSON 对象字符串；headers 可带 Authorization。"
                + "不要手动设置 Content-Type（工具自动带 boundary）。"
                + "JSON 类接口请用 http_request，不要用本工具。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"url":{"type":"string","description":"完整上传 URL"},"paths":{"type":"array","items":{"type":"string"},"description":"工作区相对路径，可多个"},"path":{"type":"string","description":"单文件相对路径（与 paths 二选一）"},"file_field":{"type":"string","description":"文件表单字段名，默认 file"},"fields":{"description":"其它文本表单字段：对象或 JSON 对象字符串"},"headers":{"description":"额外请求头：对象或 JSON 对象字符串，如 Authorization；勿设 Content-Type"},"filename":{"type":"string","description":"仅单文件时可选，覆盖上传文件名"},"timeout_seconds":{"type":"integer","description":"本请求超时秒数，默认见配置"}},"required":["url"]}
                """;
    }

    /**
     * 组装 multipart 并 POST；返回 HTTP 状态码与响应体。
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        ToolArgs.requireProject(ctx);
        String url = ToolArgs.str(args, "url");
        if (url.isEmpty()) {
            return "错误：url 不能为空";
        }
        List<String> paths = resolvePaths(args);
        if (paths.isEmpty()) {
            return "错误：请提供 paths[] 或 path";
        }
        int maxCount = Config.UPLOAD_FILE_TOOL_MAX_COUNT;
        if (maxCount > 0 && paths.size() > maxCount) {
            return "错误：单次最多上传 " + maxCount + " 个文件，当前 " + paths.size();
        }

        String fileField = ToolArgs.str(args, "file_field");
        if (fileField.isEmpty()) {
            fileField = DEFAULT_FILE_FIELD;
        }
        String overrideFilename = ToolArgs.str(args, "filename");
        if (!overrideFilename.isEmpty() && paths.size() > 1) {
            return "错误：多文件时不能指定 filename，请省略以使用各文件原名";
        }

        List<FilePart> fileParts = new ArrayList<>(paths.size());
        long maxBytes = Config.UPLOAD_FILE_TOOL_MAX_BYTES;
        for (String rel : paths) {
            WorkspacePathAdapter.FileBytes fb = pathAdapter.readBytes(ctx.getProjectId(), rel);
            if (maxBytes > 0 && fb.bytes.length > maxBytes) {
                return "错误：文件过大 path=" + rel + " size=" + fb.bytes.length
                        + " 上限=" + maxBytes + " 字节";
            }
            String uploadName = (!overrideFilename.isEmpty() && paths.size() == 1)
                    ? overrideFilename
                    : fb.name;
            fileParts.add(new FilePart(fileField, uploadName, fb.bytes));
        }

        List<TextPart> textParts;
        try {
            textParts = parseTextFields(args == null ? null : args.get("fields"));
        } catch (IllegalArgumentException e) {
            return "错误：" + e.getMessage();
        }
        String boundary = "----jaiUpload" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = buildMultipartBody(boundary, textParts, fileParts);

        int timeoutSec = parseTimeoutSeconds(args);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));

        try {
            applyHeaders(builder, args == null ? null : args.get("headers"));
        } catch (IllegalArgumentException e) {
            return "错误：" + e.getMessage();
        }

        LogUtils.info("[upload_file] POST url={} files={} field={} bodyBytes={}",
                url, fileParts.size(), fileField, body.length);
        HttpResponse<String> resp = httpClient.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String respBody = resp.body() != null ? resp.body() : "";
        int originalLen = respBody.length();
        if (originalLen > RESPONSE_TRUNCATE) {
            respBody = respBody.substring(0, RESPONSE_TRUNCATE)
                    + "\n…(truncated, original " + originalLen + " chars)";
        }
        return "HTTP " + resp.statusCode() + "\n" + respBody;
    }

    static List<String> resolvePaths(Map<String, Object> args) {
        List<String> fromArr = ToolArgs.strList(args == null ? null : args.get("paths"));
        if (!fromArr.isEmpty()) {
            return fromArr;
        }
        String one = ToolArgs.str(args, "path");
        if (!one.isEmpty()) {
            return List.of(one);
        }
        return List.of();
    }

    private List<TextPart> parseTextFields(Object raw) {
        Map<String, Object> map = ToolArgs.asObjectMap(raw, objectMapper, "fields");
        if (map == null || map.isEmpty()) {
            return List.of();
        }
        List<TextPart> out = new ArrayList<>();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                continue;
            }
            String name = String.valueOf(e.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            out.add(new TextPart(name, String.valueOf(e.getValue())));
        }
        return out;
    }

    private void applyHeaders(HttpRequest.Builder builder, Object headersObj) {
        Map<String, Object> map = ToolArgs.asObjectMap(headersObj, objectMapper, "headers");
        if (map == null || map.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                continue;
            }
            String name = String.valueOf(e.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            // 必须由本工具设置带 boundary 的 Content-Type
            if ("content-type".equalsIgnoreCase(name)) {
                continue;
            }
            builder.header(name, String.valueOf(e.getValue()));
        }
    }

    private static int parseTimeoutSeconds(Map<String, Object> args) {
        int def = Config.UPLOAD_FILE_TOOL_TIMEOUT_SECONDS;
        if (def <= 0) {
            def = 120;
        }
        if (args == null || args.get("timeout_seconds") == null) {
            return def;
        }
        Object raw = args.get("timeout_seconds");
        try {
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            if (v <= 0) {
                return def;
            }
            return Math.min(v, 600);
        } catch (Exception e) {
            return def;
        }
    }

    /**
     * 组装 multipart body（CRLF 分隔，二进制文件 part）。
     */
    static byte[] buildMultipartBody(String boundary, List<TextPart> textParts, List<FilePart> fileParts)
            throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] crlf = "\r\n".getBytes(StandardCharsets.UTF_8);
        byte[] sep = ("--" + boundary).getBytes(StandardCharsets.UTF_8);

        for (TextPart t : textParts) {
            out.write(sep);
            out.write(crlf);
            out.write(("Content-Disposition: form-data; name=\"" + escapeQuoted(t.name) + "\"")
                    .getBytes(StandardCharsets.UTF_8));
            out.write(crlf);
            out.write(crlf);
            out.write(t.value.getBytes(StandardCharsets.UTF_8));
            out.write(crlf);
        }
        for (FilePart f : fileParts) {
            out.write(sep);
            out.write(crlf);
            String disposition = "Content-Disposition: form-data; name=\"" + escapeQuoted(f.field)
                    + "\"; filename=\"" + escapeQuoted(f.filename) + "\"; filename*=UTF-8''"
                    + percentEncode(f.filename);
            out.write(disposition.getBytes(StandardCharsets.UTF_8));
            out.write(crlf);
            out.write("Content-Type: application/octet-stream".getBytes(StandardCharsets.UTF_8));
            out.write(crlf);
            out.write(crlf);
            out.write(f.bytes);
            out.write(crlf);
        }
        out.write(("--" + boundary + "--").getBytes(StandardCharsets.UTF_8));
        out.write(crlf);
        return out.toByteArray();
    }

    private static String escapeQuoted(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String percentEncode(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static final class TextPart {
        final String name;
        final String value;

        TextPart(String name, String value) {
            this.name = name;
            this.value = value != null ? value : "";
        }
    }

    static final class FilePart {
        final String field;
        final String filename;
        final byte[] bytes;

        FilePart(String field, String filename, byte[] bytes) {
            this.field = field;
            this.filename = filename != null ? filename : "file";
            this.bytes = bytes != null ? bytes : new byte[0];
        }
    }
}
