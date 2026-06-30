package com.kirana.kiranaregister.Transaction.dao;

import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * TransactionDao
 * --------------
 *
 * Data Access Object responsible for all persistence and
 * aggregation operations on TransactionEntity.
 *
 * Responsibilities:
 * - Persist and retrieve transactions
 * - Compute user balances (credits, debits)
 * - Aggregate transactional data for reporting
 *
 * Design Notes:
 * - Uses JPA EntityManager directly instead of Spring Data repositories.
 * - Provides a thin abstraction over JPQL queries.
 * - Ensures precision-safe monetary aggregation using BigDecimal.
 *
 * IMPORTANT:
 * - This DAO does NOT contain business logic.
 * - All validation, authorization, and concurrency control
 *   are enforced in the service layer.
 */
@Repository
@RequiredArgsConstructor
public class TransactionDao {

    /**
     * JPA EntityManager used for all persistence and query operations.
     */
    @PersistenceContext
    private final EntityManager entityManager;

    // ================= BASIC CRUD =================

    /**
     * Persists or updates a TransactionEntity.
     *
     * Behavior:
     * - If the entity has no ID → persist (new record)
     * - If the entity has an ID → merge (update existing record)
     *
     * @param transaction Transaction entity to persist
     * @return The persisted or merged transaction entity
     */
    @Transactional
    public TransactionEntity save(TransactionEntity transaction) {
        if (transaction.getId() == null) {
            entityManager.persist(transaction);
            return transaction;
        } else {
            return entityManager.merge(transaction);
        }
    }

    /**
     * Fetches a transaction by its unique identifier.
     *
     * @param id UUID of the transaction
     * @return Optional containing the transaction if found, otherwise empty
     */
    public Optional<TransactionEntity> findById(UUID id) {
        TransactionEntity entity = entityManager.find(TransactionEntity.class, id);
        return Optional.ofNullable(entity);
    }

    // ================= BALANCE AGGREGATION =================

    /**
     * Computes the total credited amount for a user.
     *
     * @param userId ID of the user
     * @return Total credited amount in base currency (INR)
     */
    public BigDecimal getTotalCredits(Integer userId) {
        BigDecimal result = entityManager.createQuery(
                        """
                        SELECT COALESCE(SUM(t.convertedAmount), 0)
                        FROM TransactionEntity t
                        WHERE t.userId = :userId AND t.type = 'CREDIT'
                        """,
                        BigDecimal.class
                )
                .setParameter("userId", userId)
                .getSingleResult();

        return result != null ? result : BigDecimal.ZERO;
    }

    /**
     * Computes the total debited amount for a user.
     *
     * @param userId ID of the user
     * @return Total debited amount in base currency (INR)
     */
    public BigDecimal getTotalDebits(Integer userId) {
        BigDecimal result = entityManager.createQuery(
                        """
                        SELECT COALESCE(SUM(t.convertedAmount), 0)
                        FROM TransactionEntity t
                        WHERE t.userId = :userId AND t.type = 'DEBIT'
                        """,
                        BigDecimal.class
                )
                .setParameter("userId", userId)
                .getSingleResult();

        return result != null ? result : BigDecimal.ZERO;
    }

    // ================= REPORTING AGGREGATION =================

    /**
     * Computes the total credited amount for a user
     * within a given date range.
     *
     * Used by:
     * - Reporting Kafka consumers
     *
     * @param userId ID of the user
     * @param from   Start timestamp (inclusive)
     * @param to     End timestamp (inclusive)
     * @return Total credited amount in base currency (INR)
     */
    public BigDecimal getSumCredits(Integer userId, LocalDateTime from, LocalDateTime to) {
        BigDecimal result = entityManager.createQuery(
                        """
                        SELECT COALESCE(SUM(t.convertedAmount), 0)
                        FROM TransactionEntity t
                        WHERE t.userId = :userId
                          AND t.type = 'CREDIT'
                          AND t.createdAt BETWEEN :from AND :to
                        """,
                        BigDecimal.class
                )
                .setParameter("userId", userId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();

        return result != null ? result : BigDecimal.ZERO;
    }

    /**
     * Computes the total debited amount for a user
     * within a given date range.
     *
     * Used by:
     * - Reporting Kafka consumers
     *
     * @param userId ID of the user
     * @param from   Start timestamp (inclusive)
     * @param to     End timestamp (inclusive)
     * @return Total debited amount in base currency (INR)
     */
    public BigDecimal getSumDebits(Integer userId, LocalDateTime from, LocalDateTime to) {
        BigDecimal result = entityManager.createQuery(
                        """
                        SELECT COALESCE(SUM(t.convertedAmount), 0)
                        FROM TransactionEntity t
                        WHERE t.userId = :userId
                          AND t.type = 'DEBIT'
                          AND t.createdAt BETWEEN :from AND :to
                        """,
                        BigDecimal.class
                )
                .setParameter("userId", userId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();

        return result != null ? result : BigDecimal.ZERO;
    }
}
