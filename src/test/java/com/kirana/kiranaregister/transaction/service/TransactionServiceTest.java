package com.kirana.kiranaregister.transaction.service;

import com.kirana.kiranaregister.Transaction.dao.TransactionDao;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.dto.TransactionResponseDto;
import com.kirana.kiranaregister.Transaction.entity.TransactionEntity;
import com.kirana.kiranaregister.Transaction.exception.InsufficientBalanceException;
import com.kirana.kiranaregister.Transaction.exception.InvalidTransactionException;
import com.kirana.kiranaregister.Transaction.exception.RateLimitExceededException;
import com.kirana.kiranaregister.Transaction.service.FxRateService;
import com.kirana.kiranaregister.Transaction.service.TransactionService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * The type Transaction service test.
 */
@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock private TransactionDao transactionDao;
    @Mock private FxRateService fxRateService;
    @Mock private RedissonClient redissonClient;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private TransactionTemplate transactionTemplate;
    @Mock private MeterRegistry meterRegistry;

    // Mocks for internal components
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private RLock rLock;
    @Mock private Counter counter;

    @InjectMocks
    private TransactionService transactionService;

    /**
     * Sets up.
     */
    @BeforeEach
    void setUp() {
        // Lenient stubs to prevent unnecessary stubbing errors on common mocks
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redissonClient.getLock(anyString())).thenReturn(rLock);

        // Mock the TransactionTemplate to immediately execute the lambda passed to it
        lenient().when(transactionTemplate.execute(any()))
                .thenAnswer(invocation -> {
                    TransactionCallback<?> callback = invocation.getArgument(0);
                    return callback.doInTransaction(null);
                });

        // Mock Metrics
        lenient().when(meterRegistry.counter(anyString())).thenReturn(counter);
        // We need to manually trigger initMetrics because @PostConstruct doesn't run in Mockito
        try {
            var field = TransactionService.class.getDeclaredField("txnRateLimitBlockedCounter");
            field.setAccessible(true);
            field.set(transactionService, counter);
        } catch (Exception e) {
            // In a real integration test this isn't needed, but here we set it up manually
        }
    }

    // ================== CREATE TRANSACTION TESTS ==================

    /**
     * Create transaction should succeed when credit is valid.
     *
     * @throws InterruptedException the interrupted exception
     */
    @Test
    void createTransaction_ShouldSucceed_WhenCreditIsValid() throws InterruptedException {
        // 1. Arrange
        int userId = 1;
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", new BigDecimal("100"), "USD", "Topup");

        // Rate limit mocks
        when(valueOperations.increment(anyString())).thenReturn(1L);

        // Lock mocks
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(true);

        // Logic mocks
        when(fxRateService.getFxRate("USD")).thenReturn(BigDecimal.ONE);
        when(transactionDao.save(any(TransactionEntity.class))).thenAnswer(i -> {
            TransactionEntity e = i.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        // 2. Act
        TransactionResponseDto response = transactionService.createTransaction(userId, request);

        // 3. Assert
        assertNotNull(response);
        assertEquals("SUCCESS", response.getStatus());
        assertEquals(new BigDecimal("100"), response.getOriginalAmount());

        verify(rLock).unlock(); // Ensure lock was released
        verify(transactionDao).save(any(TransactionEntity.class));
    }

    /**
     * Create transaction should throw exception when balance insufficient for debit.
     *
     * @throws InterruptedException the interrupted exception
     */
    @Test
    void createTransaction_ShouldThrowException_WhenBalanceInsufficientForDebit() throws InterruptedException {
        // 1. Arrange
        int userId = 1;
        TransactionRequestDto request = new TransactionRequestDto("DEBIT", new BigDecimal("500"), "USD", "Withdraw");

        when(valueOperations.increment(anyString())).thenReturn(1L);
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(true);

        // 1 USD = 1 USD for simplicity
        when(fxRateService.getFxRate("USD")).thenReturn(BigDecimal.ONE);

        // Mock Balance: Credits = 100, Debits = 0. Available = 100. Request = 500.
        when(transactionDao.getTotalCredits(userId)).thenReturn(new BigDecimal("100"));
        when(transactionDao.getTotalDebits(userId)).thenReturn(BigDecimal.ZERO);

        // 2. Act & Assert
        assertThrows(InsufficientBalanceException.class, () ->
                transactionService.createTransaction(userId, request)
        );

        // Ensure we never saved the failed transaction
        verify(transactionDao, never()).save(any());
        verify(rLock).unlock();
    }

    /**
     * Create transaction should throw rate limit when requests exceed limit.
     */
    @Test
    void createTransaction_ShouldThrowRateLimit_WhenRequestsExceedLimit() {
        // 1. Arrange
        int userId = 1;
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", BigDecimal.TEN, "USD", "Test");

        // Return 7 (Limit is 6)
        when(valueOperations.increment(anyString())).thenReturn(7L);

        // 2. Act & Assert
        assertThrows(RateLimitExceededException.class, () ->
                transactionService.createTransaction(userId, request)
        );

        verify(counter).increment(); // Verify metric was incremented
        verifyNoInteractions(redissonClient); // Shouldn't even try to lock
    }

    /**
     * Create transaction should throw exception when system is busy.
     *
     * @throws InterruptedException the interrupted exception
     */
    @Test
    void createTransaction_ShouldThrowException_WhenSystemIsBusy( ) throws InterruptedException {
        // 1. Arrange
        int userId = 1;
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", BigDecimal.TEN, "USD", "Test");

        when(valueOperations.increment(anyString())).thenReturn(1L);
        // Lock fails to acquire
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);

        // 2. Act & Assert
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                transactionService.createTransaction(userId, request)
        );
        assertEquals("System busy: Unable to process transaction.", ex.getMessage());
    }

    // ================== VALIDATION TESTS ==================

    /**
     * Validate should throw exception when amount is zero or negative.
     */
    @Test
    void validate_ShouldThrowException_WhenAmountIsZeroOrNegative() {
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", BigDecimal.ZERO, "USD", "Test");
        assertThrows(InvalidTransactionException.class, () -> transactionService.createTransaction(1, request));
    }

    /**
     * Validate should throw exception when type is invalid.
     */
    @Test
    void validate_ShouldThrowException_WhenTypeIsInvalid() {
        TransactionRequestDto request = new TransactionRequestDto("INVALID", BigDecimal.TEN, "USD", "Test");
        assertThrows(InvalidTransactionException.class, () -> transactionService.createTransaction(1, request));
    }

    // ================== GET TRANSACTION TESTS ==================

    /**
     * Gets transaction by id should return data when user owns transaction.
     */
    @Test
    void getTransactionById_ShouldReturnData_WhenUserOwnsTransaction() {
        // 1. Arrange
        UUID txnId = UUID.randomUUID();
        int userId = 100;
        TransactionEntity entity = new TransactionEntity();
        entity.setId(txnId);
        entity.setUserId(userId);
        entity.setStatus("SUCCESS");

        when(transactionDao.findById(txnId)).thenReturn(Optional.of(entity));

        // 2. Act
        TransactionResponseDto result = transactionService.getTransactionById(txnId, userId, false);

        // 3. Assert
        assertEquals(txnId, result.getTransactionId());
    }

    /**
     * Gets transaction by id should throw access denied when user does not own transaction.
     */
    @Test
    void getTransactionById_ShouldThrowAccessDenied_WhenUserDoesNotOwnTransaction() {
        // 1. Arrange
        UUID txnId = UUID.randomUUID();
        int ownerId = 100;
        int requesterId = 200; // Different user

        TransactionEntity entity = new TransactionEntity();
        entity.setUserId(ownerId);

        when(transactionDao.findById(txnId)).thenReturn(Optional.of(entity));

        // 2. Act & Assert
        assertThrows(AccessDeniedException.class, () ->
                transactionService.getTransactionById(txnId, requesterId, false)
        );
    }

    /**
     * Gets transaction by id should succeed when requester is admin.
     */
    @Test
    void getTransactionById_ShouldSucceed_WhenRequesterIsAdmin() {
        // 1. Arrange
        UUID txnId = UUID.randomUUID();
        int ownerId = 100;
        int adminId = 999;

        TransactionEntity entity = new TransactionEntity();
        entity.setUserId(ownerId);

        when(transactionDao.findById(txnId)).thenReturn(Optional.of(entity));

        // 2. Act (isAdmin = true)
        TransactionResponseDto result = transactionService.getTransactionById(txnId, adminId, true);

        // 3. Assert
        assertNotNull(result);
    }
}