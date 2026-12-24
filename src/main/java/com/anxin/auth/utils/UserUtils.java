package com.anxin.auth.utils;

import com.anxin.auth.security.LoginUser;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户工具类（业务统一入口）。
 * <p>
 * 负责：从 SecurityContext 取当前主体、取用户信息、判断/要求超级管理员。
 * {@link LoginUser} 仅为 Security 主体，业务一般无需手写。
 */
public final class UserUtils {

    /** 超级管理员固定 ID；业务请用 {@link #getAdminId()}，勿散落写死 {@code "1"} */
    private static final String SUPER_ADMIN_ID = "1";

    /** 工具类禁止实例化 */
    private UserUtils() {
    }

    /**
     * 返回系统超级管理员的固定用户 ID。
     * <p>
     * 用于历史数据归属、默认占位等场景。
     *
     * @return 超管用户 ID
     */
    public static String getAdminId() {
        return SUPER_ADMIN_ID;
    }

    /**
     * 从 Security 上下文取出当前认证主体。
     * <p>
     * 未登录、匿名、或主体不是本系统 {@link LoginUser} 时返回 {@code null}（不抛异常）。
     *
     * @return 当前用户主体，未登录则为 {@code null}
     */
    public static LoginUser getLoginUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        // 仅认本系统 LoginUser，忽略匿名/字符串主体
        if (principal instanceof LoginUser) {
            return (LoginUser) principal;
        }
        return null;
    }

    /**
     * 获取当前登录用户的 ID。
     * <p>
     * 调用方应保证已在需登录的请求链路中；未登录时抛出非法状态，避免静默用错身份。
     *
     * @return 当前用户 ID
     * @throws IllegalStateException 未登录，或主体缺少有效 userId
     */
    public static String getUserId() {
        LoginUser user = getLoginUser();
        if (user == null || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new IllegalStateException("未登录");
        }
        return user.getUserId();
    }

    /**
     * 获取当前登录用户的登录名（username）。
     *
     * @return 登录名
     * @throws IllegalStateException 未登录
     */
    public static String getUsername() {
        return requireUser().getUsername();
    }

    /**
     * 获取当前会话角色（如 {@code admin} / {@code user}）。
     * <p>
     * 该角色来自登录时写入会话的占位角色，用于 Spring {@code ROLE_*}；细粒度权限码另议。
     *
     * @return 会话角色字符串
     * @throws IllegalStateException 未登录
     */
    public static String getRole() {
        return requireUser().getRole();
    }

    /**
     * 获取当前会话 ID（Cookie / Redis 会话标识）。
     *
     * @return 会话 ID
     * @throws IllegalStateException 未登录
     */
    public static String getSessionId() {
        return requireUser().getSessionId();
    }

    /**
     * 判断指定用户 ID 是否为超级管理员。
     * <p>
     * 判定规则：与固定超管 ID 相等；不查库、不依赖当前登录态。
     *
     * @param userId 待判定的用户 ID，可为 {@code null}（结果为 false）
     * @return {@code true} 表示该 ID 是超管
     */
    public static boolean isSuperAdmin(String userId) {
        return SUPER_ADMIN_ID.equals(userId);
    }

    /**
     * 判断「当前登录用户」是否为超级管理员。
     * <p>
     * 未登录时返回 {@code false}，不抛异常（便于列表过滤等场景）。
     *
     * @return {@code true} 表示当前用户是超管
     */
    public static boolean isSuperAdmin() {
        LoginUser user = getLoginUser();
        return user != null && isSuperAdmin(user.getUserId());
    }

    /**
     * 断言当前用户必须是超级管理员。
     * <p>
     * 非超管（含未登录）时抛出业务异常，HTTP 语义为无权限。
     *
     * @throws ServiceException code=403，消息「无权限」
     */
    public static void requireSuperAdmin() {
        if (!isSuperAdmin()) {
            throw new ServiceException(403, "无权限");
        }
    }

    /**
     * 内部：要求已登录并返回主体，否则抛「未登录」。
     *
     * @return 非空的当前 {@link LoginUser}
     * @throws IllegalStateException 未登录
     */
    private static LoginUser requireUser() {
        LoginUser user = getLoginUser();
        if (user == null) {
            throw new IllegalStateException("未登录");
        }
        return user;
    }
}
