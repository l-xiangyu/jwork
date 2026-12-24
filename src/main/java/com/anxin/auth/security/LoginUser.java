package com.anxin.auth.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * 登录用户身份（Security 主体，底层），对应老系统习惯上的 LoginUser。
 * <p>
 * 挂在 SecurityContext 上表示「当前是谁」；只保留会话字段与 {@link UserDetails}。
 * 业务取用户 ID / 判超管请用 {@link com.anxin.auth.utils.UserUtils}。
 * <p>
 * 当前未内嵌完整 {@code SysUser}；需要库表字段时请查库或后续再扩展 {@code getUser()}。
 */
public class LoginUser implements UserDetails {

    private final String userId;
    private final String username;
    private final String role;
    private final String sessionId;

    /**
     * @param userId    用户 ID
     * @param username  登录名
     * @param role      会话角色（null 时默认 user）
     * @param sessionId 当前会话 ID
     */
    public LoginUser(String userId, String username, String role, String sessionId) {
        this.userId = userId;
        this.username = username;
        this.role = role != null ? role : "user";
        this.sessionId = sessionId;
    }

    /** @return 用户 ID */
    public String getUserId() {
        return userId;
    }

    /** @return 会话角色 */
    public String getRole() {
        return role;
    }

    /** @return 当前会话 ID */
    public String getSessionId() {
        return sessionId;
    }

    /** 会话主体无密码字段 */
    @Override
    public String getPassword() {
        return null;
    }

    /** @return 登录名 */
    @Override
    public String getUsername() {
        return username;
    }

    /** 账号未过期（停用由 Filter 二次校验） */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /** 账号未锁定（登录锁由 LoginRateLimiter 处理） */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /** 凭证未过期 */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** 启用状态由 Filter 查库判定，此处恒 true */
    @Override
    public boolean isEnabled() {
        return true;
    }

    /**
     * 当前仅占位角色；细粒度权限码后续从会话/库加载。
     *
     * @return Spring 权限集合
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
    }
}
