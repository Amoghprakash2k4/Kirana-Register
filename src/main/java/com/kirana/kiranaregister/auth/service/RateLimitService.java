package com.kirana.kiranaregister.auth.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import java.time.Duration;

@Service
@RequiredArgsConstructor
/**
 * RateLimitService
 * ----------------
 *
 * Service layer responsible for enforcing rate limiting
 * on authentication requests.
 *
 * Responsibilities:
 * - Track request counts per identifier (username or IP) using Redis
 * - Enforce fixed-window rate limiting policy
 * - Increment observability metrics for blocked requests
 */
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;
    private final MeterRegistry meterRegistry;

    private static final int MAX_ATTEMPTS = 4;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private Counter authRateLimitBlockedCounter;

    @PostConstruct
    void initMetrics() {
        this.authRateLimitBlockedCounter = Counter.builder("rate_limit_blocked_total")
                .description("Total number of auth requests blocked by rate limiter")
                .tag("type", "auth")
                .register(meterRegistry);
    }

    /**
     * @param identifier username or IP
     * @return true if allowed, false if blocked
     */

    /**
     * Checks if the given identifier is allowed to proceed based on rate limiting.
     *
     * @param identifier
     * @return
     */
    /**
     * Checks if the given identifier is allowed to proceed based on rate limiting.
     *
     * @param identifier Username or IP address
     * @return true if allowed, false if blocked
     */
    public boolean isAllowed(String identifier) {
        String key = "rate_limit:auth:" + identifier;

        Long count = redisTemplate.opsForValue().increment(key);

        if (count != null && count == 1) {
            redisTemplate.expire(key, WINDOW);
        }

        if (count != null && count > MAX_ATTEMPTS) {
            authRateLimitBlockedCounter.increment();
            return false;
        }

        return true;
    }
}
