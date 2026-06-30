package com.kirana.kiranaregister.auth.config;

import com.kirana.kiranaregister.config.JWTAuthenticationFilter;
import com.kirana.kiranaregister.config.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

/**
 * The type Jwt authentication filter test.
 */
@ExtendWith(MockitoExtension.class)
class JWTAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JWTAuthenticationFilter jwtAuthenticationFilter;

    /**
     * Tear down.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Do filter no header continues chain.
     *
     * @throws Exception the exception
     */
    @Test
    void doFilter_noHeader_continuesChain() throws Exception {
        when(request.getHeader("Authorization")).thenReturn(null);

        // FIX: Call doFilter (public) instead of doFilterInternal (protected)
        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtService);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    /**
     * Do filter invalid format continues chain.
     *
     * @throws Exception the exception
     */
    @Test
    void doFilter_invalidFormat_continuesChain() throws Exception {
        // Token without "Bearer " prefix
        when(request.getHeader("Authorization")).thenReturn("InvalidToken");

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    /**
     * Do filter valid token sets authentication.
     *
     * @throws Exception the exception
     */
    @Test
    void doFilter_validToken_setsAuthentication() throws Exception {
        String token = "valid.jwt.token";
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        // Mock extraction
        when(jwtService.extractUserId(token)).thenReturn("123");
        // Mock role extraction (simplified for the test)
        when(jwtService.extractClaims(eq(token), any())).thenReturn(null);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    /**
     * Do filter extraction error continues chain without auth.
     *
     * @throws Exception the exception
     */
    @Test
    void doFilter_extractionError_continuesChainWithoutAuth() throws Exception {
        String token = "bad.jwt.token";
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        // Mock exception during extraction
        when(jwtService.extractUserId(token)).thenThrow(new RuntimeException("Bad token"));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        // Verify we proceeded but did NOT set authentication
        verify(filterChain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}