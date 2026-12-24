package com.anxin.agent.support.spill;

/**
 * 工具结果落盘目录与命名约定（HTTP 专项 + 引擎通用 tool 落盘）。
 */
public final class HttpSpillConstants {

    private HttpSpillConstants() {
    }

    /** 项目内系统目录名 */
    public static final String ROOT_DIR = "jai_spill";

    /** HTTP 响应子目录 */
    public static final String HTTP_DIR = "http";

    /** 引擎通用工具结果子目录 */
    public static final String TOOL_DIR = "tool";

    /** 逻辑目录前缀：jai_spill/http */
    public static final String HTTP_PREFIX = ROOT_DIR + "/" + HTTP_DIR;

    /** 逻辑目录前缀：jai_spill/tool */
    public static final String TOOL_PREFIX = ROOT_DIR + "/" + TOOL_DIR;

    /** 正文后缀 */
    public static final String BODY_SUFFIX = ".body";

    /** 元数据后缀 */
    public static final String META_SUFFIX = ".meta.json";

    /** 短引用固定提示 */
    public static final String HINT =
            "完整响应已落盘。请用 query_json_file 抽取字段，或用 read_file 的 offset/max_chars 分段读取；禁止一次读入全文。";

    /**
     * @param requestId UUID
     * @return jai_spill/http/{id}.body
     */
    public static String bodyPath(String requestId) {
        return HTTP_PREFIX + "/" + requestId + BODY_SUFFIX;
    }

    /**
     * @param requestId UUID
     * @return jai_spill/http/{id}.meta.json
     */
    public static String metaPath(String requestId) {
        return HTTP_PREFIX + "/" + requestId + META_SUFFIX;
    }

    /**
     * @param spillId UUID
     * @return jai_spill/tool/{id}.body
     */
    public static String toolBodyPath(String spillId) {
        return TOOL_PREFIX + "/" + spillId + BODY_SUFFIX;
    }

    /**
     * @param spillId UUID
     * @return jai_spill/tool/{id}.meta.json
     */
    public static String toolMetaPath(String spillId) {
        return TOOL_PREFIX + "/" + spillId + META_SUFFIX;
    }
}
