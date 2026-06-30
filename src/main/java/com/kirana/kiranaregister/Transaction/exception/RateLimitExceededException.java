package com.kirana.kiranaregister.Transaction.exception;
/**
 * Thrown when a user exceeds
 * the allowed number of requests per minute.
 */

public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException(String message) {
        super(message);
    }
}