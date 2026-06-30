package com.kirana.kiranaregister.auth.controller;

import com.kirana.kiranaregister.auth.models.RefreshTokenRequest;
import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.RegisterRequest;
import com.kirana.kiranaregister.auth.service.AuthenticationService;
import com.kirana.kiranaregister.auth.service.RateLimitService; // Import Service
import jakarta.servlet.http.HttpServletRequest; // Import Request
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor

/**
 * AuthenticationController
 * ------------------------
 *
 * REST controller responsible for handling authentication-related HTTP requests.
 *
 * Responsibilities:
 * - User registration (USER and ADMIN)
 * - User login (authentication)
 * - JWT access token refresh
 * - Rate limiting for registration and login attempts
 *
 * Design Notes:
 * - Delegates business logic to AuthenticationService.
 * - Enforces rate limiting via RateLimitService.
 */
public class AuthenticationController {

    private final AuthenticationService service;
    private final RateLimitService rateLimitService; // Inject RateLimitService
    @PostMapping("/refresh-token")


    /**     * Refresh JWT access token using a valid refresh token.
     *
     * @param request RefreshTokenRequest containing the refresh token
     * @return New AuthenticationResponse with refreshed access token
     */
    public ResponseEntity<?> refreshToken(@RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(service.refreshToken(request));
    }



    /**
     * Register a new user account with USER role.
     *
     * Rate limiting is enforced to prevent abuse.
     *
     * @param request RegisterRequest containing user details
     * @param httpRequest HttpServletRequest to extract client IP for rate limiting
     * @return AuthenticationResponse with JWT tokens upon successful registration
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(
            @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest // Get IP
    ) {
        if (!rateLimitService.isAllowed(httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Too many attempts. Please try again in 1 minute.");
        }
        return ResponseEntity.ok(service.register(request));
    }



    /**
     * Authenticate user and issue JWT tokens.
     *
     * Rate limiting is enforced to prevent brute-force attacks.
     *
     * @param request AuthenticationRequest containing login credentials
     * @param httpRequest HttpServletRequest to extract client IP for rate limiting
     * @return AuthenticationResponse with JWT tokens upon successful authentication
     */
    @PostMapping("/authenticate")
    public ResponseEntity<?> authenticate(
            @RequestBody AuthenticationRequest request,
            HttpServletRequest httpRequest // Get IP
    ) {
        if (!rateLimitService.isAllowed(httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Too many login attempts. Please try again in 1 minute.");
        }
        return ResponseEntity.ok(service.authenticate(request));
    }


    /**
     * Register a new user account with ADMIN role.
     *
     * Rate limiting is enforced to prevent abuse.
     *
     * @param request RegisterRequest containing admin user details
     * @param httpRequest HttpServletRequest to extract client IP for rate limiting
     * @return AuthenticationResponse with JWT tokens upon successful registration
     */
    @PostMapping("/register-admin")
    public ResponseEntity<?> registerAdmin(
            @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest // Get IP
    ) {

        /**         * Enforce rate limiting based on client IP address.
         */
        if (!rateLimitService.isAllowed(httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Too many attempts. Please try again in 1 minute.");
        }
        return ResponseEntity.ok(service.registerAdmin(request));
    }
}