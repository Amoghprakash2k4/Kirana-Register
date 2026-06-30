package com.kirana.kiranaregister.transaction.dao;

import com.kirana.kiranaregister.Transaction.dao.TransactionDao;
import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The type Transaction dao test.
 */
@DataJpaTest
@Import(TransactionDao.class) // Crucial: Load your custom DAO bean
class TransactionDaoTest {

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private TestEntityManager entityManager; // Helper to insert data without using DAO

    /**
     * Save should persist new transaction.
     */
    @Test
    void save_ShouldPersistNewTransaction() {
        // 1. Arrange
        TransactionEntity entity = new TransactionEntity();
        entity.setUserId(1);
        entity.setType("CREDIT");
        entity.setConvertedAmount(BigDecimal.TEN);
        entity.setOriginalAmount(BigDecimal.TEN);
        entity.setOriginalCurrency("USD");
        entity.setFxRate(BigDecimal.ONE);
        entity.setStatus("SUCCESS");

        // 2. Act
        TransactionEntity saved = transactionDao.save(entity);

        // 3. Assert
        assertThat(saved.getId()).isNotNull();
        // Verify it's actually in the DB
        TransactionEntity found = entityManager.find(TransactionEntity.class, saved.getId());
        assertThat(found).isNotNull();
    }

    /**
     * Gets total credits should use entity manager query.
     */
    @Test
    void getTotalCredits_ShouldUseEntityManagerQuery() {
        // 1. Arrange
        persistTransaction(1, "CREDIT", new BigDecimal("100.00"));
        persistTransaction(1, "CREDIT", new BigDecimal("200.00"));
        persistTransaction(1, "DEBIT", new BigDecimal("50.00"));

        // 2. Act
        BigDecimal result = transactionDao.getTotalCredits(1);

        // 3. Assert
        assertThat(result).isEqualByComparingTo(new BigDecimal("300.00"));
    }

    private void persistTransaction(Integer userId, String type, BigDecimal amount) {
        TransactionEntity entity = new TransactionEntity();
        entity.setUserId(userId);
        entity.setType(type);
        entity.setConvertedAmount(amount);
        entity.setOriginalAmount(amount);
        entity.setOriginalCurrency("USD");
        entity.setFxRate(BigDecimal.ONE);
        entity.setStatus("SUCCESS");
        entityManager.persist(entity);
    }
}
