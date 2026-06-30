package com.kirana.kiranaregister.auth.refreshToken.repository;

import com.kirana.kiranaregister.auth.refreshToken.entity.RefreshToken;
import com.kirana.kiranaregister.auth.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
/**
 * RefreshTokenRepository
 * ----------------------
 *
 * Repository for managing RefreshToken entities.
 *
 * Used during:
 * - Token refresh
 * - Logout
 * - Token invalidation
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Integer> {
    /**
     * Finds a refresh token by its token value.
     *
     * Used when a client attempts to refresh
     * an expired access token.
     *
     * @param token refresh token string
     * @return optional refresh token entity
     */
    Optional<RefreshToken> findByToken(String token);

    /**
     * Deletes all refresh tokens belonging to a user.
     *
     * Used during:
     * - Logout
     * - Forced session invalidation
     *
     * @param user user whose tokens should be removed
     */
    void deleteByUser(User user);
}