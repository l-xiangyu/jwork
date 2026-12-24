package com.anxin.auth.service;

import com.anxin.agent.engine.AuditWriter;
import com.anxin.auth.captcha.CaptchaService;
import com.anxin.auth.domain.SysUser;
import com.anxin.auth.mail.MailService;
import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.session.LoginRateLimiter;
import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.auth.session.RegisterRateLimiter;
import com.anxin.auth.session.SessionService;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;

/**
 * 忘记密码：页面验证码 → 邮箱 OTP → 重置密码；成功后踢会话并解除登录限制。
 */
@Service
public class PasswordResetService {

    private final CaptchaService captchaService;
    private final RegisterRateLimiter registerRateLimiter;
    private final MailService mailService;
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;
    private final SessionService sessionService;
    private final LoginRateLimiter loginRateLimiter;
    private final AuditWriter auditWriter;
    private final SecureRandom random = new SecureRandom();

    /**
     * @param captchaService      页面验证码
     * @param registerRateLimiter 发码限流（与注册共用）
     * @param mailService         邮件
     * @param sysUserMapper       用户 Mapper
     * @param passwordEncoder     密码编码器
     * @param redis               Redis
     * @param sessionService      会话
     * @param loginRateLimiter    登录限流
     * @param auditWriter         审计
     */
    public PasswordResetService(CaptchaService captchaService,
                                RegisterRateLimiter registerRateLimiter,
                                MailService mailService,
                                SysUserMapper sysUserMapper,
                                PasswordEncoder passwordEncoder,
                                StringRedisTemplate redis,
                                SessionService sessionService,
                                LoginRateLimiter loginRateLimiter,
                                AuditWriter auditWriter) {
        this.captchaService = captchaService;
        this.registerRateLimiter = registerRateLimiter;
        this.mailService = mailService;
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
        this.sessionService = sessionService;
        this.loginRateLimiter = loginRateLimiter;
        this.auditWriter = auditWriter;
    }

    /** 重置 OTP key：auth:reset-otp:{email}（与注册 OTP 分离） */
    private String otpKey(String email) {
        return Config.REDIS_KEY_PREFIX + "auth:reset-otp:" + PasswordPolicy.normalizeEmail(email);
    }

    /**
     * 发重置验证码。邮箱不存在时仍返回成功文案（防枚举），不发信。
     *
     * @param email       邮箱
     * @param captchaId   页面验证码 ID
     * @param captchaCode 页面验证码答案
     * @param request     请求
     */
    public void sendCode(String email, String captchaId, String captchaCode, HttpServletRequest request) {
        try {
            PasswordPolicy.validateEmail(email);
            String normalized = PasswordPolicy.normalizeEmail(email);
            captchaService.verifyAndConsume(captchaId, captchaCode);
            registerRateLimiter.checkSendCode(clientIp(request), normalized);

            SysUser row = sysUserMapper.selectByEmail(normalized);
            // 防枚举：邮箱不存在/停用时仍返回成功，但不发信（与注册发码策略不同）
            if (row == null || row.isDisabled()) {
                auditWriter.log("reset_send_skip", "email", normalized,
                        row == null ? "not_found" : "disabled", "success");
                return;
            }

            String code = String.format("%06d", random.nextInt(1_000_000));
            // 重置专用 OTP key：auth:reset-otp:{email}
            redis.opsForValue().set(otpKey(normalized), code,
                    Duration.ofSeconds(Config.AUTH_EMAIL_OTP_TTL_SECONDS));
            mailService.sendPasswordResetOtp(normalized, code);
            auditWriter.log("reset_send_ok", "email", normalized, "userId=" + row.getId(), "success");
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 校验 OTP 并重置密码；踢光会话；解除登录失败/锁定/相关 IP 限流。
     *
     * @param email       邮箱
     * @param emailCode   邮箱 OTP
     * @param newPassword 新密码
     * @param request     请求
     */
    public void reset(String email, String emailCode, String newPassword, HttpServletRequest request) {
        try {
            PasswordPolicy.validateEmail(email);
            PasswordPolicy.validatePassword(newPassword);
            if (emailCode == null || !emailCode.trim().matches("^\\d{6}$")) {
                throw new ServiceException(400, "邮箱验证码不正确");
            }
            String normalized = PasswordPolicy.normalizeEmail(email);
            String expect;
            try {
                expect = redis.opsForValue().get(otpKey(normalized));
            } catch (Exception e) {
                throw new RedisUnavailableException("Redis 读 OTP 失败", e);
            }
            if (expect == null || !expect.equals(emailCode.trim())) {
                auditWriter.log("reset_fail", "email", normalized, "bad_otp", "error");
                throw new ServiceException(400, "邮箱验证码不正确或已过期");
            }

            SysUser row = sysUserMapper.selectByEmail(normalized);
            if (row == null) {
                // 与坏 OTP 同文案，避免枚举
                throw new ServiceException(400, "邮箱验证码不正确或已过期");
            }
            if (row.isDisabled()) {
                throw new ServiceException(400, "账号已停用，无法重置密码");
            }

            sysUserMapper.updatePassword(row.getId(), passwordEncoder.encode(newPassword), row.getId());
            sessionService.deleteAllSessionsForUser(row.getId());
            // 与用户管理「重置密码」一致：清失败次数/账号锁/相关 IP，保证新密码可立刻登录
            loginRateLimiter.clearAllLoginThrottle(row.getUserName(), row.getLoginIp(), clientIp(request));
            try {
                redis.delete(otpKey(normalized));
            } catch (Exception ignored) {
                // ignore
            }
            auditWriter.log("reset_ok", "user", row.getId(), "user_name=" + row.getUserName(), "success");
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 解析客户端 IP（X-Forwarded-For / X-Real-IP / remoteAddr）。
     *
     * @param request HTTP 请求
     * @return IP
     */
    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return comma > 0 ? xff.substring(0, comma).trim() : xff.trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
