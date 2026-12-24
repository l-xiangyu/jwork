package com.anxin.auth.session;

/**
 * Redis 不可用时抛出；调用方须 fail-closed（拒绝需鉴权请求）。
 */
public class RedisUnavailableException extends RuntimeException {

    /**
     * @param message 说明
     * @param cause   原始异常
     */
    public RedisUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * @param message 说明
     */
    public RedisUnavailableException(String message) {
        super(message);
    }
}
