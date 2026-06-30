package com.kirana.kiranaregister.transaction.repository;

import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import com.kirana.kiranaregister.Transaction.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The type Transaction repository test.
 */
@DataJpaTest
class TransactionRepositoryTest {

    @Autowired
    private TransactionRepository transactionRepository;

    /**
     * Total credits should sum only credits for specific user.
     */
    @Test
    void totalCredits_ShouldSumOnlyCreditsForSpecificUser() {
        // 1. Arrange
        createTransaction(1, "CREDIT", new BigDecimal("100.00")); // User 1
        createTransaction(1, "CREDIT", new BigDecimal("50.00"));  // User 1
        createTransaction(1, "DEBIT", new BigDecimal("20.00"));   // User 1 (Ignore)
        createTransaction(2, "CREDIT", new BigDecimal("500.00")); // User 2 (Ignore)

        // 2. Act
        BigDecimal total = transactionRepository.totalCredits(1);

        // 3. Assert
        // 100 + 50 = 150
        assertThat(total).isEqualByComparingTo(new BigDecimal("150.00"));
    }

    /**
     * Total debits should return zero when no debits exist.
     */
    @Test
    void totalDebits_ShouldReturnZero_WhenNoDebitsExist() {
        // 1. Arrange
        createTransaction(1, "CREDIT", new BigDecimal("100.00"));

        // 2. Act
        BigDecimal total = transactionRepository.totalDebits(1);

        // 3. Assert
        assertThat(total).isEqualByComparingTo(BigDecimal.ZERO);
    }

    /**
     * Sum credits should filter by date range.
     */
    @Test
    void sumCredits_ShouldFilterByDateRange() {
        // 1. Arrange
        LocalDateTime now = LocalDateTime.now();

        // Old transaction (Yesterday)
        TransactionEntity t1 = createTransaction(1, "CREDIT", new BigDecimal("10.00"));
        t1.setCreatedAt(now.minusDays(1));
        transactionRepository.save(t1);

        // Recent transaction (Today)
        TransactionEntity t2 = createTransaction(1, "CREDIT", new BigDecimal("20.00"));
        t2.setCreatedAt(now); // Default is now, but being explicit
        transactionRepository.save(t2);

        // Future transaction (Tomorrow)
        TransactionEntity t3 = createTransaction(1, "CREDIT", new BigDecimal("30.00"));
        t3.setCreatedAt(now.plusDays(1));
        transactionRepository.save(t3);

        // 2. Act (Filter for TODAY only)
        BigDecimal result = transactionRepository.sumCredits(
                1,
                now.minusHours(1),
                now.plusHours(1)
        );

        // 3. Assert (Only 20.00 should be included)
        assertThat(result).isEqualByComparingTo(new BigDecimal("20.00"));
    }

    // Helper to quickly create and save an entity
    private TransactionEntity createTransaction(Integer userId, String type, BigDecimal amount) {
        TransactionEntity entity = new TransactionEntity();
        entity.setUserId(userId);
        entity.setType(type);
        entity.setConvertedAmount(amount); // This is what the query sums
        entity.setOriginalAmount(amount);
        entity.setOriginalCurrency("USD");
        entity.setFxRate(BigDecimal.ONE);
        entity.setStatus("SUCCESS");
        return transactionRepository.save(entity);
    }
}