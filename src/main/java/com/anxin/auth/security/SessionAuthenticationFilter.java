package com.anxin.auth.security;

import com.anxin.auth.domain.SysUser;
import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.auth.session.SessionPayload;
import com.anxin.auth.session.SessionService;
import com.anxin.common.utils.LogUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 从 Cookie 读会话 → Redis 校验 → 写入 SecurityContext。
 * Redis 不可用 → 失败关闭（401）。
 * 用户已停用/软删 → 清会话并 401（防踢会话失败后的残留凭证）。
 * <p>
 * 必须参与 ASYNC 派发：{@code SseEmitter} 结束时容器会再走一遍 Filter；
 * 若此处跳过，会变成匿名用户触发 Access Denied，SSE 收不干净（前端一直「对话中」）。
 */
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final SessionService sessionService;
    private final SysUserMapper sysUserMapper;

    /**
     * @param sessionService 会话读写
     * @param sysUserMapper  用户状态复核
     */
    public SessionAuthenticationFilter(SessionService sessionService, SysUserMapper sysUserMapper) {
        this.sessionService = sessionService;
        this.sysUserMapper = sysUserMapper;
    }

    /**
     * SSE 完成走 ASYNC，须再次挂上 Cookie 会话（返回 false = 不跳过）。
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    /**
     * 有 Cookie 则查 Redis；有效则写入 SecurityContext，无效/Redis 宕机则 401。
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String sessionId = AuthCookieSupport.readSessionId(request);
        if (sessionId != null) {
            try {
                SessionPayload payload = sessionService.getSession(sessionId);
                if (payload != null && payload.getUserId() != null) {
                    // 每次请求复核库状态：禁用/软删后即使 Redis 踢会话失败也不放行
                    SysUser user = sysUserMapper.selectById(payload.getUserId());
                    if (user == null || user.isDeleted() || user.isDisabled()) {
                        LogUtils.warn("[auth] 会话对应用户不可用，拒绝: userId={}", payload.getUserId());
                        try {
                            sessionService.deleteSession(sessionId, payload.getUserId());
                        } catch (RedisUnavailableException ignored) {
                            // 仍拒绝请求
                        }
                        AuthCookieSupport.clearSessionCookie(response);
                        SecurityContextHolder.clearContext();
                        // 响应已提交（如 SSE 收尾 ASYNC）时不可再写 body，否则干扰连接关闭
                        if (!response.isCommitted()) {
                            writeUnauthorized(response, "账号已停用或会话已失效");
                            return;
                        }
                        filterChain.doFilter(request, response);
                        return;
                    }
                    LoginUser principal = new LoginUser(
                            payload.getUserId(),
                            payload.getUsername(),
                            payload.getRole(),
                            sessionId);
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (RedisUnavailableException e) {
                // fail-closed：Redis 不可用时拒绝需鉴权请求
                LogUtils.warn("[auth] Redis 不可用，拒绝请求: {}", e.getMessage());
                SecurityContextHolder.clearContext();
                if (!response.isCommitted()) {
                    writeUnauthorized(response, "服务暂时不可用，请稍后重试");
                    return;
                }
                filterChain.doFilter(request, response);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 写出统一 JSON 401。
     *
     * @param response 响应
     * @param msg      提示文案
     */
    private static void writeUnauthorized(HttpServletResponse response, String msg) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"code\":401,\"msg\":\"" + msg + "\",\"data\":null}");
    }
}
