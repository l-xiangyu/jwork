package com.anxin.auth.service;

import com.anxin.agent.engine.AuditWriter;
import com.anxin.auth.captcha.CaptchaService;
import com.anxin.auth.domain.SysUser;
import com.anxin.auth.mail.MailService;
import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.auth.session.RegisterRateLimiter;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 自助注册：页面验证码 → 邮箱 OTP → 建用户。
 */
@Service
public class RegisterService {

    private final CaptchaService captchaService;
    private final RegisterRateLimiter registerRateLimiter;
    private final MailService mailService;
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;
    private final AuditWriter auditWriter;
    private final SecureRandom random = new SecureRandom();

    /**
     * @param captchaService      页面验证码
     * @param registerRateLimiter 发码/注册限流
     * @param mailService         邮件
     * @param sysUserMapper       用户 Mapper
     * @param passwordEncoder     密码编码器
     * @param redis               Redis
     * @param auditWriter         审计
     */
    public RegisterService(CaptchaService captchaService,
                           RegisterRateLimiter registerRateLimiter,
                           MailService mailService,
                           SysUserMapper sysUserMapper,
                           PasswordEncoder passwordEncoder,
                           StringRedisTemplate redis,
                           AuditWriter auditWriter) {
        this.captchaService = captchaService;
        this.registerRateLimiter = registerRateLimiter;
        this.mailService = mailService;
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
        this.auditWriter = auditWriter;
    }

    /** 注册开关关闭时拒绝 */
    private void assertRegisterEnabled() {
        if (!Config.isRegisterAllowed()) {
            throw new ServiceException(403, "当前未开放注册");
        }
    }

    /** 注册 OTP key：auth:email-otp:{email} */
    private String otpKey(String email) {
        return Config.REDIS_KEY_PREFIX + "auth:email-otp:" + PasswordPolicy.normalizeEmail(email);
    }

    /**
     * 校验页面验证码后发送邮箱 OTP。
     *
     * @param email       邮箱
     * @param captchaId   页面验证码 ID
     * @param captchaCode 页面验证码答案
     * @param request     请求（取 IP）
     */
    public void sendCode(String email, String captchaId, String captchaCode, HttpServletRequest request) {
        assertRegisterEnabled();
        try {
            PasswordPolicy.validateEmail(email);
            String normalized = PasswordPolicy.normalizeEmail(email);
            captchaService.verifyAndConsume(captchaId, captchaCode);
            // 发码限流（IP / 邮箱 / 冷却）；不做「邮箱已存在则静默不发」——注册提交时再报占用
            registerRateLimiter.checkSendCode(clientIp(request), normalized);

            String code = String.format("%06d", random.nextInt(1_000_000));
            // 注册 OTP 与重置 OTP 分 key，避免互相覆盖
            redis.opsForValue().set(otpKey(normalized), code,
                    Duration.ofSeconds(Config.AUTH_EMAIL_OTP_TTL_SECONDS));
            mailService.sendRegisterOtp(normalized, code);
            auditWriter.log("register_send_ok", "email", normalized, "ok", "success");
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 提交注册。
     *
     * @param userName  登录账号
     * @param email     邮箱
     * @param password  明文密码
     * @param emailCode 邮箱 OTP
     * @param request   请求
     * @return 含 userId / username / email
     */
    public Map<String, Object> register(String userName, String email, String password, String emailCode,
                                        HttpServletRequest request) {
        assertRegisterEnabled();
        try {
            PasswordPolicy.validateUserName(userName);
            PasswordPolicy.validateEmail(email);
            PasswordPolicy.validatePassword(password);
            if (emailCode == null || !emailCode.trim().matches("^\\d{6}$")) {
                throw new ServiceException(400, "邮箱验证码不正确");
            }
            String name = userName.trim();
            String normalized = PasswordPolicy.normalizeEmail(email);
            registerRateLimiter.checkRegister(clientIp(request));

            String expect;
            try {
                expect = redis.opsForValue().get(otpKey(normalized));
            } catch (Exception e) {
                throw new RedisUnavailableException("Redis 读 OTP 失败", e);
            }
            if (expect == null || !expect.equals(emailCode.trim())) {
                auditWriter.log("register_fail", "user", name, "bad_otp", "error");
                throw new ServiceException(400, "邮箱验证码不正确或已过期");
            }

            if (sysUserMapper.selectByUserName(name) != null) {
                throw new ServiceException(400, "账号已存在");
            }
            if (sysUserMapper.selectByEmail(normalized) != null) {
                throw new ServiceException(400, "邮箱已被使用");
            }

            SysUser row = new SysUser();
            row.setId(UUID.randomUUID().toString().replace("-", ""));
            row.setUserName(name);
            row.setNickName(name);
            row.setUserType("00");
            row.setEmail(normalized);
            row.setPassword(passwordEncoder.encode(password));
            row.setStatus("0");
            row.setDelFlag("0");
            row.setCreateBy("register");
            row.setCreateTime(new Date());
            sysUserMapper.insert(row);

            try {
                // 注册成功后消费 OTP，防重放
                redis.delete(otpKey(normalized));
            } catch (Exception ignored) {
                // ignore
            }
            auditWriter.log("register_ok", "user", row.getId(), "user_name=" + name, "success");

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("userId", row.getId());
            data.put("userName", row.getUserName());
            data.put("email", row.getEmail());
            return data;
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 解析客户端 IP（优先 X-Forwarded-For 首段）。
     *
     * @param request HTTP 请求
     * @return IP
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
