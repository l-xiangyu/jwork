package com.anxin.auth.session;

import com.anxin.config.Config;
import tools.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

/**
 * Redis 会话：签发 / 校验 / 删除。
 * <p>
 * Key 约定：
 * <ul>
 *   <li>{@code {prefix}auth:session:{sessionId}} → SessionPayload JSON</li>
 *   <li>{@code {prefix}auth:user-sessions:{userId}} → SET sessionId（改密/禁用踢光）</li>
 * </ul>
 */
@Service
public class SessionService {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /**
     * @param redis         Redis
     * @param objectMapper  JSON 序列化
     */
    public SessionService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    /** 会话详情 key：auth:session:{sessionId} */
    private String sessionKey(String sessionId) {
        return Config.REDIS_KEY_PREFIX + "auth:session:" + normalize(sessionId);
    }

    /** 用户会话索引 key：auth:user-sessions:{userId}（SET） */
    private String userSessionsKey(String userId) {
        return Config.REDIS_KEY_PREFIX + "auth:user-sessions:" + normalize(userId);
    }

    /** 清洗 key 片段，避免注入特殊字符 */
    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[^a-zA-Z0-9_\\-:.]", "");
    }

    /**
     * 登录换发新会话（防固定）。
     *
     * @param userId   用户 ID
     * @param username 登录名
     * @param role     会话角色
     * @return 新 sessionId
     * @throws RedisUnavailableException Redis 写入失败
     */
    public String createSession(String userId, String username, String role) {
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        SessionPayload payload = new SessionPayload(userId, username, role, System.currentTimeMillis());
        try {
            String json = objectMapper.writeValueAsString(payload);
            Duration ttl = Duration.ofSeconds(Config.AUTH_SESSION_TTL_SECONDS);
            // 会话正文
            redis.opsForValue().set(sessionKey(sessionId), json, ttl);
            // 用户侧索引，便于踢光全部会话
            redis.opsForSet().add(userSessionsKey(userId), sessionId);
            redis.expire(userSessionsKey(userId), ttl);
            return sessionId;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 写入会话失败", e);
        }
    }

    /**
     * 校验会话；不存在返回 null。Redis 异常 → {@link RedisUnavailableException}。
     *
     * @param sessionId 会话 ID
     * @return 载荷或 null
     */
    public SessionPayload getSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(sessionKey(sessionId));
            if (json == null || json.isBlank()) {
                return null;
            }
            // 滑动续期：活跃请求延长 TTL
            redis.expire(sessionKey(sessionId), Duration.ofSeconds(Config.AUTH_SESSION_TTL_SECONDS));
            return objectMapper.readValue(json, SessionPayload.class);
        } catch (RedisUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 读取会话失败", e);
        }
    }

    /**
     * 删除单个会话（登出）。
     *
     * @param sessionId 会话 ID
     * @param userId    用户 ID（用于从索引 SET 移除）
     */
    public void deleteSession(String sessionId, String userId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            redis.delete(sessionKey(sessionId));
            if (userId != null && !userId.isBlank()) {
                redis.opsForSet().remove(userSessionsKey(userId), sessionId);
            }
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 删除会话失败", e);
        }
    }

    /**
     * 踢光某用户全部会话（禁用 / 改密 / 重置密码时调用）。
     *
     * @param userId 用户 ID
     */
    public void deleteAllSessionsForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        try {
            Set<String> ids = redis.opsForSet().members(userSessionsKey(userId));
            if (ids != null) {
                for (String id : ids) {
                    redis.delete(sessionKey(id));
                }
            }
            redis.delete(userSessionsKey(userId));
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 踢会话失败", e);
        }
    }
}
