package com.anxin.agent.context;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 聊天中断注册表：key=projectId → 是否已中断。
 */
@Component
public class ChatInterruptRegistry {

    private final Map<String, Boolean> flags = new ConcurrentHashMap<>();
    private final ThreadLocal<String> currentProjectId = new ThreadLocal<>();

    /**
     * 绑定当前线程的 projectId，便于引擎循环内快捷查询中断状态。
     *
     * @param projectId 项目 ID
     */
    public void bind(String projectId) {
        currentProjectId.set(projectId);
        if (projectId != null) {
            flags.putIfAbsent(projectId, Boolean.FALSE);
        }
    }

    /**
     * 解绑当前线程的 projectId，防止线程池复用导致误判。
     */
    public void unbind() {
        currentProjectId.remove();
    }

    /**
     * 标记指定项目为已中断（不可恢复）。
     *
     * @param projectId 项目 ID
     */
    public void interrupt(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        flags.put(projectId.trim(), Boolean.TRUE);
    }

    /**
     * 新会话开始前清除旧中断标记。
     *
     * @param projectId 项目 ID
     */
    public void clear(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        flags.put(projectId.trim(), Boolean.FALSE);
    }

    /**
     * 当前线程绑定项目是否已中断。
     *
     * @return true 表示应中止引擎循环
     */
    public boolean isInterrupted() {
        String projectId = currentProjectId.get();
        return isInterrupted(projectId);
    }

    /**
     * 指定项目是否已中断。
     *
     * @param projectId 项目 ID
     * @return true 表示该项目已被用户中断
     */
    public boolean isInterrupted(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(flags.get(projectId.trim()));
    }
}
