package com.kirana.kiranaregister.transaction.service;

import com.kirana.kiranaregister.Transaction.dao.TransactionDao;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.dto.TransactionResponseDto;
import com.kirana.kiranaregister.Transaction.service.FxRateService;
import com.kirana.kiranaregister.Transaction.service.TransactionService;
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
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionLockingTest {

    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RLock rLock;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private TransactionTemplate transactionTemplate;

    // We mock these to prevent NullPointerExceptions, even if we don't use them directly in locking logic
    @Mock private FxRateService fxRateService;
    @Mock private TransactionDao transactionDao;
    @Mock private io.micrometer.core.instrument.MeterRegistry meterRegistry;

    @InjectMocks
    private TransactionService transactionService;

    private static final Integer USER_ID = 123;
    private static final String LOCK_KEY = "lock:transaction:123";
    private TransactionRequestDto validRequest;

    @BeforeEach
    void setUp() {
        // 1. Lenient Mocks: These stub calls that happen BEFORE the lock logic
        // We need them to pass so execution actually reaches the locking block.
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.increment(anyString())).thenReturn(1L); // Pass rate limit check

        // 2. Lock Mock: Always return our mock RLock when requested
        lenient().when(redissonClient.getLock(LOCK_KEY)).thenReturn(rLock);

        // 3. Request Data
        validRequest = new TransactionRequestDto("CREDIT", BigDecimal.TEN, "USD", "Test Transaction");
    }

    /**
     * SCENARIO 1: Happy Path
     * The lock is available. The system should acquire it, run the transaction, and release it.
     */
    @Test
    void createTransaction_ShouldAcquireAndReleaseLock_WhenSuccess() throws InterruptedException {
        // 1. Arrange: Lock acquisition succeeds
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(true);

        // Mock successful transaction logic
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            return TransactionResponseDto.builder().status("SUCCESS").build();
        });

        // 2. Act
        transactionService.createTransaction(USER_ID, validRequest);

        // 3. Assert
        // Verify we asked for the lock with correct timeouts (2s wait, 10s lease)
        verify(rLock).tryLock(2, 10, TimeUnit.SECONDS);

        // Verify business logic was executed
        verify(transactionTemplate).execute(any());

        // CRITICAL: Verify lock was released
        verify(rLock).unlock();
    }

    /**
     * SCENARIO 2: System Busy (Lock Held by Another)
     * The lock is currently held by another thread/server.
     * The system should fail fast and NOT attempt to unlock what it doesn't own.
     */
    @Test
    void createTransaction_ShouldThrowException_WhenLockIsBusy() throws InterruptedException {
        // 1. Arrange: Lock acquisition FAILS
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);

        // 2. Act & Assert
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                transactionService.createTransaction(USER_ID, validRequest)
        );

        assertEquals("System busy: Unable to process transaction.", ex.getMessage());

        // CRITICAL: Verify we NEVER ran the transaction logic
        verify(transactionTemplate, never()).execute(any());

        // CRITICAL: Verify we did NOT try to unlock (since we never got it)
        verify(rLock, never()).unlock();
    }

    /**
     * SCENARIO 3: Exception Inside Lock
     * An error (e.g., DB failure, Insufficient Balance) happens AFTER locking.
     * The lock MUST still be released in the 'finally' block.
     */
    @Test
    void createTransaction_ShouldReleaseLock_WhenExceptionOccursDuringExecution() throws InterruptedException {
        // 1. Arrange: Lock acquired
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(true);

        // Mock a runtime exception inside the transaction boundary
        when(transactionTemplate.execute(any())).thenThrow(new RuntimeException("Database Connection Failed"));

        // 2. Act & Assert
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                transactionService.createTransaction(USER_ID, validRequest)
        );
        assertEquals("Database Connection Failed", ex.getMessage());

        // 3. Assert
        // CRITICAL: Verify lock was STILL released despite the crash
        verify(rLock).unlock();
    }

    /**
     * SCENARIO 4: Thread Interrupted
     * The thread is interrupted while waiting for the lock.
     */
    @Test
    void createTransaction_ShouldHandleInterruption_DuringLockWait() throws InterruptedException {
        // 1. Arrange: tryLock throws InterruptedException
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class)))
                .thenThrow(new InterruptedException("Interrupted during wait"));

        // 2. Act & Assert
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                transactionService.createTransaction(USER_ID, validRequest)
        );

        assertEquals("Transaction process interrupted", ex.getMessage());

        // Verify we did not try to unlock, as lock acquisition failed/was interrupted
        verify(rLock, never()).unlock();
    }
}