package com.kirana.kiranaregister.Transaction.repository;

import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Repository
/**
 * TransactionRepository
 * ---------------------
 * JPA repository for TransactionEntity.
 * Responsibilities:
 * - Persist transactions
 * - Fetch transaction records
 * - Run aggregate queries (credits, debits)
 * This repository is heavily used in balance calculation.
 */
public interface TransactionRepository
        extends JpaRepository<TransactionEntity, UUID> {

    /* =========================================================
       TRANSACTION DOMAIN (Balance check – lifetime)
       ========================================================= */
    /**
     * Calculates total CREDIT amount for a user.
     * Used to determine how much money
     * a user has added to their account.
     * @param userId user identifier
     * @return sum of credits (0 if none)
     */
    @Query("""
        SELECT COALESCE(SUM(t.convertedAmount), 0)
        FROM TransactionEntity t
        WHERE t.userId = :userId
          AND t.type = 'CREDIT'
    """)
    BigDecimal totalCredits(@Param("userId") Integer userId);
    /**
     * Calculates total DEBIT amount for a user.
     *
     * Used to determine how much money
     * a user has deducted to their account.
     *
     * @param userId user identifier
     * @return sum of DEBIT (0 if none)
     */
    @Query("""
        SELECT COALESCE(SUM(t.convertedAmount), 0)
        FROM TransactionEntity t
        WHERE t.userId = :userId
          AND t.type = 'DEBIT'
    """)
    BigDecimal totalDebits(@Param("userId") Integer userId);

    /**
     * This is Reporting part
     * gets all the credits based on the user ID, if null add all teh credits in transaction fro admin
     * Similarly gets debit from transactions
     * and calculate netflow
     * @param userId
     * @param from
     * @param to
     * @return
     */

    @Query("""  
        SELECT COALESCE(SUM(t.convertedAmount), 0)
        FROM TransactionEntity t
        WHERE (:userId IS NULL OR t.userId = :userId)
          AND t.type = 'CREDIT'
          AND t.createdAt BETWEEN :from AND :to
    """)
    BigDecimal sumCredits(
            @Param("userId") Integer userId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Query("""
        SELECT COALESCE(SUM(t.convertedAmount), 0)
        FROM TransactionEntity t
        WHERE (:userId IS NULL OR t.userId = :userId)
          AND t.type = 'DEBIT'
          AND t.createdAt BETWEEN :from AND :to
    """)
    BigDecimal sumDebits(
            @Param("userId") Integer userId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );
}
