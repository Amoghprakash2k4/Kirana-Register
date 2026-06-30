package com.kirana.kiranaregister.Transaction.service;

import com.kirana.kiranaregister.Transaction.dao.TransactionDao;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.dto.TransactionResponseDto;
import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import com.kirana.kiranaregister.Transaction.exception.InsufficientBalanceException;
import com.kirana.kiranaregister.Transaction.exception.InvalidTransactionException;
import com.kirana.kiranaregister.Transaction.exception.RateLimitExceededException;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * TransactionService
 * ------------------
 *
 * Service layer responsible for handling all business logic
 * related to financial transactions (CREDIT and DEBIT).
 *
 * Responsibilities:
 * - Validate incoming transaction requests
 * - Enforce per-user rate limiting using Redis
 * - Acquire distributed locks to prevent race conditions
 * - Normalize multi-currency amounts into base currency (INR)
 * - Enforce balance constraints for DEBIT transactions
 * - Persist transactions atomically
 * - Enforce user-level authorization on read APIs
 * - Publish observability metrics
 *
 * Design Notes:
 * - Uses Redis + Redisson for distributed concurrency control.
 * - Uses Redis for fixed-window rate limiting.
 * - Uses TransactionTemplate for explicit transactional boundaries.
 * - Implements a ledger-style accounting model.
 *
 * IMPORTANT:
 * - This service is synchronous and strongly consistent per user.
 * - All writes are serialized per user via distributed locks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    /**
     * DAO used for all transaction persistence and aggregation queries.
     */
    private final TransactionDao transactionDao;

    /**
     * Service used to fetch FX rates and perform currency normalization.
     */
    private final FxRateService fxRateService;

    /**
     * Redisson client used for distributed locking.
     */
    private final RedissonClient redissonClient;

    /**
     * Redis template used for fixed-window rate limiting.
     */
    private final StringRedisTemplate redisTemplate;

    /**
     * Spring transaction template for explicit transaction demarcation.
     */
    private final TransactionTemplate transactionTemplate;

    /**
     * Micrometer registry used to publish application metrics.
     */
    private final MeterRegistry meterRegistry;

    // --- CONSTANTS ---

    /**
     * Maximum number of transaction requests allowed per user per minute.
     */
    private static final int MAX_REQ_PER_MIN = 6;

    /**
     * Maximum time to wait when attempting to acquire a distributed lock.
     */
    private static final long LOCK_WAIT_TIME = 2;

    /**
     * Lease time for distributed locks (auto-release safety).
     */
    private static final long LOCK_LEASE_TIME = 10;

    // --- METRICS ---

    /**
     * Metric tracking how many transaction requests were blocked
     * by the rate limiter.
     */
    private Counter txnRateLimitBlockedCounter;

    /**
     * Initializes Micrometer metrics after dependency injection.
     */
    @PostConstruct
    void initMetrics() {
        this.txnRateLimitBlockedCounter = Counter.builder("rate_limit_blocked_total")
                .description("Total number of transaction requests blocked by rate limiter")
                .tag("type", "transaction")
                .register(meterRegistry);
    }

    // ================= CREATE TRANSACTION =================

    /**
     * Creates a new CREDIT or DEBIT transaction for a user.
     *
     * Flow:
     * 1. Validate input payload
     * 2. Enforce per-user rate limiting using Redis
     * 3. Acquire distributed lock for the user
     * 4. Fetch FX rate and normalize currency to INR
     * 5. Enforce balance constraints for DEBIT
     * 6. Persist transaction atomically
     * 7. Release distributed lock
     *
     * @param userId  ID of the authenticated user
     * @param request Transaction request payload
     * @return Persisted transaction response DTO
     */
    public TransactionResponseDto createTransaction(
            Integer userId,
            TransactionRequestDto request
    ) {
        validate(request);
        checkRateLimit(userId);

        String lockKey = "lock:transaction:" + userId;
        RLock lock = redissonClient.getLock(lockKey);
        boolean isLocked = false;

        try {
            isLocked = lock.tryLock(LOCK_WAIT_TIME, LOCK_LEASE_TIME, TimeUnit.SECONDS);

            if (!isLocked) {
                throw new IllegalStateException("System busy: Unable to process transaction.");
            }

            return transactionTemplate.execute(status -> {

                BigDecimal fxRate = fxRateService.getFxRate(request.getCurrency().toUpperCase());

                BigDecimal convertedAmount = request.getAmount()
                        .multiply(fxRate)
                        .setScale(2, java.math.RoundingMode.HALF_UP);

                if ("DEBIT".equals(request.getType())) {
                    BigDecimal totalCredits = transactionDao.getTotalCredits(userId);
                    BigDecimal totalDebits = transactionDao.getTotalDebits(userId);
                    BigDecimal availableBalance = totalCredits.subtract(totalDebits);

                    if (convertedAmount.compareTo(availableBalance) > 0) {
                        throw new InsufficientBalanceException("Insufficient balance");
                    }
                }

                TransactionEntity entity = new TransactionEntity();
                entity.setUserId(userId);
                entity.setType(request.getType());
                entity.setOriginalAmount(request.getAmount());
                entity.setOriginalCurrency(request.getCurrency().toUpperCase());
                entity.setConvertedAmount(convertedAmount);
                entity.setFxRate(fxRate);
                entity.setDescription(request.getDescription());
                entity.setStatus("SUCCESS");

                TransactionEntity saved = transactionDao.save(entity);
                return mapToResponse(saved);
            });

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Transaction process interrupted");

        } finally {
            if (isLocked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    // ================= RATE LIMITER =================

    /**
     * Enforces a per-user fixed-window rate limit for transaction requests.
     *
     * Implementation:
     * - Uses Redis atomic INCR to count requests.
     * - Sets a TTL of 1 minute on first request.
     * - Rejects requests exceeding MAX_REQ_PER_MIN.
     *
     * Redis Key Format:
     * rate_limit:txn:{userId}
     *
     * @param userId ID of the user making the request
     * @throws RateLimitExceededException if the rate limit is exceeded
     */
    private void checkRateLimit(Integer userId) {
        String key = "rate_limit:txn:" + userId;

        Long count = redisTemplate.opsForValue().increment(key);

        if (count != null && count == 1) {
            redisTemplate.expire(key, Duration.ofMinutes(1));
        }

        if (count != null && count > MAX_REQ_PER_MIN) {
            txnRateLimitBlockedCounter.increment();
            throw new RateLimitExceededException(
                    "Rate limit exceeded: You can only perform "
                            + MAX_REQ_PER_MIN + " transactions per minute."
            );
        }
    }

    // ================= GET TRANSACTION =================

    /**
     * Fetches a transaction by its unique identifier.
     *
     * Access Rules:
     * - A normal user may only access their own transactions.
     * - An admin may access any transaction.
     *
     * @param transactionId Unique identifier of the transaction
     * @param requesterId   ID of the requesting user
     * @param isAdmin       Whether the requester has ADMIN role
     * @return Transaction response DTO
     */
    public TransactionResponseDto getTransactionById(
            UUID transactionId,
            Integer requesterId,
            boolean isAdmin
    ) {
        TransactionEntity transaction = transactionDao.findById(transactionId)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found"));

        if (!isAdmin && !transaction.getUserId().equals(requesterId)) {
            throw new AccessDeniedException("You are not allowed to access this transaction");
        }

        return mapToResponse(transaction);
    }

    // ================= VALIDATION & MAPPING =================

    /**
     * Validates the incoming transaction request payload.
     *
     * @param request Transaction request DTO
     * @throws InvalidTransactionException if validation fails
     */
    private void validate(TransactionRequestDto request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Invalid amount");
        }
        if (request.getCurrency() == null || request.getCurrency().length() != 3) {
            throw new InvalidTransactionException("Invalid currency format");
        }
        if (!"CREDIT".equals(request.getType()) && !"DEBIT".equals(request.getType())) {
            throw new InvalidTransactionException("Invalid transaction type");
        }
    }

    /**
     * Maps a TransactionEntity to a TransactionResponseDto.
     *
     * @param entity Persisted transaction entity
     * @return API response DTO
     */
    private TransactionResponseDto mapToResponse(TransactionEntity entity) {
        return TransactionResponseDto.builder()
                .transactionId(entity.getId())
                .type(entity.getType())
                .originalAmount(entity.getOriginalAmount())
                .originalCurrency(entity.getOriginalCurrency())
                .convertedAmount(entity.getConvertedAmount())
                .fxRate(entity.getFxRate())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
