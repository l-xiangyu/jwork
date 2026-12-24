package com.anxin.skill.support;

import com.anxin.auth.utils.UserUtils;

/**
 * 技能模块当前用户上下文。
 */
public final class SkillUserContext {

    private SkillUserContext() {
    }

    /**
     * 获取当前操作用户 ID。
     */
    public static String currentUserId() {
        return UserUtils.getUserId();
    }
}
