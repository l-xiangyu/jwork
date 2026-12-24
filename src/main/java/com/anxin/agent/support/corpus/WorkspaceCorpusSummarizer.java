package com.anxin.agent.support.corpus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 启发式 summary / toc（不调 LLM；纯函数便于自测）。
 */
public final class WorkspaceCorpusSummarizer {

    private WorkspaceCorpusSummarizer() {
    }

    /**
     * @param sourcePath   源工作区相对路径
     * @param extractText  全文抽取
     * @param leadChars    导读截取长度
     * @param tocMaxLines  目录最多行数
     */
    public static String buildSummaryMd(String sourcePath, String extractText, int leadChars, int tocMaxLines) {
        String text = extractText != null ? extractText : "";
        int lead = Math.max(200, leadChars);
        int tocMax = Math.max(5, tocMaxLines);
        StringBuilder sb = new StringBuilder();
        sb.append("# Corpus summary\n\n");
        sb.append("- source: `").append(sourcePath != null ? sourcePath : "").append("`\n");
        sb.append("- extract_chars: ").append(text.length()).append('\n');
        if (text.startsWith("[ocr_engine=")) {
            sb.append("- coverage: ocr\n");
        } else {
            sb.append("- coverage: extract_full\n");
        }
        sb.append("- note: 正文在同目录 `extract.txt`；写报告请先读本摘要，关键处再分段读 extract。\n\n");

        sb.append("## TOC (heuristic)\n\n");
        List<String> toc = heuristicToc(text, tocMax);
        if (toc.isEmpty()) {
            sb.append("（未识别到明显标题行，请直接检索 extract.txt）\n\n");
        } else {
            for (String line : toc) {
                sb.append("- ").append(line).append('\n');
            }
            sb.append('\n');
        }

        sb.append("## Lead\n\n");
        if (text.isEmpty()) {
            sb.append("（抽取结果为空）\n");
        } else if (text.length() <= lead) {
            sb.append(text).append('\n');
        } else {
            sb.append(text, 0, lead).append("\n\n…(lead truncated; see extract.txt)\n");
        }
        return sb.toString();
    }

    static List<String> heuristicToc(String text, int max) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty() || max <= 0) {
            return out;
        }
        String[] lines = text.split("\n");
        for (String raw : lines) {
            if (out.size() >= max) {
                break;
            }
            String line = raw != null ? raw.trim() : "";
            if (line.length() < 4 || line.length() > 120) {
                continue;
            }
            if (looksLikeHeading(line)) {
                out.add(line);
            }
        }
        return out;
    }

    private static boolean looksLikeHeading(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (line.startsWith("#") || line.startsWith("第") && (line.contains("章") || line.contains("节"))) {
            return true;
        }
        if (line.matches("^\\d+[\\.、]\\s*.+") || line.matches("^[一二三四五六七八九十]+[、\\.].+")) {
            return true;
        }
        // 常见中文材料小标题
        return lower.contains("摘要") || lower.contains("目录") || lower.contains("结论")
                || lower.contains("风险") || lower.contains("财务") || lower.contains("附件")
                || line.contains("一、") || line.contains("二、") || line.contains("三、");
    }
}
