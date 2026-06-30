package com.kirana.kiranaregister.Transaction.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * TransactionResponseDto
 * ----------------------
 *
 * Represents the response sent back to the client
 * after a transaction is created or fetched.
 *
 * This is a read-only view of a transaction.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TransactionResponseDto {

    /** Unique transaction identifier */
    private UUID transactionId;

    /** CREDIT or DEBIT */
    private String type;

    /** Amount as entered by the user */
    private BigDecimal originalAmount;

    /** Currency entered by the user */
    private String originalCurrency;

    /** Converted amount in base currency */
    private BigDecimal convertedAmount;

    /** FX rate used for conversion */
    private BigDecimal fxRate;

    /** Transaction status (SUCCESS / FAILED) */
    private String status;

    /** Timestamp when transaction was created */
    private LocalDateTime createdAt;
}
