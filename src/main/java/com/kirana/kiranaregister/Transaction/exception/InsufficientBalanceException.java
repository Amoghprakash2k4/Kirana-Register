package com.kirana.kiranaregister.Transaction.exception;

/**
 * Thrown when a DEBIT transaction
 * tries to withdraw more money than available.
 */
public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}
