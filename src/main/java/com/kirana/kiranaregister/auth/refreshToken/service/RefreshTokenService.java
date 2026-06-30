package com.kirana.kiranaregister.auth.refreshToken.service;

import com.kirana.kiranaregister.auth.refreshToken.entity.RefreshToken;
import com.kirana.kiranaregister.auth.refreshToken.repository.RefreshTokenRepository;
import com.kirana.kiranaregister.auth.user.User;
import com.kirana.kiranaregister.auth.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
/**
 * Service to manage the lifecycle of refresh tokens.
 * * We use manual transaction control (TransactionTemplate) here to strictly order
 * the "delete old -> flush -> insert new" sequence, preventing unique constraint conflicts.
 */
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TransactionTemplate transactionTemplate;

    /**
     * Just a simple lookup. No transaction logic needed for a read.
     */
    public Optional<RefreshToken> findByToken(String token) {
        return refreshTokenRepository.findByToken(token);
    }

    /**
     * Rotates the refresh token for a user.
     * * This wraps the logic in a transaction to ensure we successfully
     * delete the old token (and flush that change) before trying to save the new one.
     */
    public RefreshToken createRefreshToken(String email) {
        return transactionTemplate.execute(status -> {
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // 1. Wipe the old session
            refreshTokenRepository.deleteByUser(user);

            // 2. Force the DB to acknowledge the delete immediately
            refreshTokenRepository.flush();

            // 3. Issue a fresh token
            RefreshToken refreshToken = RefreshToken.builder()
                    .user(user)
                    .token(UUID.randomUUID().toString())
                    .expiryDate(Instant.now().plusMillis(3600000)) // 1 hour
                    .build();

            return refreshTokenRepository.save(refreshToken);
        });
    }

    /**
     * Checks if the token is past its use-by date.
     * If it is, we open a quick transaction to remove it from the DB.
     */
    public RefreshToken verifyExpiration(RefreshToken token) {
        if (token.getExpiryDate().isBefore(Instant.now())) {

            // It's expired. Open a transaction only for the cleanup.
            transactionTemplate.executeWithoutResult(status -> {
                refreshTokenRepository.delete(token);
                refreshTokenRepository.flush();
            });

            throw new RuntimeException("Refresh token was expired.");
        }

        return token;
    }
}