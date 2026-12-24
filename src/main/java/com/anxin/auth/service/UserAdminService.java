package com.anxin.auth.service;

import com.anxin.agent.engine.AuditWriter;
import com.anxin.auth.domain.SysUser;
import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.utils.UserUtils;
import com.anxin.auth.session.LoginRateLimiter;
import com.anxin.auth.session.SessionService;
import com.anxin.framework.web.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 用户管理：开户 / 启停 / 重置密码 / 列表。
 * <p>
 * 当前：任意登录用户可操作（数据范围=全部）；超管 id=1 禁删禁停。
 * 细粒度权限码后续再加，本服务结构可复用。
 */
@Service
public class UserAdminService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final AuditWriter auditWriter;
    private final LoginRateLimiter loginRateLimiter;

    /**
     * @param sysUserMapper    用户 Mapper
     * @param passwordEncoder  密码编码器
     * @param sessionService   会话服务
     * @param auditWriter      审计
     * @param loginRateLimiter 登录限流
     */
    public UserAdminService(SysUserMapper sysUserMapper,
                            PasswordEncoder passwordEncoder,
                            SessionService sessionService,
                            AuditWriter auditWriter,
                            LoginRateLimiter loginRateLimiter) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
        this.auditWriter = auditWriter;
        this.loginRateLimiter = loginRateLimiter;
    }

    /** 要求已登录（Security 链内取 userId） */
    private void requireLogin() {
        UserUtils.getUserId();
    }

    /**
     * 用户分页列表（配合 PageHelper；保留 Page 包装以带出 total）。
     * <p>
     * 直接返回 {@link SysUser}（password 已 {@code @JsonIgnore}；列表 SQL 亦不查 password）。
     *
     * @return 用户列表（可能是 Page）
     */
    public List<SysUser> listUsers() {
        requireLogin();
        // PageHelper 已由 Controller.startPage() 开启；勿拷贝成新 List，否则丢失 total
        List<SysUser> rows = sysUserMapper.selectList();
        for (SysUser row : rows) {
            row.setSuperAdmin(UserUtils.isSuperAdmin(row.getId()));
        }
        return rows;
    }

    /**
     * 开户。邮箱必填。
     *
     * @param userName 登录账号
     * @param password 明文密码
     * @param nickName 昵称（可空，默认用账号）
     * @param email    邮箱
     * @return 含 userId / userName
     */
    public Map<String, Object> createUser(String userName, String password, String nickName, String email) {
        requireLogin();
        PasswordPolicy.validateUserName(userName);
        PasswordPolicy.validatePassword(password);
        if (email == null || email.isBlank()) {
            throw new ServiceException(400, "邮箱不能为空");
        }
        PasswordPolicy.validateEmail(email);
        String name = userName.trim();
        // 仅校验「未删除」同名；库层无 user_name 唯一键，软删后可再建
        if (sysUserMapper.selectByUserName(name) != null) {
            throw new ServiceException(400, "账号已存在");
        }
        String normalizedEmail = PasswordPolicy.normalizeEmail(email);
        if (sysUserMapper.selectByEmail(normalizedEmail) != null) {
            throw new ServiceException(400, "邮箱已被使用");
        }
        SysUser row = new SysUser();
        row.setId(UUID.randomUUID().toString().replace("-", ""));
        row.setUserName(name);
        row.setNickName(nickName != null && !nickName.isBlank() ? nickName.trim() : name);
        row.setUserType("00");
        row.setEmail(normalizedEmail);
        row.setPassword(passwordEncoder.encode(password));
        row.setStatus("0");
        row.setDelFlag("0");
        row.setCreateBy(UserUtils.getUserId());
        row.setCreateTime(new Date());
        sysUserMapper.insert(row);
        auditWriter.log("user_create", "user", row.getId(), "user_name=" + name, "success");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", row.getId());
        data.put("userName", row.getUserName());
        return data;
    }

    /**
     * 启停用户；禁用/启用后均踢光其 Redis 会话。
     *
     * @param userId  目标用户
     * @param enabled true=启用 false=禁用
     */
    public void setStatus(String userId, boolean enabled) {
        requireLogin();
        // 禁止自我禁用（否则当场踢掉自己会话且无法再操作）
        if (!enabled && UserUtils.getUserId().equals(userId)) {
            throw new ServiceException(400, "不可禁用自己的账号");
        }
        // id=1 超管不可停用
        if (UserUtils.isSuperAdmin(userId)) {
            throw new ServiceException(400, "不可停用超级管理员");
        }
        SysUser row = sysUserMapper.selectById(userId);
        if (row == null) {
            throw new ServiceException(404, "用户不存在");
        }
        String status = enabled ? "0" : "1";
        sysUserMapper.updateStatus(userId, status, UserUtils.getUserId());
        // 启停后踢光该用户全部 Redis 会话
        sessionService.deleteAllSessionsForUser(userId);
        auditWriter.log(enabled ? "user_enable" : "user_disable", "user", userId, status, "success");
    }

    /**
     * 重置他人密码；踢会话并解除登录限流。
     *
     * @param userId      目标用户
     * @param newPassword 新密码
     * @param request     请求（取操作者 IP）
     */
    public void resetPassword(String userId, String newPassword, HttpServletRequest request) {
        requireLogin();
        // 超管密码仅本人可重置；他人（含普通登录用户）禁止改 id=1
        if (UserUtils.isSuperAdmin(userId) && !UserUtils.getUserId().equals(userId)) {
            throw new ServiceException(400, "不可重置超级管理员密码");
        }
        PasswordPolicy.validatePassword(newPassword);
        SysUser row = sysUserMapper.selectById(userId);
        if (row == null) {
            throw new ServiceException(404, "用户不存在");
        }
        sysUserMapper.updatePassword(userId, passwordEncoder.encode(newPassword), UserUtils.getUserId());
        sessionService.deleteAllSessionsForUser(userId);
        // 重置后须清登录失败/锁定/相关 IP，否则旧锁定会导致新密码仍无法登录
        loginRateLimiter.clearAllLoginThrottle(row.getUserName(), row.getLoginIp(), clientIp(request));
        auditWriter.log("user_reset_password", "user", userId, "ok", "success");
    }

    /**
     * 软删除用户（del_flag=1），并踢光会话。
     *
     * @param userId 目标用户
     */
    public void deleteUser(String userId) {
        requireLogin();
        // 禁止自我删除
        if (UserUtils.getUserId().equals(userId)) {
            throw new ServiceException(400, "不可删除自己的账号");
        }
        if (UserUtils.isSuperAdmin(userId)) {
            throw new ServiceException(400, "禁止删除超级管理员");
        }
        SysUser row = sysUserMapper.selectById(userId);
        if (row == null) {
            throw new ServiceException(404, "用户不存在");
        }
        // 软删：del_flag=1；user_name 保留（无库唯一键，可再建同名）
        sysUserMapper.softDelete(userId, UserUtils.getUserId());
        sessionService.deleteAllSessionsForUser(userId);
        auditWriter.log("user_delete", "user", userId, "soft", "success");
    }

    /**
     * 解除登录限制：账号失败/锁定 + 相关 IP 限流（失败来源 IP、用户上次登录 IP、操作者当前 IP）。
     *
     * @param userId  目标用户
     * @param request 请求
     */
    public void unlockLogin(String userId, HttpServletRequest request) {
        requireLogin();
        SysUser row = sysUserMapper.selectById(userId);
        if (row == null) {
            throw new ServiceException(404, "用户不存在");
        }
        String operatorIp = clientIp(request);
        // 一并清账号锁与可能卡住登录的 IP 限流键
        loginRateLimiter.clearAllLoginThrottle(
                row.getUserName(),
                row.getLoginIp(),
                operatorIp);
        auditWriter.log("user_unlock_login", "user", userId,
                "user_name=" + row.getUserName() + " loginIp=" + row.getLoginIp() + " opIp=" + operatorIp,
                "success");
    }

    /**
     * 解析客户端 IP（X-Forwarded-For / X-Real-IP / remoteAddr）。
     *
     * @param request HTTP 请求
     * @return IP；无法解析返回空串
     */
    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "";
    }

}
