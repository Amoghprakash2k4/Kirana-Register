package com.kirana.kiranaregister.auth.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry; // Import this
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The type Rate limit service test.
 */
@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    // Use a REAL registry instead of a Mock to avoid stubbing errors
    private SimpleMeterRegistry meterRegistry;

    private RateLimitService rateLimitService;

    /**
     * Sets up.
     */
    @BeforeEach
    void setUp() {
        // 1. Instantiate the real in-memory registry
        meterRegistry = new SimpleMeterRegistry();

        // 2. Mock the Redis chain
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        // 3. Inject dependencies manually
        rateLimitService = new RateLimitService(redisTemplate, meterRegistry);

        // 4. Manually trigger initMetrics (since @PostConstruct doesn't run in unit tests)
        rateLimitService.initMetrics();
    }

    /**
     * Is allowed first request returns true.
     */
    @Test
    void isAllowed_firstRequest_returnsTrue() {
        String ip = "127.0.0.1";

        // Mock Redis: returns 1 (first attempt)
        when(valueOperations.increment("rate_limit:auth:" + ip)).thenReturn(1L);

        boolean allowed = rateLimitService.isAllowed(ip);

        assertTrue(allowed);
        // Verify Redis expiration was set
        verify(redisTemplate).expire(eq("rate_limit:auth:" + ip), any(Duration.class));

        // Verify metric was NOT incremented
        assertEquals(0.0, meterRegistry.get("rate_limit_blocked_total").counter().count());
    }

    /**
     * Is allowed limit exceeded returns false.
     */
    @Test
    void isAllowed_limitExceeded_returnsFalse() {
        String ip = "127.0.0.1";

        // Mock Redis: returns 5 (Limit is 4)
        when(valueOperations.increment("rate_limit:auth:" + ip)).thenReturn(5L);

        boolean allowed = rateLimitService.isAllowed(ip);

        assertFalse(allowed);

        // Verify metric WAS incremented using the real registry
        assertEquals(1.0, meterRegistry.get("rate_limit_blocked_total").counter().count());
    }

    /**
     * Is allowed within limit returns true.
     */
    @Test
    void isAllowed_withinLimit_returnsTrue() {
        String ip = "127.0.0.1";

        // Mock Redis: returns 4 (Exactly on limit)
        when(valueOperations.increment("rate_limit:auth:" + ip)).thenReturn(4L);

        boolean allowed = rateLimitService.isAllowed(ip);

        assertTrue(allowed);

        // Verify metric was NOT incremented
        assertEquals(0.0, meterRegistry.get("rate_limit_blocked_total").counter().count());
    }
}