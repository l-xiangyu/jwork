package com.anxin.auth.session;

/**
 * Redis 会话载荷（可扩展 roles / permissions）。
 */
public class SessionPayload {

    private String userId;
    private String username;
    private String role;
    private long createdAt;

    /** 无参构造（反序列化用） */
    public SessionPayload() {
    }

    /**
     * @param userId    用户 ID
     * @param username  登录名
     * @param role      会话角色占位（如 admin / user）
     * @param createdAt 创建时间戳（毫秒）
     */
    public SessionPayload(String userId, String username, String role, long createdAt) {
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.createdAt = createdAt;
    }

    /** @return 用户 ID */
    public String getUserId() {
        return userId;
    }

    /** @param userId 用户 ID */
    public void setUserId(String userId) {
        this.userId = userId;
    }

    /** @return 登录名 */
    public String getUsername() {
        return username;
    }

    /** @param username 登录名 */
    public void setUsername(String username) {
        this.username = username;
    }

    /** @return 会话角色 */
    public String getRole() {
        return role;
    }

    /** @param role 会话角色 */
    public void setRole(String role) {
        this.role = role;
    }

    /** @return 创建时间戳（毫秒） */
    public long getCreatedAt() {
        return createdAt;
    }

    /** @param createdAt 创建时间戳（毫秒） */
    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
