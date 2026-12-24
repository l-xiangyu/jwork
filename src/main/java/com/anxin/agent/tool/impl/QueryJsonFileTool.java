package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * query_json_file：对工作区 JSON 做字段/路径投影后回模型。
 * <p>
 * 超限不硬截断破坏 JSON，而是返回结构化错误；路径支持 {@code data.list[0].id} 与数字段下标。
 */
@Component
public class QueryJsonFileTool implements AgentTool {

    private static final Pattern SEGMENT =
            Pattern.compile("^(\\d+)$|^([^\\[\\]]+)?((?:\\[\\d+])*)$");

    private final WorkspacePathAdapter pathAdapter;
    private final ObjectMapper objectMapper;

    public QueryJsonFileTool(WorkspacePathAdapter pathAdapter, ObjectMapper objectMapper) {
        this.pathAdapter = pathAdapter;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "query_json_file";
    }

    @Override
    public String description() {
        return "从工作区 JSON 文件按字段或 json_path 抽取子集并返回。"
                + "用于落盘短引用后再取；不要用 read_file 整文件硬读大 JSON。"
                + "参数 path 必填；fields（字符串数组）与 json_path（单路径）至少其一；"
                + "路径支持点分键与数组下标，如 data.list[0].id 或 data.list.0.id；"
                + "数组可用 offset/limit 分页；超限返回结构化错误（不破坏 JSON 语法）。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"path":{"type":"string","description":"项目内相对路径，如 jai_spill/http/xxx.body"},"fields":{"type":"array","items":{"type":"string"},"description":"点分路径列表，如 data.list、dealName、data.list[0].id"},"json_path":{"type":"string","description":"单个点分路径；与 fields 二选一（fields 优先）"},"offset":{"type":"integer","description":"当投影结果为数组时的起始下标，默认 0"},"limit":{"type":"integer","description":"当投影结果为数组时最多返回条数；缺省不切分（仍受字符上限约束）"}},"required":["path"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        ToolArgs.requireProject(ctx);
        String path = ToolArgs.str(args, "path");
        if (path.isEmpty()) {
            return "错误：path 不能为空";
        }
        List<String> fields = ToolArgs.strList(args == null ? null : args.get("fields"));
        // 模型有时把 fields 传成 JSON 数组字符串，如 "[\"a\",\"b\"]"
        if (fields.size() == 1) {
            String only = fields.get(0);
            if (only.startsWith("[") && only.endsWith("]")) {
                try {
                    JsonNode arr = objectMapper.readTree(only);
                    if (arr != null && arr.isArray()) {
                        fields = new ArrayList<>();
                        for (JsonNode n : arr) {
                            if (n != null && !n.isNull()) {
                                String s = n.asString("").trim();
                                if (!s.isEmpty()) {
                                    fields.add(s);
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // 保持原 fields
                }
            }
        }
        String jsonPath = ToolArgs.str(args, "json_path");
        if (fields.isEmpty() && jsonPath.isEmpty()) {
            return "错误：请提供 fields 或 json_path";
        }

        String text = pathAdapter.readText(ctx.getProjectId(), path);
        JsonNode root;
        try {
            root = objectMapper.readTree(text);
        } catch (Exception e) {
            return "错误：文件不是合法 JSON：" + e.getMessage();
        }
        if (root == null || root.isNull()) {
            return "错误：JSON 根节点为空";
        }

        int offset = parseNonNegative(args, "offset", 0);
        Integer limit = parsePositiveOrNull(args, "limit");

        JsonNode projected;
        if (!fields.isEmpty()) {
            ObjectNode obj = objectMapper.createObjectNode();
            for (String field : fields) {
                JsonNode n = navigate(root, field);
                if (n == null || n.isMissingNode()) {
                    obj.putNull(field);
                } else {
                    obj.set(field, maybeSliceArray(n, offset, limit));
                }
            }
            projected = obj;
        } else {
            JsonNode n = navigate(root, jsonPath);
            if (n == null || n.isMissingNode()) {
                return "错误：路径不存在：" + jsonPath;
            }
            projected = maybeSliceArray(n, offset, limit);
        }

        String out = objectMapper.writeValueAsString(projected);
        int maxChars = Config.QUERY_JSON_FILE_MAX_CHARS;
        if (maxChars > 0 && out.length() > maxChars) {
            ObjectNode err = objectMapper.createObjectNode();
            err.put("error", "result_too_large");
            err.put("chars", out.length());
            err.put("max_chars", maxChars);
            err.put("hint", "缩小 json_path/fields，或对数组使用 offset/limit 分页后再取；勿期望截断半截 JSON。");
            if (!fields.isEmpty()) {
                ArrayNode tried = objectMapper.createArrayNode();
                fields.forEach(tried::add);
                err.set("fields", tried);
            } else {
                err.put("json_path", jsonPath);
            }
            return objectMapper.writeValueAsString(err);
        }
        return out;
    }

    private JsonNode maybeSliceArray(JsonNode node, int offset, Integer limit) {
        if (node == null || !node.isArray()) {
            return node;
        }
        if (offset <= 0 && (limit == null || limit <= 0)) {
            return node;
        }
        int size = node.size();
        int from = Math.min(Math.max(0, offset), size);
        int to = limit == null || limit <= 0 ? size : Math.min(size, from + limit);
        ArrayNode sliced = objectMapper.createArrayNode();
        for (int i = from; i < to; i++) {
            sliced.add(node.get(i));
        }
        return sliced;
    }

    /**
     * 点分路径导航；支持 {@code a.b[0].c}、{@code a.b.0.c}；空路径或 {@code $} 返回 root。
     * 纯数字段优先按数组下标解释（故 {@code list.0} 取下标而非键名 {@code "0"}）。
     */
    public static JsonNode navigate(JsonNode root, String dottedPath) {
        if (dottedPath == null || dottedPath.isBlank() || "$".equals(dottedPath.trim())) {
            return root;
        }
        JsonNode cur = root;
        for (String rawPart : dottedPath.trim().split("\\.")) {
            if (rawPart.isEmpty()) {
                continue;
            }
            if (cur == null || cur.isMissingNode() || cur.isNull()) {
                return null;
            }
            Matcher m = SEGMENT.matcher(rawPart);
            if (!m.matches()) {
                return null;
            }
            String digitOnly = m.group(1);
            if (digitOnly != null) {
                cur = indexArray(cur, Integer.parseInt(digitOnly));
                continue;
            }
            String key = m.group(2);
            String brackets = m.group(3);
            if (key != null && !key.isEmpty()) {
                if (cur.isArray()) {
                    return null;
                }
                cur = cur.get(key);
            }
            if (brackets != null && !brackets.isEmpty()) {
                int pos = 0;
                while (pos < brackets.length()) {
                    int open = brackets.indexOf('[', pos);
                    int close = brackets.indexOf(']', open);
                    if (open < 0 || close < 0) {
                        break;
                    }
                    int idx = Integer.parseInt(brackets.substring(open + 1, close));
                    cur = indexArray(cur, idx);
                    if (cur == null) {
                        return null;
                    }
                    pos = close + 1;
                }
            }
        }
        return cur;
    }

    private static JsonNode indexArray(JsonNode cur, int idx) {
        if (cur == null || !cur.isArray() || idx < 0 || idx >= cur.size()) {
            return null;
        }
        return cur.get(idx);
    }

    private static int parseNonNegative(Map<String, Object> args, String key, int def) {
        if (args == null || args.get(key) == null) {
            return def;
        }
        try {
            Object raw = args.get(key);
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            return Math.max(0, v);
        } catch (Exception e) {
            return def;
        }
    }

    private static Integer parsePositiveOrNull(Map<String, Object> args, String key) {
        if (args == null || args.get(key) == null) {
            return null;
        }
        try {
            Object raw = args.get(key);
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            return v > 0 ? v : null;
        } catch (Exception e) {
            return null;
        }
    }
}
