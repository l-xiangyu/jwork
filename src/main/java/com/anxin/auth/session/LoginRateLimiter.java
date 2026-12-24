package com.anxin.auth.session;

import com.anxin.config.Config;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录失败锁定 + IP 限流（Redis）。
 * <p>
 * 配置名：{@code JAI_AUTH_LOGIN_MAX_FAILURES} /
 * {@code JAI_AUTH_LOGIN_LOCK_SECONDS} / {@code JAI_AUTH_LOGIN_RATE_LIMIT_PER_MINUTE}
 */
@Service
public class LoginRateLimiter {

    private final StringRedisTemplate redis;

    /** @param redis Redis */
    public LoginRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 失败计数 key：auth:login:fail:{username} */
    private String failKey(String username) {
        return Config.REDIS_KEY_PREFIX + "auth:login:fail:" + normalize(username);
    }

    /** 账号锁定 key：auth:login:lock:{username} */
    private String lockKey(String username) {
        return Config.REDIS_KEY_PREFIX + "auth:login:lock:" + normalize(username);
    }

    /** 最近一次登录失败来源 IP（解除锁定时一并清该 IP 限流） */
    private String failIpKey(String username) {
        return Config.REDIS_KEY_PREFIX + "auth:login:fail-ip:" + normalize(username);
    }

    /** IP 限流 key：auth:login:rl:{ip} */
    private String rlKey(String ip) {
        return Config.REDIS_KEY_PREFIX + "auth:login:rl:" + normalize(ip);
    }

    /** 清洗 key 片段 */
    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase().replaceAll("[^a-z0-9_\\-:.@]", "_");
    }

    /**
     * IP 限流：超限返回 true（应拒绝）。
     *
     * @param ip 客户端 IP
     * @return true 表示已超限
     */
    public boolean isIpRateLimited(String ip) {
        try {
            String key = rlKey(ip == null ? "unknown" : ip);
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                // 首计时设定 1 分钟窗口
                redis.expire(key, Duration.ofMinutes(1));
            }
            return count != null && count > Config.AUTH_LOGIN_RATE_LIMIT_PER_MINUTE;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 限流失败", e);
        }
    }

    /**
     * 用户名是否处于锁定。
     *
     * @param username 登录名
     * @return true 表示已锁定
     */
    public boolean isLocked(String username) {
        try {
            Boolean has = redis.hasKey(lockKey(username));
            return Boolean.TRUE.equals(has);
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 读锁定失败", e);
        }
    }

    /**
     * 记录一次失败；达到阈值则锁定。同时记下失败来源 IP，便于人工解除时清 IP 限流。
     *
     * @param username 登录名
     * @param ip       失败来源 IP
     */
    public void recordFailure(String username, String ip) {
        try {
            String fk = failKey(username);
            Long count = redis.opsForValue().increment(fk);
            if (count != null && count == 1L) {
                redis.expire(fk, Duration.ofSeconds(Config.AUTH_LOGIN_LOCK_SECONDS));
            }
            if (ip != null && !ip.isBlank()) {
                // 记住失败来源 IP，人工「解除锁定」时可一并清 rl:{ip}
                redis.opsForValue().set(failIpKey(username), ip.trim(),
                        Config.AUTH_LOGIN_LOCK_SECONDS, TimeUnit.SECONDS);
            }
            if (count != null && count >= Config.AUTH_LOGIN_MAX_FAILURES) {
                // 达到阈值：写 lock 键并清 fail 计数
                redis.opsForValue().set(lockKey(username), "1",
                        Config.AUTH_LOGIN_LOCK_SECONDS, TimeUnit.SECONDS);
                redis.delete(fk);
            }
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 记失败次数失败", e);
        }
    }

    /**
     * 登录成功：仅清账号失败/锁定（IP 限流自然过期即可，成功登录不必清全站 IP）。
     *
     * @param username 登录名
     */
    public void clearFailures(String username) {
        try {
            redis.delete(failKey(username));
            redis.delete(lockKey(username));
            redis.delete(failIpKey(username));
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 清失败计数失败", e);
        }
    }

    /**
     * 人工解除：清账号失败/锁定，并清相关 IP 限流。
     *
     * @param username 登录名
     * @param extraIps 额外要清的 IP（如库中 lastLoginIp、当前操作者 IP）
     */
    public void clearAllLoginThrottle(String username, String... extraIps) {
        try {
            Set<String> ips = new LinkedHashSet<>();
            String remembered = redis.opsForValue().get(failIpKey(username));
            if (remembered != null && !remembered.isBlank()) {
                ips.add(remembered.trim());
            }
            if (extraIps != null) {
                for (String ip : extraIps) {
                    if (ip != null && !ip.isBlank()) {
                        ips.add(ip.trim());
                    }
                }
            }
            redis.delete(failKey(username));
            redis.delete(lockKey(username));
            redis.delete(failIpKey(username));
            // 清收集到的 IP 对应限流键 auth:login:rl:{ip}
            for (String ip : ips) {
                redis.delete(rlKey(ip));
            }
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 解除登录限制失败", e);
        }
    }
}
