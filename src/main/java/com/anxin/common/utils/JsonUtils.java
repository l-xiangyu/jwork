package com.anxin.common.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JSON 工具（tools/skills 等 TEXT 字段解析，无第三方依赖）。
 */
public final class JsonUtils {

    /** 匹配 Tiptap JSON 中 "text":"..." 字段的正则 */
    private static final Pattern TEXT_FIELD_PATTERN = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    /**
     * 私有构造，禁止实例化。
     */
    private JsonUtils() {
    }

    /**
     * 将 JSON 字符串数组解析为 List&lt;String&gt;。
     *
     * @param json JSON 数组文本，如 ["a","b"]
     * @return 解析结果；格式非法或空时返回空列表
     */
    public static List<String> parseStringList(String json) {
        // 空值直接返回不可变空列表
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        String trimmed = json.trim();
        // 必须是 [...] 形式才继续解析
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return Collections.emptyList();
        }
        // 去掉首尾方括号，取内部元素区
        String body = trimmed.substring(1, trimmed.length() - 1).trim();
        if (body.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inString = false;
        boolean escaping = false;
        // 手写状态机逐字符解析，支持转义引号
        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (!inString) {
                // 遇到引号表示进入字符串字面量
                if (ch == '"') {
                    inString = true;
                    current.setLength(0);
                }
                continue;
            }
            if (escaping) {
                // 转义字符后的实际字符
                current.append(ch);
                escaping = false;
                continue;
            }
            if (ch == '\\') {
                escaping = true;
                continue;
            }
            if (ch == '"') {
                // 字符串结束，反转义后入列表
                result.add(unescape(current.toString()));
                inString = false;
                continue;
            }
            current.append(ch);
        }
        return result;
    }

    /**
     * 将字符串列表序列化为 JSON 数组文本。
     *
     * @param values 待序列化的字符串列表
     * @return JSON 数组，如 ["a","b"]；空列表返回 "[]"
     */
    public static String toJsonStringList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            // 每个元素转义后包裹双引号
            sb.append('"').append(escape(values.get(i))).append('"');
        }
        sb.append(']');
        return sb.toString();
    }

    /**
     * 从 Tiptap JSON 或纯文本提取可读文本（富文本模块就绪前的实现）。
     *
     * @param raw 原始内容（纯文本或 Tiptap JSON）
     * @return 提取后的纯文本
     */
    public static String extractTextContent(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String trimmed = raw.trim();
        // 非 JSON 结构则原样返回
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return trimmed;
        }
        // 正则提取所有 text 字段并换行拼接
        Matcher matcher = TEXT_FIELD_PATTERN.matcher(trimmed);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append(unescape(matcher.group(1)));
        }
        // 未匹配到 text 字段时退回原始内容
        return sb.isEmpty() ? trimmed : sb.toString().trim();
    }

    /**
     * 返回可变的空字符串列表（供调用方填充）。
     *
     * @return 新的空 ArrayList
     */
    public static List<String> emptyStringList() {
        return new ArrayList<>();
    }

    /**
     * 对字符串做 JSON 转义。
     *
     * @param value 原始字符串
     * @return 转义后的字符串
     */
    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    /**
     * 对 JSON 转义字符串做反转义。
     *
     * @param value 转义后的字符串
     * @return 原始字符串
     */
    private static String unescape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                // 处理常见转义序列
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(next);
                }
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
