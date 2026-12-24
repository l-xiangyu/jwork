package com.anxin.employee.support;

import com.anxin.auth.utils.UserUtils;

/**
 * 员工模块当前用户上下文。
 */
public final class EmployeeUserContext {

    /**
     * 历史数据默认归属（超管 id），不是「当前未登录用户」。
     */
    public static final String DEFAULT_USER_ID = UserUtils.getAdminId();

    private EmployeeUserContext() {
    }

    /**
     * 获取当前操作用户 ID。
     */
    public static String currentUserId() {
        return UserUtils.getUserId();
    }
}
