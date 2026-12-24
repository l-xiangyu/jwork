package com.anxin.chat.support;

import java.util.ArrayList;
import java.util.List;

/**
 * 多附件注入：清单为主 + 按文件均分短预览（方案 A）。
 * 纯函数，便于无 Spring 自测。
 */
public final class AttachedFilesInjectBuilder {

    private AttachedFilesInjectBuilder() {
    }

    /**
     * @param items              本轮附件（相对路径 + 已抽文本或错误说明）
     * @param maxTotalChars      注入总字符上限（不含外层换行装饰的严格控制在正文内）
     * @param maxPreviewPerFile  单文件预览上限
     * @return 可追加到 user 消息的片段；无附件时 null
     */
    public static String build(List<Item> items, int maxTotalChars, int maxPreviewPerFile) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        int totalLimit = Math.max(500, maxTotalChars);
        int perCap = Math.max(80, maxPreviewPerFile);

        StringBuilder manifest = new StringBuilder();
        manifest.append("本块是附件清单与短预览，不是全文。完整内容在项目工作区；")
                .append("请用 read_file / read_files 按下方 path 读取（Office/PDF 会自动抽文本）。")
                .append("下结论前须覆盖清单中的相关文件；禁止仅凭预览就写「数据不足」。\n\n");
        manifest.append("## manifest\n");
        int i = 1;
        for (Item item : items) {
            if (item == null || item.relativePath == null || item.relativePath.isBlank()) {
                continue;
            }
            manifest.append(i++).append(". path=`").append(item.relativePath.trim()).append('`');
            if (item.suffix != null && !item.suffix.isBlank()) {
                manifest.append(" suffix=").append(item.suffix.trim());
            }
            if (item.sizeBytes >= 0) {
                manifest.append(" size=").append(item.sizeBytes);
            }
            if (item.extractError != null && !item.extractError.isBlank()) {
                manifest.append(" extract=error");
            } else if (item.extractedText != null) {
                manifest.append(" extract_chars=").append(item.extractedText.length());
            }
            manifest.append('\n');
        }
        if (i == 1) {
            return null;
        }

        List<Item> valid = new ArrayList<>();
        for (Item item : items) {
            if (item != null && item.relativePath != null && !item.relativePath.isBlank()) {
                valid.add(item);
            }
        }

        StringBuilder out = new StringBuilder();
        out.append("\n\n<attached_files>\n");
        out.append(manifest);

        int used = out.length();
        int remainForPreviews = totalLimit - used - 80;
        if (remainForPreviews < 120) {
            out.append("（预览预算不足，请直接按 manifest path 调用 read_files）\n");
            out.append("</attached_files>\n");
            return out.toString();
        }

        int fair = Math.max(80, Math.min(perCap, remainForPreviews / valid.size()));
        out.append("\n## previews\n");
        for (Item item : valid) {
            String header = "### path=`" + item.relativePath.trim() + "`\n";
            String body;
            if (item.extractError != null && !item.extractError.isBlank()) {
                body = "（无法解析: " + item.extractError.trim() + "）";
            } else {
                String text = item.extractedText != null ? item.extractedText : "";
                boolean cut = text.length() > fair;
                body = cut ? text.substring(0, fair) : text;
                if (cut) {
                    body = body + "\n…(preview truncated; use read_file path=`"
                            + item.relativePath.trim() + "`)\n";
                }
            }
            String chunk = header + body + "\n\n";
            if (out.length() + chunk.length() > totalLimit) {
                int room = totalLimit - out.length() - 40;
                if (room > 40) {
                    out.append(chunk, 0, Math.min(chunk.length(), room));
                    out.append("\n…(inject budget exhausted)\n");
                }
                break;
            }
            out.append(chunk);
        }
        out.append("</attached_files>\n");
        return out.toString();
    }

    /** 单附件注入条目 */
    public static final class Item {
        /** 工作区相对路径（供 read_file） */
        public final String relativePath;
        /** 后缀（无点） */
        public final String suffix;
        /** 字节大小；未知用 -1 */
        public final long sizeBytes;
        /** 已抽文本；失败时可为 null */
        public final String extractedText;
        /** 抽文本失败说明 */
        public final String extractError;

        public Item(String relativePath, String suffix, long sizeBytes,
                    String extractedText, String extractError) {
            this.relativePath = relativePath;
            this.suffix = suffix;
            this.sizeBytes = sizeBytes;
            this.extractedText = extractedText;
            this.extractError = extractError;
        }
    }
}
