package com.anxin.agent.tool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工具入参解析辅助。
 */
public final class ToolArgs {

    private ToolArgs() {
    }

    /**
     * 从参数 Map 读取字符串并 trim。
     *
     * @return 缺失或 null 时返回空串
     */
    public static String str(Map<String, Object> args, String key) {
        if (args == null || key == null) {
            return "";
        }
        Object v = args.get(key);
        return v == null ? "" : String.valueOf(v).trim();
    }

    /**
     * 将参数值转为字符串列表（支持 List 或单值）。
     *
     * @param raw 原始参数值
     * @return 非空字符串列表
     */
    public static List<String> strList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    String s = String.valueOf(o).trim();
                    if (!s.isEmpty()) {
                        out.add(s);
                    }
                }
            }
        } else if (raw != null) {
            String s = String.valueOf(raw).trim();
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * 拒绝 schema 之外的参数键（企业级：未知键不得静默忽略）。
     * <p>
     * 典型场景：模型把请求体写成 {@code data} 而非 {@code body}，若静默忽略会空包发出，
     * 对方可能 500 或返回未筛选的全量数据。应返回明确错误让模型按规范重试。
     *
     * @param args        模型传入参数；null 视为无未知键
     * @param allowedKeys 允许的键名集合
     * @param toolName    工具名（仅用于文案）
     * @return 若有未知键则返回以「错误：」开头的说明；否则 {@code null}
     */
    public static String rejectUnknownKeys(Map<String, Object> args, Set<String> allowedKeys, String toolName) {
        if (args == null || args.isEmpty() || allowedKeys == null || allowedKeys.isEmpty()) {
            return null;
        }
        List<String> unknown = new ArrayList<>();
        for (String key : args.keySet()) {
            if (key == null || key.isBlank()) {
                continue;
            }
            if (!allowedKeys.contains(key)) {
                unknown.add(key);
            }
        }
        if (unknown.isEmpty()) {
            return null;
        }
        unknown.sort(String::compareTo);
        String tool = (toolName == null || toolName.isBlank()) ? "工具" : toolName.trim();
        String allowed = allowedKeys.stream().sorted().reduce((a, b) -> a + ", " + b).orElse("");
        String hint = "";
        if (unknown.contains("data") && allowedKeys.contains("body")) {
            hint = " 请求体请使用参数名 body，不要使用 data。";
        }
        return "错误：" + tool + " 不支持参数 " + unknown
                + "。允许的参数：" + allowed + "。" + hint;
    }

    /**
     * 将「对象型」工具参数归一为 Map（平台通用，不绑具体业务）。
     * <p>
     * 模型 Function Calling 常把 JSON object 再串成字符串传入；只认 {@link Map} 会导致
     * headers/query/fields 等静默丢弃。本方法同时接受：
     * <ul>
     *   <li>{@link Map}</li>
     *   <li>JSON 对象字符串（如 {@code {"Authorization":"Bearer ..."}}）</li>
     *   <li>Jackson {@link JsonNode} 对象节点</li>
     * </ul>
     *
     * @param raw          原始入参；null / 空白字符串 → 返回 {@code null}（表示未传）
     * @param objectMapper JSON 解析器
     * @param paramName    参数名，仅用于错误文案（如 headers）
     * @return 键值 Map；未传时 {@code null}
     * @throws IllegalArgumentException 传入了非空值但无法解析为对象
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> asObjectMap(Object raw, ObjectMapper objectMapper, String paramName) {
        if (raw == null) {
            return null;
        }
        String label = (paramName == null || paramName.isBlank()) ? "参数" : paramName.trim();
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() == null) {
                    continue;
                }
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        if (raw instanceof JsonNode node) {
            if (node.isNull() || node.isMissingNode()) {
                return null;
            }
            if (!node.isObject()) {
                throw new IllegalArgumentException(label + " 须为 JSON 对象，当前是 " + nodeTypeLabel(node));
            }
            return objectMapper.convertValue(node, Map.class);
        }
        if (raw instanceof String s) {
            String t = s.trim();
            if (t.isEmpty()) {
                return null;
            }
            if (objectMapper == null) {
                throw new IllegalArgumentException(label + " 为字符串时需要 JSON 解析器");
            }
            JsonNode node;
            try {
                node = objectMapper.readTree(t);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                throw new IllegalArgumentException(label + " 不是合法 JSON 对象字符串：" + msg);
            }
            if (node == null || node.isNull() || node.isMissingNode()) {
                return null;
            }
            if (!node.isObject()) {
                throw new IllegalArgumentException(label + " 须为 JSON 对象字符串，当前是 " + nodeTypeLabel(node));
            }
            return objectMapper.convertValue(node, Map.class);
        }
        throw new IllegalArgumentException(label + " 类型不支持：" + raw.getClass().getName()
                + "（请传对象或 JSON 对象字符串）");
    }

    private static String nodeTypeLabel(JsonNode node) {
        if (node == null) {
            return "null";
        }
        if (node.isArray()) {
            return "array";
        }
        if (node.isTextual()) {
            return "string";
        }
        if (node.isNumber()) {
            return "number";
        }
        if (node.isBoolean()) {
            return "boolean";
        }
        return node.getNodeType() != null ? node.getNodeType().name() : node.getClass().getSimpleName();
    }

    /**
     * 校验上下文含有效 projectId，否则无法操作工作区。
     *
     * @throws IllegalStateException projectId 缺失
     */
    public static void requireProject(ToolExecutionContext ctx) {
        if (ctx == null || ctx.getProjectId() == null || ctx.getProjectId().isBlank()) {
            throw new IllegalStateException("缺少 projectId，无法操作工作区");
        }
    }
}
