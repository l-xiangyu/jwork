package com.anxin.auth.service;

import com.anxin.agent.engine.AuditWriter;
import com.anxin.auth.domain.SysUser;
import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.security.AuthCookieSupport;
import com.anxin.auth.utils.UserUtils;
import com.anxin.auth.security.LoginUser;
import com.anxin.auth.session.LoginRateLimiter;
import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.auth.session.SessionService;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 登录 / 登出。失败文案统一，防用户名枚举。
 * 密码校验：BCrypt（{@link PasswordEncoder}），非非对称加密。
 */
@Service
public class AuthService {

    /** 登录失败统一文案，避免枚举用户名 */
    private static final String FAIL_MSG = "用户名或密码错误";

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditWriter auditWriter;

    /**
     * @param sysUserMapper    用户 Mapper
     * @param passwordEncoder  密码编码器
     * @param sessionService   会话服务
     * @param loginRateLimiter 登录限流/锁定
     * @param auditWriter      审计
     */
    public AuthService(SysUserMapper sysUserMapper,
                       PasswordEncoder passwordEncoder,
                       SessionService sessionService,
                       LoginRateLimiter loginRateLimiter,
                       AuditWriter auditWriter) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
        this.loginRateLimiter = loginRateLimiter;
        this.auditWriter = auditWriter;
    }

    /**
     * 登录：校验 → 换发会话 → 写 Cookie。
     *
     * @param username 登录名
     * @param password 明文密码
     * @param request  请求（取 IP）
     * @param response 响应（写 Cookie）
     * @return 用户基本信息
     */
    public Map<String, Object> login(String username, String password,
                                     HttpServletRequest request, HttpServletResponse response) {
        String ip = clientIp(request);
        String user = username == null ? "" : username.trim();
        try {
            // IP 分钟级限流
            if (loginRateLimiter.isIpRateLimited(ip)) {
                auditWriter.log("login_fail", "user", user, "ip_rate_limited ip=" + ip, "error");
                throw new ServiceException(429, "尝试过于频繁，请稍后再试");
            }
            if (user.isEmpty() || password == null || password.isEmpty()) {
                auditWriter.log("login_fail", "user", user, "empty_credentials", "error");
                throw new ServiceException(401, FAIL_MSG);
            }
            // 账号锁定（失败次数超阈值）
            if (loginRateLimiter.isLocked(user)) {
                auditWriter.log("login_fail", "user", user, "locked", "error");
                throw new ServiceException(423, "登录尝试过多，请稍后再试");
            }

            SysUser row = sysUserMapper.selectByUserName(user);
            // 统一失败路径：不存在 / 停用 / 软删 / 密码错 均同一文案
            boolean ok = row != null
                    && !row.isDisabled()
                    && !row.isDeleted()
                    && row.getPassword() != null
                    && !row.getPassword().isEmpty()
                    && passwordEncoder.matches(password, row.getPassword());

            if (!ok) {
                loginRateLimiter.recordFailure(user, ip);
                auditWriter.log("login_fail", "user", user, "bad_credentials", "error");
                throw new ServiceException(401, FAIL_MSG);
            }

            loginRateLimiter.clearFailures(user);
            // 会话 role 占位：超管标 admin，其余 user（权限码后续再接；勿用 user_type 当权限）
            String sessionRole = UserUtils.isSuperAdmin(row.getId()) ? "admin" : "user";
            String sessionId = sessionService.createSession(row.getId(), row.getUserName(), sessionRole);
            AuthCookieSupport.writeSessionCookie(response, sessionId);
            try {
                sysUserMapper.updateLoginInfo(row.getId(), ip, new Date());
            } catch (Exception ignored) {
                // 登录主流程不因写最后登录失败而中断
            }
            auditWriter.log("login_ok", "user", row.getId(), "user_name=" + row.getUserName(), "success");

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("userId", row.getId());
            data.put("userName", row.getUserName());
            data.put("nickName", row.getNickName());
            data.put("superAdmin", UserUtils.isSuperAdmin(row.getId()));
            return data;
        } catch (RedisUnavailableException e) {
            com.anxin.common.utils.LogUtils.warn("[auth] Redis 不可用(登录): {} cause={}",
                    e.getMessage(), e.getCause() != null ? e.getCause().toString() : "-");
            auditWriter.log("login_fail", "user", user, "redis_down", "error");
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 当前登录用户资料（含邮箱，从库读最新）。
     *
     * @return 用户资料 Map
     */
    public Map<String, Object> currentProfile() {
        LoginUser current = UserUtils.getLoginUser();
        if (current == null) {
            throw new ServiceException(401, "未登录");
        }
        SysUser row = sysUserMapper.selectById(current.getUserId());
        if (row == null || row.isDeleted() || row.isDisabled()) {
            throw new ServiceException(401, "未登录或账号不可用");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", row.getId());
        data.put("userName", row.getUserName());
        data.put("nickName", row.getNickName() != null ? row.getNickName() : "");
        data.put("email", row.getEmail() != null ? row.getEmail() : "");
        data.put("isSuperAdmin", UserUtils.isSuperAdmin(row.getId()));
        return data;
    }

    /**
     * 修改自己的密码：校验旧密码 → 更新 → 踢掉全部会话（含当前）。
     *
     * @param oldPassword 当前密码
     * @param newPassword 新密码
     * @param request     请求
     * @param response    响应（清 Cookie）
     */
    public void changePassword(String oldPassword, String newPassword,
                               HttpServletRequest request, HttpServletResponse response) {
        LoginUser current = UserUtils.getLoginUser();
        if (current == null) {
            throw new ServiceException(401, "未登录");
        }
        if (oldPassword == null || oldPassword.isEmpty()) {
            throw new ServiceException(400, "请输入当前密码");
        }
        PasswordPolicy.validatePassword(newPassword);
        if (oldPassword.equals(newPassword)) {
            throw new ServiceException(400, "新密码不能与当前密码相同");
        }
        SysUser row = sysUserMapper.selectById(current.getUserId());
        if (row == null || row.isDeleted()) {
            throw new ServiceException(401, "未登录或账号不可用");
        }
        if (row.getPassword() == null || !passwordEncoder.matches(oldPassword, row.getPassword())) {
            throw new ServiceException(400, "当前密码不正确");
        }
        sysUserMapper.updatePassword(row.getId(), passwordEncoder.encode(newPassword), row.getId());
        try {
            // 改密后踢光全部会话，强制重新登录
            sessionService.deleteAllSessionsForUser(row.getId());
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        } finally {
            AuthCookieSupport.clearSessionCookie(response);
        }
        auditWriter.log("change_password", "user", row.getId(), "ok", "success");
    }

    /**
     * 修改自己的邮箱：校验当前密码 → 邮箱唯一 → 更新。
     *
     * @param password 当前密码
     * @param email    新邮箱
     * @return 含新邮箱的 Map
     */
    public Map<String, Object> changeEmail(String password, String email) {
        LoginUser current = UserUtils.getLoginUser();
        if (current == null) {
            throw new ServiceException(401, "未登录");
        }
        if (password == null || password.isEmpty()) {
            throw new ServiceException(400, "请输入当前密码");
        }
        PasswordPolicy.validateEmail(email);
        String normalized = PasswordPolicy.normalizeEmail(email);
        SysUser row = sysUserMapper.selectById(current.getUserId());
        if (row == null || row.isDeleted()) {
            throw new ServiceException(401, "未登录或账号不可用");
        }
        if (row.getPassword() == null || !passwordEncoder.matches(password, row.getPassword())) {
            throw new ServiceException(400, "当前密码不正确");
        }
        if (normalized.equalsIgnoreCase(row.getEmail() != null ? row.getEmail() : "")) {
            throw new ServiceException(400, "新邮箱与当前邮箱相同");
        }
        // 邮箱唯一：已占用且非本人则拒绝
        SysUser occupied = sysUserMapper.selectByEmail(normalized);
        if (occupied != null && !occupied.getId().equals(row.getId())) {
            throw new ServiceException(400, "该邮箱已被使用");
        }
        sysUserMapper.updateEmail(row.getId(), normalized, row.getId());
        auditWriter.log("change_email", "user", row.getId(), "email=" + normalized, "success");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("email", normalized);
        return data;
    }

    /**
     * 登出：删 Redis 会话 + 清 Cookie。
     *
     * @param request  请求
     * @param response 响应
     */
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String sessionId = AuthCookieSupport.readSessionId(request);
        String userId = null;
        try {
            LoginUser current = UserUtils.getLoginUser();
            if (current != null) {
                userId = current.getUserId();
                sessionId = current.getSessionId() != null ? current.getSessionId() : sessionId;
            }
            if (sessionId != null) {
                sessionService.deleteSession(sessionId, userId);
            }
            auditWriter.log("logout", "user", userId != null ? userId : "-", "ok", "success");
        } catch (RedisUnavailableException e) {
            auditWriter.log("logout", "user", userId != null ? userId : "-", "redis_down", "error");
        } finally {
            // 无论 Redis 是否成功，都清浏览器 Cookie
            AuthCookieSupport.clearSessionCookie(response);
        }
    }

    /**
     * 解析客户端 IP（优先 X-Forwarded-For 首段）。
     *
     * @param request HTTP 请求
     * @return IP 字符串
     */
    private static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return comma > 0 ? xff.substring(0, comma).trim() : xff.trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
