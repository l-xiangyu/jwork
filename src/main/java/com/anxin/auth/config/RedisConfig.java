package com.anxin.auth.config;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * 显式 Redis 连接（与 {@link Config} / application.yml 环境变量对齐）。
 * 启动日志只打印 host/port/db/是否配置了密码，不打印密码本身。
 */
@Configuration
public class RedisConfig {

    /**
     * Lettuce 连接工厂：主机/端口/库号/密码均来自 {@link Config}。
     *
     * @return Redis 连接工厂
     */
    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration standalone = new RedisStandaloneConfiguration();
        standalone.setHostName(Config.REDIS_HOST);
        standalone.setPort(Config.REDIS_PORT);
        standalone.setDatabase(Config.REDIS_DB);
        boolean hasPassword = Config.REDIS_PASSWORD != null && !Config.REDIS_PASSWORD.isEmpty();
        if (hasPassword) {
            // 仅配置存在时设置密码，避免空串覆盖
            standalone.setPassword(RedisPassword.of(Config.REDIS_PASSWORD));
        }
        LettuceClientConfiguration client = LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofSeconds(3))
                .build();
        // 启动可观测性：不打印密码明文
        LogUtils.info("[redis] connect host={} port={} db={} passwordConfigured={} keyPrefix={}",
                Config.REDIS_HOST, Config.REDIS_PORT, Config.REDIS_DB, hasPassword, Config.REDIS_KEY_PREFIX);
        return new LettuceConnectionFactory(standalone, client);
    }

    /**
     * 字符串 RedisTemplate，供会话 / 限流 / OTP 等使用。
     *
     * @param redisConnectionFactory 连接工厂
     * @return StringRedisTemplate
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(LettuceConnectionFactory redisConnectionFactory) {
        return new StringRedisTemplate(redisConnectionFactory);
    }
}
