package com.anxin.agent.support.spill;

/**
 * 交模型前的字符体积校验（不按数组条数砍）。
 */
public final class ToolResultVolume {

    private ToolResultVolume() {
    }

    /**
     * 超过 maxChars 则截断并附加 truncated 说明。
     *
     * @param text     原文，null 当空串
     * @param maxChars 上限；≤0 表示不截断
     * @return 可能被截断的文本
     */
    public static String cap(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        if (maxChars <= 0 || text.length() <= maxChars) {
            return text;
        }
        String marker = "\n...(truncated, total_chars=" + text.length()
                + ", returned_chars=" + maxChars + ")";
        int keep = Math.max(0, maxChars - marker.length());
        return text.substring(0, keep) + marker;
    }
}
