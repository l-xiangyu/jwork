package com.anxin.auth.security;

import com.anxin.config.Config;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * HttpOnly Cookie 读写（会话凭证：Cookie）。
 * CSRF 对策：SameSite（默认 Lax）+ HttpOnly；生产配 Secure。
 */
public final class AuthCookieSupport {

    /** 工具类，禁止实例化 */
    private AuthCookieSupport() {
    }

    /**
     * 从请求 Cookie 读取会话 ID。
     *
     * @param request HTTP 请求
     * @return sessionId，不存在返回 null
     */
    public static String readSessionId(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            // 仅匹配配置的会话 Cookie 名
            if (Config.AUTH_COOKIE_NAME.equals(cookie.getName())) {
                String v = cookie.getValue();
                return v != null && !v.isBlank() ? v : null;
            }
        }
        return null;
    }

    /**
     * 写入会话 Cookie（Max-Age 与会话 TTL 对齐）。
     *
     * @param response  HTTP 响应
     * @param sessionId 会话 ID
     */
    public static void writeSessionCookie(HttpServletResponse response, String sessionId) {
        writeRaw(response, sessionId, (int) Math.min(Integer.MAX_VALUE, Config.AUTH_SESSION_TTL_SECONDS));
    }

    /**
     * 清除会话 Cookie（Max-Age=0）。
     *
     * @param response HTTP 响应
     */
    public static void clearSessionCookie(HttpServletResponse response) {
        writeRaw(response, "", 0);
    }

    /**
     * 手动拼 Set-Cookie：HttpOnly + SameSite + 可选 Secure。
     *
     * @param response 响应
     * @param value    Cookie 值
     * @param maxAge   秒；0 表示删除
     */
    private static void writeRaw(HttpServletResponse response, String value, int maxAge) {
        String sameSite = Config.AUTH_COOKIE_SAME_SITE;
        if (sameSite == null || sameSite.isBlank()) {
            // 默认 Lax：兼顾 CSRF 与常规导航
            sameSite = "Lax";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(Config.AUTH_COOKIE_NAME).append("=").append(value == null ? "" : value);
        sb.append("; Path=/");
        sb.append("; Max-Age=").append(maxAge);
        // 禁止 JS 读取会话凭证
        sb.append("; HttpOnly");
        if (Config.AUTH_COOKIE_SECURE) {
            // 生产 HTTPS 下强制 Secure
            sb.append("; Secure");
        }
        sb.append("; SameSite=").append(sameSite);
        response.addHeader("Set-Cookie", sb.toString());
    }
}
