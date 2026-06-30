package com.kirana.kiranaregister.auth.service;

import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.AuthenticationResponse;
import com.kirana.kiranaregister.auth.refreshToken.entity.RefreshToken;
import com.kirana.kiranaregister.auth.refreshToken.service.RefreshTokenService;
import com.kirana.kiranaregister.auth.user.Role;
import com.kirana.kiranaregister.auth.user.User;
import com.kirana.kiranaregister.auth.user.UserRepository;
import com.kirana.kiranaregister.config.JwtService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.AuthenticationManager;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * The type Authentication service test.
 */
@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthenticationService authenticationService;

    /**
     * Authenticate success.
     */
// =========================
    // SUCCESS CASE
    // =========================
    @Test
    void authenticate_success() {
        // GIVEN
        User user = User.builder()
                .id(1)
                .email("test@mail.com")
                .password("hashed")
                .role(Role.USER)
                .build();

        AuthenticationRequest request =
                new AuthenticationRequest("test@mail.com", "password");

        RefreshToken refreshToken = RefreshToken.builder()
                .token("refresh-token")
                .build();

        when(authenticationManager.authenticate(any()))
                .thenReturn(null);

        when(userRepository.findByEmail("test@mail.com"))
                .thenReturn(Optional.of(user));

        when(jwtService.generateToken(user))
                .thenReturn("jwt-token");

        when(refreshTokenService.createRefreshToken("test@mail.com"))
                .thenReturn(refreshToken);

        // WHEN
        AuthenticationResponse response =
                authenticationService.authenticate(request);

        // THEN
        assertNotNull(response);
        assertEquals("jwt-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());

        // VERIFY
        verify(authenticationManager).authenticate(any());
        verify(userRepository).findByEmail("test@mail.com");
        verify(jwtService).generateToken(user);
        verify(refreshTokenService).createRefreshToken("test@mail.com");
    }

    /**
     * Authenticate authentication fails throws exception.
     */
// =========================
    // AUTH FAILURE CASE
    // =========================
    @Test
    void authenticate_authenticationFails_throwsException() {
        // GIVEN
        when(authenticationManager.authenticate(any()))
                .thenThrow(new RuntimeException("Bad credentials"));

        // WHEN + THEN
        assertThrows(RuntimeException.class, () ->
                authenticationService.authenticate(
                        new AuthenticationRequest("test@mail.com", "wrong")
                )
        );

        // VERIFY ONLY auth manager was touched
        verify(authenticationManager).authenticate(any());
        verifyNoInteractions(userRepository, jwtService, refreshTokenService);
    }
}
