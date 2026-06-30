package com.kirana.kiranaregister.Transaction.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions", indexes = {
        // 1. Critical for Balance Check: Filters by User + Type (Credit/Debit)
        @Index(name = "idx_user_type", columnList = "user_id, type"),

        // 2. Useful for Reporting: Filters by User + Date Range
        @Index(name = "idx_user_date", columnList = "user_id, created_at")
})
@Getter
@Setter
@NoArgsConstructor
public class TransactionEntity {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "type", nullable = false)
    private String type;

    @Positive
    @Column(name = "original_amount", nullable = false)
    private BigDecimal originalAmount;

    @NotNull
    @Column(name = "original_currency", nullable = false)
    private String originalCurrency;

    @Column(name = "converted_amount", nullable = false)
    private BigDecimal convertedAmount;

    @Column(name = "fx_rate", nullable = false)
    private BigDecimal fxRate;

    @Column(name = "description")
    private String description;

    @Column(name = "status")
    private String status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.status = "SUCCESS";
    }
}