package com.anxin.agent.engine;

/**
 * LLM/工具错误分类（6 类）。
 */
public final class ErrorClassifier {

    public enum ErrorType {
        RATE_LIMIT,
        AUTH,
        TIMEOUT,
        SERVER,
        CONTEXT_LENGTH,
        UNKNOWN
    }

    /** 工具不可实例化 */
    private ErrorClassifier() {
    }

    /**
     * 根据异常与消息文本分类。
     *
     * @param error 捕获的异常
     * @return 六类之一
     */
    public static ErrorType classify(Throwable error) {
        if (error == null) {
            return ErrorType.UNKNOWN;
        }
        String msg = (error.getMessage() != null ? error.getMessage() : "") + " " + error.getClass().getSimpleName();
        String lower = msg.toLowerCase();
        if (containsAny(lower, "429", "rate limit", "too many requests", "rpm")) {
            return ErrorType.RATE_LIMIT;
        }
        if (containsAny(lower, "401", "403", "unauthorized", "invalid api key", "authentication")) {
            return ErrorType.AUTH;
        }
        if (containsAny(lower, "timeout", "timed out", "deadline")) {
            return ErrorType.TIMEOUT;
        }
        if (containsAny(lower, "context length", "context_length", "maximum context", "too many tokens", "token limit")) {
            return ErrorType.CONTEXT_LENGTH;
        }
        if (containsAny(lower, "500", "502", "503", "504", "server error", "internal error")) {
            return ErrorType.SERVER;
        }
        return ErrorType.UNKNOWN;
    }

    /**
     * AUTH / CONTEXT_LENGTH 一般不可靠重试。
     *
     * @return true 表示引擎可退避后重试
     */
    public static boolean isRetryable(ErrorType type) {
        return type == ErrorType.RATE_LIMIT
                || type == ErrorType.TIMEOUT
                || type == ErrorType.SERVER
                || type == ErrorType.UNKNOWN;
    }

    /**
     * @param attempt 当前重试次数（从 0 起）
     * @return 建议 sleep 毫秒数，上限 60s
     */
    public static long backoffMs(int attempt) {
        int safe = Math.max(0, Math.min(attempt, 10));
        long ms = 500L * (1L << safe);
        return Math.min(ms, 60_000L);
    }

    /** 在消息文本中匹配任一关键词 */
    private static boolean containsAny(String text, String... keys) {
        for (String k : keys) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
