package com.kirana.kiranaregister.integration;

import com.kirana.kiranaregister.Transaction.repository.TransactionRepository;
import com.kirana.kiranaregister.auth.refreshToken.repository.RefreshTokenRepository;
import com.kirana.kiranaregister.auth.user.UserRepository;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import lombok.CustomLog;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base class for integration tests.
 *
 * Infrastructure:
 * - PostgreSQL: Running on localhost:5332 (from Docker container) - Users, Transactions, Tokens
 * - MongoDB: Reports storage
 * - Redis: Running on localhost:6379 (from Docker container) - Caching, Rate limiting
 * - Kafka: Embedded in-memory Kafka for testing - Async messaging
 *
 * Each test class extending this will have access to all infrastructure.
 * All databases are cleaned before AND after EACH test to prevent data pollution.
 */
@Slf4j
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@EmbeddedKafka(
        partitions = 1,
        topics = {"report-requests"},
        brokerProperties = {
                "listeners=PLAINTEXT://localhost:9092",
                "port=9092"
        }
)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
public abstract class BaseIntegrationTest {

    // PostgreSQL Repositories
    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private TransactionRepository transactionRepository;

    @Autowired(required = false)
    private RefreshTokenRepository refreshTokenRepository;

    // MongoDB Repository
    @Autowired(required = false)
    private ReportRepository reportRepository;

    @Autowired(required = false)
    private MongoTemplate mongoTemplate;

    // Redis
    @Autowired(required = false)
    private RedisConnectionFactory redisConnectionFactory;

    @BeforeEach
    void setUpBase() {
        cleanAllDatabases();
    }

    @AfterEach
    void cleanUpBase() {
        cleanAllDatabases();
    }

    private void cleanAllDatabases() {
        // 1. Clean MongoDB (Reports)
        cleanMongoDB();

        // 2. Clean PostgreSQL (Users, Transactions, Tokens)
        cleanPostgreSQL();

        // 3. Clean Redis (Cache, Rate limits)
        cleanRedis();
    }

    private void cleanMongoDB() {
        try {
            if (reportRepository != null) {
                long count = reportRepository.count();
                reportRepository.deleteAll();
            }

            // Alternative: Drop entire collection
            if (mongoTemplate != null) {
                mongoTemplate.dropCollection("reports");
            }
        } catch (Exception e) {
            log.info("Warning: Could not clean MongoDB: " + e.getMessage());
        }
    }

    private void cleanPostgreSQL() {
        try {
            // Delete in correct order: child tables first, parent tables last
            if (transactionRepository != null) {
                transactionRepository.deleteAll();
            }

            if (refreshTokenRepository != null) {
                refreshTokenRepository.deleteAll();
            }

            if (userRepository != null) {
                userRepository.deleteAll();
            }
        } catch (Exception e) {
            log.info("Warning: Could not clean PostgreSQL: " + e.getMessage());
        }
    }

    private void cleanRedis() {
        try {
            if (redisConnectionFactory != null) {
                redisConnectionFactory.getConnection().serverCommands().flushAll();
            }
        } catch (Exception e) {
            log.info("Warning: Could not flush Redis: " + e.getMessage());
        }
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        // PostgreSQL Configuration
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://localhost:5332/postgres");
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "password");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.show-sql", () -> "false");

        // MongoDB Configuration (Add this if not in application.properties)
        registry.add("spring.data.mongodb.uri", () -> "mongodb://localhost:27017/kiranaregister");

        // Redis Configuration
        registry.add("spring.data.redis.host", () -> "localhost");
        registry.add("spring.data.redis.port", () -> "6379");

        // Kafka Configuration
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:9092");
        registry.add("spring.kafka.consumer.auto-offset-reset", () -> "earliest");
        registry.add("spring.kafka.consumer.group-id", () -> "test-consumer-group");
        registry.add("spring.kafka.consumer.enable-auto-commit", () -> "true");
        registry.add("spring.kafka.consumer.max-poll-interval-ms", () -> "30000");
        registry.add("spring.kafka.producer.acks", () -> "all");
        registry.add("spring.kafka.producer.retries", () -> "3");
    }
}