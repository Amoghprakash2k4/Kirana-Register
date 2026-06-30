package com.kirana.kiranaregister.Transaction.exception;
/**
 * Thrown when a transaction request
 * violates validation or business rules.
 */
public class InvalidTransactionException extends RuntimeException {
    public InvalidTransactionException(String message) {
        super(message);
    }
}

