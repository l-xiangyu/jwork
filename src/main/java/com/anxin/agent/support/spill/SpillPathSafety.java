package com.anxin.agent.support.spill;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Spill 路径安全：GC / 落盘只允许系统约定路径，不信任用户可改的 meta.path。
 */
public final class SpillPathSafety {

    /** requestId：UUID 去横线后的 32 位 hex，或同等安全的短 id。 */
    private static final Pattern REQUEST_ID = Pattern.compile("^[a-fA-F0-9]{16,64}$");

    private SpillPathSafety() {
    }

    /**
     * 从 {@code {requestId}.meta.json} 文件名解析 requestId；非法则空串。
     */
    public static String requestIdFromMetaFileName(String metaFileName) {
        if (metaFileName == null || metaFileName.isBlank()) {
            return "";
        }
        String name = metaFileName.trim();
        if (name.endsWith("/")) {
            return "";
        }
        if (!name.endsWith(HttpSpillConstants.META_SUFFIX)) {
            return "";
        }
        String id = name.substring(0, name.length() - HttpSpillConstants.META_SUFFIX.length());
        return isSafeRequestId(id) ? id : "";
    }

    /**
     * 从 {@code {requestId}.body} 文件名解析 requestId；非法则空串。
     */
    public static String requestIdFromBodyFileName(String bodyFileName) {
        if (bodyFileName == null || bodyFileName.isBlank()) {
            return "";
        }
        String name = bodyFileName.trim();
        if (name.endsWith("/")) {
            return "";
        }
        if (!name.endsWith(HttpSpillConstants.BODY_SUFFIX)) {
            return "";
        }
        String id = name.substring(0, name.length() - HttpSpillConstants.BODY_SUFFIX.length());
        return isSafeRequestId(id) ? id : "";
    }

    public static boolean isSafeRequestId(String requestId) {
        return requestId != null && REQUEST_ID.matcher(requestId).matches();
    }

    /**
     * 校验相对路径是否为指定前缀下的合法 body（防 GC 误删业务文件）。
     *
     * @param prefix 如 {@link HttpSpillConstants#HTTP_PREFIX} / {@link HttpSpillConstants#TOOL_PREFIX}
     */
    public static boolean isSafeBodyUnderPrefix(String prefix, String relativePath) {
        if (prefix == null || relativePath == null) {
            return false;
        }
        String path = relativePath.trim().replace('\\', '/');
        String p = prefix.trim();
        if (!path.startsWith(p + "/")) {
            return false;
        }
        String rest = path.substring(p.length() + 1);
        if (rest.contains("/") || rest.contains("..")) {
            return false;
        }
        return isSafeRequestId(requestIdFromBodyFileName(rest));
    }

    /**
     * meta 内 request_id 与文件名 stem 必须一致，否则以文件名为准（忽略被篡改的字段）。
     */
    public static String resolveTrustedRequestId(String metaFileName, String metaRequestId) {
        String fromName = requestIdFromMetaFileName(metaFileName);
        if (fromName.isEmpty()) {
            return "";
        }
        if (metaRequestId != null && isSafeRequestId(metaRequestId.trim())
                && fromName.equalsIgnoreCase(metaRequestId.trim())) {
            return fromName.toLowerCase(Locale.ROOT);
        }
        // 文件名合法即可；meta 内 request_id 被改也不采用其 path
        return fromName.toLowerCase(Locale.ROOT);
    }
}
