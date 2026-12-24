package com.anxin.mcp.host;

/**
 * Host→LLM 可见工具名：{@code mcp__{server}__{tool}}（Claude Agent SDK 约定；规格 §19.6）。
 * 线上 MCP wire 名仍用 server 原始 tool name，经路由表映射。
 */
public final class McpToolNaming {

    private McpToolNaming() {}

    public static String toLlmName(String serverName, String toolName) {
        return "mcp__" + sanitize(serverName) + "__" + sanitize(toolName);
    }

    /** 仅保留 LLM function name 常见安全字符。 */
    public static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "unknown";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == '.') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        String out = sb.toString();
        return out.isBlank() ? "unknown" : out;
    }

    public static boolean isMcpLlmName(String name) {
        return name != null && name.startsWith("mcp__");
    }
}
