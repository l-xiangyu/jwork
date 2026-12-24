package com.anxin.agent.support.corpus;

/**
 * 工作区文档语料目录约定（平台通用，不绑业务）。
 */
public final class WorkspaceCorpusConstants {

    /** 语料根目录（相对工作区） */
    public static final String ROOT = "jai_corpus";

    /** 人类可读总索引 */
    public static final String INDEX_MD = ROOT + "/INDEX.md";

    /** 机器可读索引（合并增量用） */
    public static final String INDEX_JSON = ROOT + "/_index.json";

    public static final String EXTRACT_NAME = "extract.txt";
    public static final String SUMMARY_NAME = "summary.md";
    public static final String META_NAME = "meta.json";

    private WorkspaceCorpusConstants() {
    }

    /**
     * 源相对路径 → 语料子目录相对路径（jai_corpus/&lt;safe&gt;）。
     */
    public static String entryDir(String sourceRelativePath) {
        return ROOT + "/" + safeSegment(sourceRelativePath);
    }

    public static String extractPath(String sourceRelativePath) {
        return entryDir(sourceRelativePath) + "/" + EXTRACT_NAME;
    }

    public static String summaryPath(String sourceRelativePath) {
        return entryDir(sourceRelativePath) + "/" + SUMMARY_NAME;
    }

    public static String metaPath(String sourceRelativePath) {
        return entryDir(sourceRelativePath) + "/" + META_NAME;
    }

    /**
     * 将任意源 path 收成单段目录名，避免嵌套与非法字符。
     */
    public static String safeSegment(String sourceRelativePath) {
        String raw = sourceRelativePath == null ? "" : sourceRelativePath.trim();
        if (raw.isEmpty()) {
            return "_empty";
        }
        String s = raw.replace('\\', '/');
        while (s.startsWith("./")) {
            s = s.substring(2);
        }
        s = s.replace('/', '_').replaceAll("[\\x00-\\x1f]", "");
        if (s.length() > 120) {
            int h = s.hashCode();
            s = s.substring(0, 90) + "_" + Integer.toHexString(h);
        }
        if (s.isBlank()) {
            return "_unnamed";
        }
        return s;
    }
}
