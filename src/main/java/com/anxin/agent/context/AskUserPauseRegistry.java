package com.anxin.agent.context;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * ask_user 暂停/恢复：CompletableFuture 阻塞 + 跨请求 resume。
 * <p>
 * askId 绑定发起用户，防水平越权 resume。
 */
@Component
public class AskUserPauseRegistry {

    /** askId → 等待回答的 Future */
    private final Map<String, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    /** askId → 发起该次提问的用户 ID */
    private final Map<String, String> askOwner = new ConcurrentHashMap<>();
    /** projectId → 当前 askId（便于中断开联） */
    private final Map<String, String> projectAsk = new ConcurrentHashMap<>();

    /**
     * 登记一次提问并阻塞等待用户回答。
     *
     * @param projectId   项目 ID
     * @param question    问题文本
     * @param ownerUserId 发起会话的用户 ID（resume 时校验）
     * @return askId 与等待结果；超时或中断抛异常
     */
    public WaitHandle beginWait(String projectId, String question, String ownerUserId) {
        if (ownerUserId == null || ownerUserId.isBlank()) {
            throw new IllegalArgumentException("ownerUserId 不能为空");
        }
        String askId = UUID.randomUUID().toString().replace("-", "");
        CompletableFuture<String> future = new CompletableFuture<>();
        pending.put(askId, future);
        askOwner.put(askId, ownerUserId.trim());
        if (projectId != null && !projectId.isBlank()) {
            projectAsk.put(projectId.trim(), askId);
        }
        return new WaitHandle(askId, question, future);
    }

    /**
     * 阻塞直到 resume 或超时。
     *
     * @param handle beginWait 返回的句柄
     * @return 用户提交的回答文本
     * @throws IllegalStateException 超时
     */
    public String awaitAnswer(WaitHandle handle) throws Exception {
        try {
            return handle.future.get(Config.ASK_USER_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            cleanup(handle.askId, null);
            throw new IllegalStateException("ask_user 等待超时 askId=" + handle.askId);
        } finally {
            pending.remove(handle.askId);
            askOwner.remove(handle.askId);
        }
    }

    /**
     * 跨请求恢复：提交用户回答。仅 ask 所属用户可 resume。
     *
     * @return true 若 askId 仍在等待且归属匹配
     * @throws SecurityException 归属不匹配（由上层转 403）
     */
    public boolean resume(String askId, String answer, String currentUserId) {
        if (askId == null || askId.isBlank()) {
            return false;
        }
        String id = askId.trim();
        String owner = askOwner.get(id);
        if (owner == null) {
            CompletableFuture<String> orphan = pending.get(id);
            if (orphan == null) {
                return false;
            }
            // 无 owner 记录的旧等待（不应出现）；拒绝
            return false;
        }
        // 水平越权防护：仅发起 ask_user 的用户可 resume
        if (currentUserId == null || currentUserId.isBlank() || !owner.equals(currentUserId.trim())) {
            throw new SecurityException("无权回答该提问");
        }
        CompletableFuture<String> future = pending.get(id);
        if (future == null) {
            return false;
        }
        boolean ok = future.complete(answer != null ? answer : "");
        if (ok) {
            LogUtils.info("[ask_user] resume askId={} userId={}", askId, currentUserId);
        }
        return ok;
    }

    /**
     * 项目中断时取消挂起的 ask_user。
     */
    public void cancelByProject(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        String askId = projectAsk.remove(projectId.trim());
        if (askId == null) {
            return;
        }
        askOwner.remove(askId);
        CompletableFuture<String> future = pending.remove(askId);
        if (future != null) {
            future.completeExceptionally(new InterruptedException("project interrupted"));
        }
    }

    /**
     * 超时或异常时清理 pending 与 project 映射，避免泄漏。
     */
    private void cleanup(String askId, String projectId) {
        pending.remove(askId);
        askOwner.remove(askId);
        if (projectId != null) {
            projectAsk.remove(projectId);
        }
    }

    /**
     * 一次等待句柄。
     */
    public static final class WaitHandle {
        private final String askId;
        private final String question;
        private final CompletableFuture<String> future;

        WaitHandle(String askId, String question, CompletableFuture<String> future) {
            this.askId = askId;
            this.question = question;
            this.future = future;
        }

        public String getAskId() {
            return askId;
        }

        public String getQuestion() {
            return question;
        }
    }
}
