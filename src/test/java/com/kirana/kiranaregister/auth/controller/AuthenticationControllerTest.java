package com.kirana.kiranaregister.auth.controller;

import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.AuthenticationResponse;
import com.kirana.kiranaregister.auth.service.AuthenticationService;
import com.kirana.kiranaregister.auth.service.RateLimitService;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * The type Authentication controller test.
 */
@ExtendWith(MockitoExtension.class)
class AuthenticationControllerTest {

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private RateLimitService rateLimitService;

    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private AuthenticationController authenticationController;

    /**
     * Login success.
     */
    @Test
    void login_success() {
        // given
        AuthenticationRequest request = AuthenticationRequest.builder()
                .email("test@mail.com")
                .password("password")
                .build();

        AuthenticationResponse response = AuthenticationResponse.builder()
                .accessToken("jwt")
                .refreshToken("refresh")
                .build();

        when(httpServletRequest.getRemoteAddr())
                .thenReturn("127.0.0.1");

        when(rateLimitService.isAllowed("127.0.0.1"))
                .thenReturn(true);

        when(authenticationService.authenticate(request))
                .thenReturn(response);

        // when
        ResponseEntity<?> result =
                authenticationController.authenticate(request, httpServletRequest);

        // then
        assertEquals(HttpStatus.OK, result.getStatusCode());

        AuthenticationResponse body = (AuthenticationResponse) result.getBody();
        assertEquals("jwt", body.getAccessToken());
        assertEquals("refresh", body.getRefreshToken());
    }
}
