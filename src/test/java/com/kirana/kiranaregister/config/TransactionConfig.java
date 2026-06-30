package com.kirana.kiranaregister.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Configuration class for transaction management.
 * Provides TransactionTemplate bean for programmatic transaction control.
 */
@Configuration
public class TransactionConfig {

    /**
     * Creates a TransactionTemplate bean for programmatic transaction management.
     *
     * @param transactionManager the platform transaction manager (auto-configured by Spring Boot)
     * @return configured TransactionTemplate
     */
    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
}