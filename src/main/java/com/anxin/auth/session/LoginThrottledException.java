package com.anxin.auth.session;

/**
 * 登录锁定 / 限流触发（对外统一文案，避免枚举用户名）。
 */
public class LoginThrottledException extends RuntimeException {

    /**
     * @param message 对外提示文案
     */
    public LoginThrottledException(String message) {
        super(message);
    }
}
