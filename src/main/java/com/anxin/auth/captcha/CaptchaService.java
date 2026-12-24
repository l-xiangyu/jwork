package com.anxin.auth.captcha;

import com.anxin.auth.session.RedisUnavailableException;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 页面验证码：算术题（发邮件前必过）。答案存 Redis，一次性消费。
 */
@Service
public class CaptchaService {

    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    /** @param redis Redis */
    public CaptchaService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 验证码答案 key：auth:captcha:{captchaId} */
    private String key(String captchaId) {
        return Config.REDIS_KEY_PREFIX + "auth:captcha:" + normalize(captchaId);
    }

    /** 清洗 captchaId，避免非法字符进入 Redis key */
    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[^a-zA-Z0-9_\\-]", "");
    }

    /**
     * 签发算术验证码。
     *
     * @return captchaId + question（如 {@code 3 + 5 = ?}）
     */
    public Map<String, String> issue() {
        int a = 1 + random.nextInt(9);
        int b = 1 + random.nextInt(9);
        boolean plus = random.nextBoolean();
        int answer = plus ? a + b : Math.max(a, b) - Math.min(a, b);
        String question = plus
                ? a + " + " + b + " = ?"
                : Math.max(a, b) + " - " + Math.min(a, b) + " = ?";
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        try {
            // 只存答案，不存题目；TTL 到期自动失效
            redis.opsForValue().set(key(captchaId), String.valueOf(answer),
                    Duration.ofSeconds(Config.AUTH_CAPTCHA_TTL_SECONDS));
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 写验证码失败", e);
        }
        Map<String, String> data = new LinkedHashMap<>();
        data.put("captchaId", captchaId);
        data.put("question", question);
        data.put("ttlSeconds", String.valueOf(Config.AUTH_CAPTCHA_TTL_SECONDS));
        return data;
    }

    /**
     * 校验并消费验证码（一次性）。
     *
     * @param captchaId   验证码 ID
     * @param captchaCode 用户输入答案
     * @throws ServiceException 未填 / 失效 / 错误
     */
    public void verifyAndConsume(String captchaId, String captchaCode) {
        if (captchaId == null || captchaId.isBlank() || captchaCode == null || captchaCode.isBlank()) {
            throw new ServiceException(400, "请完成验证码");
        }
        String id = captchaId.trim();
        String expect;
        try {
            expect = redis.opsForValue().get(key(id));
            // 无论对错先删除，防止暴力重试同一 ID
            redis.delete(key(id));
        } catch (Exception e) {
            throw new RedisUnavailableException("Redis 读验证码失败", e);
        }
        if (expect == null || expect.isBlank()) {
            throw new ServiceException(400, "验证码已失效，请刷新");
        }
        if (!expect.equals(captchaCode.trim())) {
            throw new ServiceException(400, "验证码错误");
        }
    }
}
