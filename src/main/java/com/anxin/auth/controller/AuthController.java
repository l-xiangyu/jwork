package com.anxin.auth.controller;

import com.anxin.auth.captcha.CaptchaService;
import com.anxin.auth.service.AuthService;
import com.anxin.auth.service.PasswordResetService;
import com.anxin.auth.service.RegisterService;
import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.config.Config;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 登录 / 登出 / 注册 / 忘记密码 / 验证码 / 健康检查。
 * <p>
 * 未登录白名单见 {@link com.anxin.auth.security.SecurityConfig}；业务失败文案勿泄露「用户是否存在」。
 */
@RestController
public class AuthController extends BaseController {

    private final AuthService authService;
    private final RegisterService registerService;
    private final PasswordResetService passwordResetService;
    private final CaptchaService captchaService;

    /**
     * @param authService          登录登出等
     * @param registerService      自助注册
     * @param passwordResetService 忘记密码
     * @param captchaService       页面验证码
     */
    public AuthController(AuthService authService,
                          RegisterService registerService,
                          PasswordResetService passwordResetService,
                          CaptchaService captchaService) {
        this.authService = authService;
        this.registerService = registerService;
        this.passwordResetService = passwordResetService;
        this.captchaService = captchaService;
    }

    /**
     * 登录。Body: userName, password（兼容旧字段 username）。成功后写会话 Cookie。
     */
    @PostMapping("/api/auth/login")
    public AjaxResult login(@RequestBody Map<String, String> body,
                            HttpServletRequest request,
                            HttpServletResponse response) {
        String userName = bodyField(body, "userName", "username");
        String password = body != null ? body.get("password") : null;
        return success(authService.login(userName, password, request, response));
    }

    /** 登出：清 Redis 会话与 Cookie */
    @PostMapping("/api/auth/logout")
    public AjaxResult logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(request, response);
        return success("已登出");
    }

    /** 鉴权链路探活 */
    @GetMapping("/api/auth/health")
    public AjaxResult health() {
        return success("ok");
    }

    /**
     * 获取页面算术验证码（发邮件前必过）。
     */
    @GetMapping("/api/auth/captcha")
    public AjaxResult captcha() {
        try {
            return success(captchaService.issue());
        } catch (RedisUnavailableException e) {
            throw new ServiceException(503, "服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 发送注册邮箱验证码。Body: email, captchaId, captchaCode
     */
    @PostMapping("/api/auth/register/send-code")
    public AjaxResult sendCode(@RequestBody Map<String, String> body, HttpServletRequest request) {
        registerService.sendCode(
                body != null ? body.get("email") : null,
                body != null ? body.get("captchaId") : null,
                body != null ? body.get("captchaCode") : null,
                request);
        return success("验证码已发送（若邮箱可用）");
    }

    /**
     * 自助注册。Body: userName, email, password, emailCode（兼容旧字段 username）
     */
    @PostMapping("/api/auth/register")
    public AjaxResult register(@RequestBody Map<String, String> body, HttpServletRequest request) {
        return success(registerService.register(
                bodyField(body, "userName", "username"),
                body != null ? body.get("email") : null,
                body != null ? body.get("password") : null,
                body != null ? body.get("emailCode") : null,
                request));
    }

    /**
     * 忘记密码发码。Body: email, captchaId, captchaCode
     */
    @PostMapping("/api/auth/forgot-password/send-code")
    public AjaxResult forgotSendCode(@RequestBody Map<String, String> body, HttpServletRequest request) {
        passwordResetService.sendCode(
                body != null ? body.get("email") : null,
                body != null ? body.get("captchaId") : null,
                body != null ? body.get("captchaCode") : null,
                request);
        return success("验证码已发送（若邮箱已注册）");
    }

    /**
     * 忘记密码重置。Body: email, emailCode, newPassword
     */
    @PostMapping("/api/auth/forgot-password/reset")
    public AjaxResult forgotReset(@RequestBody Map<String, String> body, HttpServletRequest request) {
        passwordResetService.reset(
                body != null ? body.get("email") : null,
                body != null ? body.get("emailCode") : null,
                body != null ? body.get("newPassword") : null,
                request);
        return success("密码已重置，请登录");
    }

    /**
     * 返回当前登录用户信息（路由守卫 / 页面初始化用）。
     */
    @GetMapping("/api/auth/me")
    public AjaxResult me() {
        return success(authService.currentProfile());
    }

    /** 修改自己的密码。Body: oldPassword, newPassword */
    @PostMapping("/api/auth/change-password")
    public AjaxResult changePassword(@RequestBody Map<String, String> body,
                                     HttpServletRequest request,
                                     HttpServletResponse response) {
        authService.changePassword(
                body != null ? body.get("oldPassword") : null,
                body != null ? body.get("newPassword") : null,
                request,
                response);
        return success("密码已修改，请重新登录");
    }

    /** 修改自己的邮箱。Body: password, email */
    @PostMapping("/api/auth/change-email")
    public AjaxResult changeEmail(@RequestBody Map<String, String> body) {
        return success(authService.changeEmail(
                body != null ? body.get("password") : null,
                body != null ? body.get("email") : null));
    }

    /** 注册开关（登录页显隐用，无需登录） */
    @GetMapping("/api/auth/register-enabled")
    public AjaxResult registerEnabled() {
        return success(Map.of("enabled", Config.isRegisterAllowed()));
    }

    /** 优先读 primary，兼容旧字段名 fallback */
    private static String bodyField(Map<String, String> body, String primary, String fallback) {
        if (body == null) {
            return null;
        }
        String v = body.get(primary);
        if (v != null && !v.isBlank()) {
            return v;
        }
        return body.get(fallback);
    }
}
