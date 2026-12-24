package com.anxin.agent.engine;

import com.anxin.config.Config;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 全局滑动窗口 RPM 限流：超限阻塞等待，不拒绝。
 */
@Component
public class RateLimiter {

    private final Deque<Long> window = new ArrayDeque<>();

    /**
     * 获取一次调用资格；超限则 sleep 直到窗口腾出。
     */
    public void acquire() throws InterruptedException {
        int limit = Math.max(1, Config.RPM_LIMIT);
        while (true) {
            long waitMs;
            synchronized (window) {
                long now = System.currentTimeMillis();
                prune(now);
                if (window.size() < limit) {
                    window.addLast(now);
                    return;
                }
                Long oldest = window.peekFirst();
                waitMs = oldest == null ? 50L : Math.max(50L, 60_000L - (now - oldest) + 5L);
            }
            Thread.sleep(Math.min(waitMs, 1000L));
        }
    }

    /**
     * 清理 60 秒窗口外的过期时间戳。
     */
    private void prune(long now) {
        while (!window.isEmpty()) {
            Long t = window.peekFirst();
            if (t == null || now - t < 60_000L) {
                break;
            }
            window.removeFirst();
        }
    }
}
