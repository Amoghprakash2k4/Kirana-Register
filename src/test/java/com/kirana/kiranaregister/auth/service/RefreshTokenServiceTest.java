package com.kirana.kiranaregister.auth.service;
import java.util.function.Consumer;
import com.kirana.kiranaregister.auth.refreshToken.entity.RefreshToken;
import com.kirana.kiranaregister.auth.refreshToken.repository.RefreshTokenRepository;
import com.kirana.kiranaregister.auth.refreshToken.service.RefreshTokenService;
import com.kirana.kiranaregister.auth.user.User;
import com.kirana.kiranaregister.auth.user.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * The type Refresh token service test.
 */
@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    /**
     * Create refresh token success.
     */
    @Test
    void createRefreshToken_success() {
        // given
        User user = User.builder()
                .id(1)
                .email("test@mail.com")
                .build();

        RefreshToken savedToken = RefreshToken.builder()
                .token("refresh-token")
                .user(user)
                .expiryDate(Instant.now().plusSeconds(3600))
                .build();

        when(userRepository.findByEmail(anyString()))
                .thenReturn(Optional.of(user));

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenReturn(savedToken);

        when(transactionTemplate.execute(any()))
                .thenAnswer(invocation -> {
                    return invocation.getArgument(0,
                            org.springframework.transaction.support.TransactionCallback.class
                    ).doInTransaction(null);
                });

        // when
        RefreshToken createdToken =
                refreshTokenService.createRefreshToken("test@mail.com");

        // then
        assertNotNull(createdToken);
        assertEquals("refresh-token", createdToken.getToken());

        verify(refreshTokenRepository).deleteByUser(user);
        verify(refreshTokenRepository).flush();
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    /**
     * Verify expiration expired token throws exception.
     */
    @Test
    void verifyExpiration_expiredToken_throwsException() {
        // given
        RefreshToken expiredToken = RefreshToken.builder()
                .expiryDate(Instant.now().minusSeconds(10))
                .build();

        // FIX: Use Consumer.class instead of TransactionCallbackWithoutResult.class
        doAnswer(invocation -> {
            Consumer<TransactionStatus> consumer =
                    invocation.getArgument(0, Consumer.class);

            // Execute the lambda passed from the service
            consumer.accept(null);

            return null;
        }).when(transactionTemplate).executeWithoutResult(any());

        // when + then
        RuntimeException exception = assertThrows(RuntimeException.class, () ->
                refreshTokenService.verifyExpiration(expiredToken)
        );

        // Optional: Ensure the exception is the one we expect, not a casting error
        assertEquals("Refresh token was expired.", exception.getMessage());

        verify(refreshTokenRepository).delete(expiredToken);
        verify(refreshTokenRepository).flush();
    }
}
