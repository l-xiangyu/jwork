package com.anxin.auth.service;

import com.anxin.framework.web.exception.ServiceException;

import java.util.regex.Pattern;

/**
 * 注册/开户密码与账号校验。
 */
public final class PasswordPolicy {

    private static final Pattern USER_NAME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]{2,31}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** 工具类，禁止实例化 */
    private PasswordPolicy() {
    }

    /**
     * 校验登录账号格式；禁止注册保留名 admin。
     *
     * @param userName 登录账号
     * @throws ServiceException 格式非法或保留名
     */
    public static void validateUserName(String userName) {
        if (userName == null || !USER_NAME.matcher(userName.trim()).matches()) {
            throw new ServiceException(400, "账号须以字母开头，3～32 位字母数字下划线");
        }
        // 保留名：避免与内置超管账号冲突
        if ("admin".equalsIgnoreCase(userName.trim())) {
            throw new ServiceException(400, "该账号不可注册");
        }
    }

    /**
     * 校验邮箱格式与长度上限。
     *
     * @param email 邮箱
     * @throws ServiceException 格式非法
     */
    public static void validateEmail(String email) {
        if (email == null || !EMAIL.matcher(email.trim()).matches() || email.trim().length() > 50) {
            throw new ServiceException(400, "邮箱格式不正确");
        }
    }

    /**
     * 校验密码：8～64 位且同时含字母与数字。
     *
     * @param password 明文密码
     * @throws ServiceException 不满足策略
     */
    public static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw new ServiceException(400, "密码长度须为 8～64 位");
        }
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) {
                letter = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            }
        }
        if (!letter || !digit) {
            throw new ServiceException(400, "密码须同时包含字母和数字");
        }
    }

    /**
     * 邮箱规范化：trim + 小写，便于唯一性比较。
     *
     * @param email 原始邮箱
     * @return 规范化结果；null 返回空串
     */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
