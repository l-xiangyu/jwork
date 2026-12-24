package com.anxin.skill.support;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 解析与构建 SKILL.md 顶部 YAML frontmatter。
 * <p>
 * 内置技能约定字段：{@code name}、{@code name-cn}、{@code description}。
 */
public final class SkillFrontmatterParser {

    private SkillFrontmatterParser() {
    }

    /**
     * 从 SKILL.md 全文解析 frontmatter 键值对。
     *
     * @param markdown SKILL.md 全文
     * @return 字段 map（无 frontmatter 时返回空 map）
     */
    public static Map<String, String> parse(String markdown) {
        Map<String, String> result = new LinkedHashMap<>();
        if (markdown == null || markdown.isBlank()) {
            return result;
        }
        String trimmed = markdown.stripLeading();
        // frontmatter 必须以 --- 开头
        if (!trimmed.startsWith("---")) {
            return result;
        }
        int end = trimmed.indexOf("\n---", 3);
        if (end < 0) {
            return result;
        }
        String block = trimmed.substring(3, end).strip();
        parseBlock(block, result);
        return result;
    }

    /**
     * 逐行解析 frontmatter 块，支持 {@code key: |} 多行值。
     */
    private static void parseBlock(String block, Map<String, String> result) {
        String[] lines = block.split("\n", -1);
        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            int colon = line.indexOf(':');
            if (colon <= 0) {
                i++;
                continue;
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            // 多行 description: | 形式
            if ("|".equals(value) || ">".equals(value)) {
                StringBuilder multiline = new StringBuilder();
                i++;
                while (i < lines.length) {
                    String next = lines[i];
                    // 遇到顶格新 key 则结束多行块
                    if (!next.isEmpty() && !next.startsWith(" ") && !next.startsWith("\t")) {
                        break;
                    }
                    if (!multiline.isEmpty()) {
                        multiline.append('\n');
                    }
                    multiline.append(next.strip());
                    i++;
                }
                result.put(key, multiline.toString().trim());
                continue;
            }
            // 去掉引号包裹
            if ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length() - 1);
            }
            result.put(key, value);
            i++;
        }
    }

    /**
     * 构建带标准 frontmatter 的 SKILL.md 内容（供写入文件时使用）。
     *
     * @param name        技能名
     * @param nameCn      中文名，可空
     * @param description 描述，可空，支持多行
     * @param body        正文（frontmatter 之后）
     * @return 完整 markdown 文本
     */
    public static String buildContent(String name, String nameCn, String description, String body) {
        StringBuilder sb = new StringBuilder();
        sb.append("---\n");
        sb.append("name: ").append(name).append('\n');
        if (nameCn != null && !nameCn.isBlank()) {
            sb.append("name-cn: ").append(nameCn).append('\n');
        }
        if (description != null && !description.isBlank()) {
            if (description.contains("\n")) {
                sb.append("description: |\n");
                for (String line : description.split("\n", -1)) {
                    sb.append("  ").append(line).append('\n');
                }
            } else {
                sb.append("description: ").append(description).append('\n');
            }
        }
        sb.append("---\n\n");
        if (body != null && !body.isBlank()) {
            sb.append(body.strip());
            if (!body.endsWith("\n")) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}
