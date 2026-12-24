package com.anxin.mcp.support;

import com.anxin.auth.utils.UserUtils;

/**
 * MCP 模块当前用户上下文。
 */
public final class McpUserContext {

    /** 来源：系统内置 */
    public static final String SOURCE_SYSTEM = "system";

    /** 来源：用户自建 */
    public static final String SOURCE_USER = "user";

    private McpUserContext() {
    }

    /**
     * 获取当前操作用户 ID。
     */
    public static String currentUserId() {
        return UserUtils.getUserId();
    }
}
