package com.kirana.kiranaregister.Transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 *
 * Represents the incoming request payload
 * when a user wants to create a transaction.
 *
 * This class:
 * - Defines what data the API expects
 * - Enforces basic validation rules
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequestDto {

    /**
     * Transaction type.
     *
     * Allowed values:
     * - CREDIT
     * - DEBIT
     */
    @NotBlank(message = "Transaction type is required")
    private String type;

    /**
     * Amount entered by the user.
     *
     * Rules:
     * - Cannot be null
     * - Must be greater than 0
     */
    @NotNull(message = "Amount is required")
    @DecimalMin(
            value = "0.01",
            inclusive = true,
            message = "Amount must be greater than 0"
    )
    private BigDecimal amount;

    /**
     * Currency code in ISO-4217 format. accessed from the api
     *
     * Examples:
     * - INR
     * - USD
     * - EUR
     */
    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 3, message = "Currency must be 3 letters")
    private String currency;

    /**
     * Optional description for the transaction.
     * Example: "Groceries", "Salary", "Rent"
     */
    private String description;
}

