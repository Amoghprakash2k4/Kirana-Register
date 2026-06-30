package com.kirana.kiranaregister.Transaction.exception;


/**
 * CurrencyConversionException
 * ---------------------------
 *
 * Thrown when:
 * - FX rate is unavailable
 * - Currency conversion fails
 *
 * This is a runtime exception because
 * it represents a business failure, not a coding error.
 */
public class CurrencyConversionException extends RuntimeException {
    public CurrencyConversionException(String message) {
        super(message);
    }
}
