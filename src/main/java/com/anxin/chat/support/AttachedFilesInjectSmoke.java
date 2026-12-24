package com.anxin.chat.support;

import java.util.ArrayList;
import java.util.List;

/**
 * 多附件清单注入自测（无 Spring）。
 */
public final class AttachedFilesInjectSmoke {

    private AttachedFilesInjectSmoke() {
    }

    public static void main(String[] args) {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    public static String runAll() {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(testManifestCoversAllFiles()).append('\n');
            sb.append(testFairPreviewDoesNotStarveLaterFiles()).append('\n');
            sb.append(testExtractableFlags()).append('\n');
            sb.append("ALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static String testManifestCoversAllFiles() {
        List<AttachedFilesInjectBuilder.Item> items = new ArrayList<>();
        items.add(new AttachedFilesInjectBuilder.Item("a.pdf", "pdf", 100, "AAA-" + "x".repeat(5000), null));
        items.add(new AttachedFilesInjectBuilder.Item("b.docx", "docx", 200, "BBB-" + "y".repeat(5000), null));
        items.add(new AttachedFilesInjectBuilder.Item("c.xlsx", "xlsx", 300, "CCC-" + "z".repeat(5000), null));
        String out = AttachedFilesInjectBuilder.build(items, 4000, 400);
        assertTrue(out != null && out.contains("<attached_files>"), "missing tag");
        assertTrue(out.contains("## manifest"), "missing manifest");
        assertTrue(out.contains("path=`a.pdf`"), "missing a.pdf");
        assertTrue(out.contains("path=`b.docx`"), "missing b.docx");
        assertTrue(out.contains("path=`c.xlsx`"), "missing c.xlsx");
        assertTrue(out.contains("read_file"), "missing read_file hint");
        return "PASS manifest_covers_all";
    }

    private static String testFairPreviewDoesNotStarveLaterFiles() {
        List<AttachedFilesInjectBuilder.Item> items = new ArrayList<>();
        items.add(new AttachedFilesInjectBuilder.Item("first.txt", "txt", 10, "FIRST-" + "1".repeat(20000), null));
        items.add(new AttachedFilesInjectBuilder.Item("second.txt", "txt", 10, "SECOND-" + "2".repeat(20000), null));
        items.add(new AttachedFilesInjectBuilder.Item("third.txt", "txt", 10, "THIRD-" + "3".repeat(20000), null));
        String out = AttachedFilesInjectBuilder.build(items, 3000, 500);
        assertTrue(out.contains("### path=`first.txt`"), "preview first");
        assertTrue(out.contains("### path=`second.txt`"), "preview second");
        assertTrue(out.contains("### path=`third.txt`"), "preview third");
        assertTrue(out.contains("SECOND-"), "second body present");
        assertTrue(out.contains("THIRD-"), "third body present");
        // 旧逻辑会把 20k 预算吃光在 first；新逻辑应均分，first 不应独占几乎全部预算
        int firstIdx = out.indexOf("### path=`first.txt`");
        int secondIdx = out.indexOf("### path=`second.txt`");
        assertTrue(firstIdx >= 0 && secondIdx > firstIdx, "order");
        String firstPreview = out.substring(firstIdx, secondIdx);
        assertTrue(firstPreview.length() < 2000, "first preview too large len=" + firstPreview.length());
        return "PASS fair_preview";
    }

    private static String testExtractableFlags() {
        assertTrue(com.anxin.file.support.DocumentTextExtractor.isExtractable("pdf", "a.pdf"), "pdf");
        assertTrue(com.anxin.file.support.DocumentTextExtractor.isExtractable("docx", "a.docx"), "docx");
        assertTrue(!com.anxin.file.support.DocumentTextExtractor.isExtractable("png", "a.png"), "png");
        return "PASS extractable_flags";
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
