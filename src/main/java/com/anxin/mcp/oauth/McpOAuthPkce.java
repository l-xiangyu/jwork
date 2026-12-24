package com.anxin.mcp.oauth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * OAuth 2.1 PKCE（S256）。MCP 规范要求验证 AS 支持后再用。
 */
public final class McpOAuthPkce {

    private static final SecureRandom RANDOM = new SecureRandom();

    private McpOAuthPkce() {
    }

    public static String newCodeVerifier() {
        byte[] buf = new byte[32];
        RANDOM.nextBytes(buf);
        return base64Url(buf);
    }

    public static String challengeS256(String verifier) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return base64Url(dig);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String newState() {
        byte[] buf = new byte[24];
        RANDOM.nextBytes(buf);
        return base64Url(buf);
    }

    private static String base64Url(byte[] raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }
}
