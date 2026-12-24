package com.anxin.agent.support.corpus;

/**
 * 语料摘要启发式自测（无 Spring）。
 */
public final class WorkspaceCorpusSmoke {

    private WorkspaceCorpusSmoke() {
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
            sb.append(testSafeSegment()).append('\n');
            sb.append(testSummaryContainsTocAndLead()).append('\n');
            sb.append("ALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static String testSafeSegment() {
        String a = WorkspaceCorpusConstants.safeSegment("附件3-1. 2023年审计报告.pdf");
        assertTrue(a != null && !a.contains("/"), "no slash");
        assertTrue(WorkspaceCorpusConstants.extractPath("a.pdf").startsWith("jai_corpus/"), "extract path");
        return "PASS safe_segment";
    }

    private static String testSummaryContainsTocAndLead() {
        String text = "一、项目概况\n内容AAA\n二、财务分析\n内容BBB\n" + "x".repeat(3000);
        String md = WorkspaceCorpusSummarizer.buildSummaryMd("demo.pdf", text, 500, 20);
        assertTrue(md.contains("extract_chars:"), "chars");
        assertTrue(md.contains("## TOC"), "toc");
        assertTrue(md.contains("一、项目概况") || md.contains("二、财务分析"), "heading");
        assertTrue(md.contains("## Lead"), "lead");
        assertTrue(md.contains("内容AAA"), "lead body");
        return "PASS summary";
    }

    private static void assertTrue(boolean c, String msg) {
        if (!c) {
            throw new AssertionError(msg);
        }
    }
}
