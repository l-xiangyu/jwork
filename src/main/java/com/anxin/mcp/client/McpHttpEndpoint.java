package com.anxin.mcp.client;

import java.net.URI;

/**
 * 将用户配置的完整 MCP URL 拆成官方 SDK 所需的 baseUri + endpoint。
 * <p>
 * 依据：MCP Java SDK {@code HttpClientStreamableHttpTransport.builder(baseUri).endpoint(path)}
 * （默认 endpoint {@code /mcp}）。
 */
public final class McpHttpEndpoint {

    private final String baseUri;
    private final String endpoint;

    private McpHttpEndpoint(String baseUri, String endpoint) {
        this.baseUri = baseUri;
        this.endpoint = endpoint;
    }

    public String baseUri() {
        return baseUri;
    }

    public String endpoint() {
        return endpoint;
    }

    /**
     * @param rawUrl 用户填写的 HTTP MCP 地址（可含 path）
     * @throws IllegalArgumentException URL 非法或缺少 scheme/host
     */
    public static McpHttpEndpoint parse(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("HTTP 类型需要 url");
        }
        URI uri = URI.create(rawUrl.trim());
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalArgumentException("MCP URL 缺少 scheme 或 host: " + rawUrl);
        }
        StringBuilder base = new StringBuilder();
        base.append(uri.getScheme()).append("://").append(uri.getHost());
        if (uri.getPort() > 0) {
            base.append(':').append(uri.getPort());
        }
        String path = uri.getRawPath();
        String endpoint;
        if (path == null || path.isBlank() || "/".equals(path)) {
            endpoint = "/mcp";
        } else {
            endpoint = path;
        }
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            // 规范禁止把 access token 放 query；其它 query 原样保留在 endpoint
            endpoint = endpoint + "?" + uri.getRawQuery();
        }
        return new McpHttpEndpoint(base.toString(), endpoint);
    }
}
