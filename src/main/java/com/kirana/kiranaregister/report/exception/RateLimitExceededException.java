package com.kirana.kiranaregister.report.exception;

/**
 * RateLimitExceededException
 * --------------------------
 *
 * Thrown when a user exceeds the allowed number of
 * report generation requests within a fixed time window.
 *
 * Purpose:
 * - Protects the reporting system from abuse and spamming.
 * - Prevents excessive Kafka traffic and database load.
 * - Ensures fair usage across all users.
 *
 * Design Notes:
 * - Backed by Redis-based fixed-window rate limiting.
 * - Enforced per user using keys of the form:
 *   rate_limit:report:{userId}
 * - Typically mapped to HTTP 429 (Too Many Requests)
 *   by the GlobalExceptionHandler.
 */
public class RateLimitExceededException extends RuntimeException {

    /**
     * Constructs a new RateLimitExceededException with a user-facing message.
     *
     * @param message Human-readable explanation of the rate limit violation
     */
    public RateLimitExceededException(String message) {
        super(message);
    }
}
