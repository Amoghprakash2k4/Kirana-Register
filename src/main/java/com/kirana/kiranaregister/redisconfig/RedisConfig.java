package com.kirana.kiranaregister.redisconfig;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.math.BigDecimal;

/**
 * RedisConfig (Shared Infrastructure Config)
 * -----------------------------------------
 *
 * Central place where we configure how our application talks to Redis.
 *
 * Why this exists:
 * - Redis is shared infrastructure across modules:
 *   1. Transaction Module → FX rate cache, rate limiting
 *   2. Reporting Module   → rate limiting
 *   3. Auth Module        → refresh tokens, rate limiting (future)
 *
 * Instead of creating Redis objects everywhere,
 * we define them once here and let Spring inject them.
 */
@Configuration
public class RedisConfig {

    /**
     * RedisTemplate for storing non-string values (BigDecimal in our case).
     *
     * Used when:
     * - We need to store numeric or structured data
     * - Example: FX rates or amounts
     *
     * Key   -> String
     * Value -> BigDecimal (stored as JSON)
     */
    @Bean
    public RedisTemplate<String, BigDecimal> redisTemplate(
            RedisConnectionFactory factory
    ) {
        RedisTemplate<String, BigDecimal> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // Human-readable string keys
        template.setKeySerializer(new StringRedisSerializer());

        // JSON serialization for values
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());

        return template;
    }

    /**
     * StringRedisTemplate
     * -------------------
     *
     * Used for very simple Redis operations:
     * - Counters
     * - Rate limiting
     * - Flags
     *
     * Example use cases:
     * rate_limit:txn:123    -> 5
     * rate_limit:report:42 -> 2
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(
            RedisConnectionFactory factory
    ) {
        return new StringRedisTemplate(factory);
    }
}
