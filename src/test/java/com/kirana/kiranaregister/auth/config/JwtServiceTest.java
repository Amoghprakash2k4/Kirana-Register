package com.kirana.kiranaregister.auth.config;

import com.kirana.kiranaregister.auth.user.Role;
import com.kirana.kiranaregister.auth.user.User;
import com.kirana.kiranaregister.config.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import io.jsonwebtoken.ExpiredJwtException;


import java.security.Key;
import java.util.Date;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The type Jwt service test.
 */
@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @InjectMocks
    private JwtService jwtService;

    private User user;
    // Must match the key in your JwtService
    private static final String SECRET_KEY = "ee23xLdeA2RUs1QSHLcVvl0K9oGdGGiFHGF0h2efyqAr7OcfB7HIDkxs0r6EePcd";

    /**
     * Sets up.
     */
    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(123)
                .email("test@mail.com")
                .role(Role.USER)
                .password("password")
                .build();
    }

    /**
     * Extract user id success.
     */
    @Test
    void extractUserId_success() {
        String token = jwtService.generateToken(user);
        String extractedId = jwtService.extractUserId(token);

        assertEquals("123", extractedId);
    }

    /**
     * Is token valid success.
     */
    @Test
    void isTokenValid_success() {
        String token = jwtService.generateToken(user);
        boolean isValid = jwtService.isTokenvalid(token, user);

        assertTrue(isValid);
    }

    /**
     * Is token valid wrong user returns false.
     */
    @Test
    void isTokenValid_wrongUser_returnsFalse() {
        String token = jwtService.generateToken(user);

        User otherUser = User.builder().id(999).build();

        boolean isValid = jwtService.isTokenvalid(token, otherUser);

        assertFalse(isValid);
    }

    /**
     * Is token valid expired token throws exception.
     */
    @Test
    void isTokenValid_expiredToken_throwsException() {
        // 1. Manually create an expired token
        // Use the same signing key logic as your service
        byte[] keyBytes = io.jsonwebtoken.io.Decoders.BASE64.decode(SECRET_KEY);
        java.security.Key signInKey = io.jsonwebtoken.security.Keys.hmacShaKeyFor(keyBytes);

        String expiredToken = Jwts.builder()
                .setClaims(new HashMap<>())
                .setSubject("123")
                .setIssuedAt(new Date(System.currentTimeMillis() - 1000 * 60 * 60)) // Issued 1 hour ago
                .setExpiration(new Date(System.currentTimeMillis() - 1000 * 60 * 30)) // Expired 30 mins ago
                .signWith(signInKey, SignatureAlgorithm.HS256)
                .compact();

        // 2. Assert that calling isTokenvalid throws ExpiredJwtException
        // The service parses the token to check the user ID, which triggers the exception immediately.
        assertThrows(ExpiredJwtException.class, () ->
                jwtService.isTokenvalid(expiredToken, user)
        );
    }
}