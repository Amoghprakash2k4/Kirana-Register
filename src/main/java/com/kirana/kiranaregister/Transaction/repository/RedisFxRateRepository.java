package com.kirana.kiranaregister.Transaction.repository;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

@Repository
/**
 * RedisFxRateRepository
 * --------------------
 *
 * Redis-based implementation of FxRateRepository.
 *
 * Responsibilities:
 * - Store FX rates in Redis for fast access
 * - Reduce calls to external FX providers
 *
 * Why Redis?
 * - FX rates change infrequently
 * - Reads are very frequent
 * - Redis gives sub-millisecond access time
 */
public class RedisFxRateRepository implements FxRateRepository {

    private static final Duration TTL = Duration.ofMinutes(5);

    private final RedisTemplate<String, BigDecimal> redisTemplate;
    /**
     * Redis template used to store FX rates.
     *
     * Key format:
     * fx_rate:USD
     *
     * Value:
     * BigDecimal FX rate
     */
    public RedisFxRateRepository(RedisTemplate<String, BigDecimal> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private String key(String from, String to) {
        return "fx_rate:" + from + "_" + to;
    }

    /**
     * Fetches FX rate from Redis.
     *
     * If rate is missing:
     * - This method returns null
     * - The service layer decides what to do next
     *
     * @param from ISO currency code
     * @return FX rate or null if not found
     */
    @Override
    public Optional<BigDecimal> getFxRate(String from, String to) {
        return Optional.ofNullable(
                redisTemplate.opsForValue().get(key(from, to))
        );
    }

    @Override
    public void saveFxRate(String from, String to, BigDecimal rate) {
        redisTemplate.opsForValue().set(
                key(from, to),
                rate,
                TTL
        );
    }
}
