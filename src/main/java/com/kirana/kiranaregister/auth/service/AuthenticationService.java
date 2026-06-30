package com.kirana.kiranaregister.auth.service;

import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.AuthenticationResponse;
import com.kirana.kiranaregister.auth.models.RegisterRequest;
import com.kirana.kiranaregister.auth.models.RefreshTokenRequest;
import com.kirana.kiranaregister.auth.refreshToken.entity.RefreshToken;
import com.kirana.kiranaregister.auth.refreshToken.service.RefreshTokenService;
import com.kirana.kiranaregister.auth.user.Role;
import com.kirana.kiranaregister.auth.user.User;
import com.kirana.kiranaregister.auth.user.UserRepository;
import com.kirana.kiranaregister.config.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * AuthenticationService
 * ---------------------
 *
 * Core service responsible for authentication and authorization workflows.
 *
 * This service handles:
 * - User registration (USER and ADMIN)
 * - User login (authentication)
 * - JWT access token generation
 * - Refresh token rotation and validation
 *
 * Security model:
 * - Short-lived JWT access tokens
 * - Long-lived refresh tokens stored server-side
 * - One active refresh token per user
 */
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    /**
     * Repository for user persistence and lookup.
     */
    private final UserRepository repository;

    /**
     * Password encoder used to securely hash user passwords.
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * Service responsible for generating and validating JWT tokens.
     */
    private final JwtService jwtService;

    /**
     * Spring Security authentication manager.
     *
     * Used to validate credentials during login.
     */
    private final AuthenticationManager authenticationManager;

    /**
     * Service responsible for managing refresh token lifecycle.
     */
    private final RefreshTokenService refreshTokenService;

    /**
     * Refreshes an expired access token using a valid refresh token.
     *
     * Flow:
     * 1. Look up refresh token in database
     * 2. Verify token has not expired
     * 3. Extract user from refresh token
     * 4. Generate a new JWT access token
     * 5. Return new access token and same refresh token
     *
     * Note:
     * - Refresh token is NOT rotated here
     * - Only access token is regenerated
     *
     * @param request refresh token request
     * @return authentication response with new access token
     */
    public AuthenticationResponse refreshToken(RefreshTokenRequest request) {

        return refreshTokenService.findByToken(request.getToken())
                .map(refreshTokenService::verifyExpiration) // Validate refresh token
                .map(RefreshToken::getUser)                 // Extract user
                .map(user -> {

                    // Generate new access token
                    String accessToken =
                            jwtService.generateToken(user);

                    return AuthenticationResponse.builder()
                            .accessToken(accessToken)
                            .refreshToken(request.getToken())
                            .build();
                })
                .orElseThrow(() ->
                        new RuntimeException(
                                "Refresh token is not in database!"
                        ));
    }

    /**
     * Registers a new USER account.
     *
     * Validations:
     * - Password strength check
     *
     * Flow:
     * 1. Validate password
     * 2. Hash password
     * 3. Persist user
     * 4. Generate JWT access token
     * 5. Create refresh token
     *
     * @param request registration request payload
     * @return authentication response with tokens
     */
    public AuthenticationResponse register(RegisterRequest request) {

        if (!request.isPasswordSecure()) {
            throw new RuntimeException(
                    "Password must contain at least 8 characters, " +
                            "one uppercase letter, one number, and one special character."
            );
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(
                        passwordEncoder.encode(request.getPassword())
                )
                .role(Role.USER)
                .build();

        repository.save(user);

        String jwtToken = jwtService.generateToken(user);
        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(user.getEmail());

        return AuthenticationResponse.builder()
                .accessToken(jwtToken)
                .refreshToken(refreshToken.getToken())
                .build();
    }

    /**
     * Authenticates an existing user (login).
     *
     * Flow:
     * 1. Validate credentials using AuthenticationManager
     * 2. Fetch user from database
     * 3. Generate new JWT access token
     * 4. Rotate refresh token (invalidate old one)
     *
     * @param request authentication request
     * @return authentication response with tokens
     */
    public AuthenticationResponse authenticate(
            AuthenticationRequest request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        User user = repository.findByEmail(request.getEmail())
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        String jwtToken = jwtService.generateToken(user);
        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(user.getEmail());

        return AuthenticationResponse.builder()
                .accessToken(jwtToken)
                .refreshToken(refreshToken.getToken())
                .build();
    }

    /**
     * Registers a new ADMIN account.
     *
     * This method should be protected and not publicly exposed.
     *
     * @param request admin registration request
     * @return authentication response with tokens
     */
    public AuthenticationResponse registerAdmin(
            RegisterRequest request) {

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(
                        passwordEncoder.encode(request.getPassword())
                )
                .role(Role.ADMIN)
                .build();

        repository.save(user);

        String jwtToken = jwtService.generateToken(user);
        RefreshToken refreshToken =
                refreshTokenService.createRefreshToken(user.getEmail());

        return AuthenticationResponse.builder()
                .accessToken(jwtToken)
                .refreshToken(refreshToken.getToken())
                .build();
    }
}
