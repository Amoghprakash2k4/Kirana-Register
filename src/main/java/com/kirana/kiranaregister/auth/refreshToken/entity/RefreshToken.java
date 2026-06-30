package com.kirana.kiranaregister.auth.refreshToken.entity;

import com.kirana.kiranaregister.auth.user.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

/**
 * RefreshToken
 * ------------
 *
 * Entity representing a refresh token stored in the database.
 *
 * Why refresh tokens exist:
 * - Access tokens (JWT) are short-lived
 * - Refresh tokens allow issuing new access tokens
 *   without forcing the user to log in again
 *
 * Security model:
 * - Each refresh token belongs to exactly one user
 * - Tokens are stored server-side (DB)
 * - Tokens have an explicit expiry time
 */

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
     /** Actual refresh token value.
            *
            * This value is sent to the client
     * and later used to request a new access token.
            */
    @Column(nullable = false, unique = true)
    private String token;

    @Column(name = "expiry_date", nullable = false)
    private Instant expiryDate;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    private User user;
}