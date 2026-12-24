package com.anxin.auth.session;

import com.anxin.config.Config;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 注册 / 发码限流（IP、邮箱、全局）。
 */
@Service
public class RegisterRateLimiter {

    private final StringRedisTemplate redis;

    /** @param redis Redis */
    public RegisterRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 清洗 key 片段（邮箱/IP） */
    private static String norm(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase().replaceAll("[^a-z0-9_\\-:.@]", "_");
    }

    /**
     * 小时窗口计数限流。
     *
     * @param key   Redis key
     * @param limit 上限
     * @param msg   超限提示
     */
    private void incrHourly(String key, int limit, String msg) {
        try {
            Long n = redis.opsForValue().increment(key);
            if (n != null && n == 1L) {
                redis.expire(key, Duration.ofHours(1));
            }
            if (n != null && n > limit) {
                throw new com.anxin.framework.web.exception.ServiceException(429, msg);
            }
        } catch (com.anxin.framework.web.exception.ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 注册限流失败", e);
        }
    }

    /**
     * 分钟窗口计数限流。
     *
     * @param key   Redis key
     * @param limit 上限
     * @param msg   超限提示
     */
    private void incrMinute(String key, int limit, String msg) {
        try {
            Long n = redis.opsForValue().increment(key);
            if (n != null && n == 1L) {
                redis.expire(key, Duration.ofMinutes(1));
            }
            if (n != null && n > limit) {
                throw new com.anxin.framework.web.exception.ServiceException(429, msg);
            }
        } catch (com.anxin.framework.web.exception.ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 注册限流失败", e);
        }
    }

    /**
     * 发验证码限流：IP 小时、邮箱小时、同邮箱 60 秒冷却。
     *
     * @param ip    客户端 IP
     * @param email 目标邮箱
     */
    public void checkSendCode(String ip, String email) {
        // auth:send:ip:{ip} 小时上限
        incrHourly(Config.REDIS_KEY_PREFIX + "auth:send:ip:" + norm(ip),
                Config.AUTH_SEND_CODE_IP_HOURLY, "发送过于频繁，请稍后再试");
        // auth:send:email:{email} 小时上限
        incrHourly(Config.REDIS_KEY_PREFIX + "auth:send:email:" + norm(email),
                Config.AUTH_SEND_CODE_EMAIL_HOURLY, "该邮箱发送过于频繁，请稍后再试");
        // 同邮箱冷却：60 秒内不可重复发
        try {
            String cool = Config.REDIS_KEY_PREFIX + "auth:send:cool:" + norm(email);
            Boolean ok = redis.opsForValue().setIfAbsent(cool, "1", Duration.ofSeconds(60));
            if (Boolean.FALSE.equals(ok)) {
                throw new com.anxin.framework.web.exception.ServiceException(429, "请稍后再发送验证码");
            }
        } catch (com.anxin.framework.web.exception.ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 发码冷却失败", e);
        }
    }

    /**
     * 提交注册限流：IP 小时 + 全局每分钟。
     *
     * @param ip 客户端 IP
     */
    public void checkRegister(String ip) {
        incrHourly(Config.REDIS_KEY_PREFIX + "auth:reg:ip:" + norm(ip),
                Config.AUTH_REGISTER_IP_HOURLY, "注册过于频繁，请稍后再试");
        incrMinute(Config.REDIS_KEY_PREFIX + "auth:reg:global",
                Config.AUTH_REGISTER_GLOBAL_PER_MINUTE, "系统繁忙，请稍后再试");
    }
}
