package com.kirana.kiranaregister.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j; // 1. Add Logging
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j

/**
 * JWTAuthenticationFilter
 * -----------------------
 *
 * Filter that intercepts HTTP requests to perform JWT-based authentication.
 *
 * Responsibilities:
 * - Extract JWT from Authorization header
 * - Validate and parse JWT to extract user details
 * - Set authentication in SecurityContext if valid
 *
 * Design Notes:
 * - Extends OncePerRequestFilter to ensure single execution per request
 * - Uses JwtService for token operations
 * - Logs key steps for debugging and monitoring
 */
public class JWTAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;



    /**     * Filter method that processes incoming HTTP requests for JWT authentication.
     *
     * Flow:
     * 1. Extract Authorization header
     * 2. Validate JWT format
     * 3. Extract user ID and roles from JWT
     * 4. Set authentication in SecurityContext
     *
     * @param request  Incoming HTTP request
     * @param response Outgoing HTTP response
     * @param filterChain Filter chain to pass request/response to next filter
     * @throws ServletException In case of servlet errors
     * @throws IOException In case of I/O errors
     */
    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        log.debug("Authorization header = [{}]", authHeader);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7).trim();

        log.debug("JWT after stripping Bearer = [{}]", jwt);

                if (jwt.isEmpty() || jwt.chars().filter(ch -> ch == '.').count() != 2) {
            log.error("Invalid JWT format received: [{}]", jwt);
            filterChain.doFilter(request, response);
            return;
        }

        String userId;

        try {
            userId = jwtService.extractUserId(jwt);
        } catch (Exception e) {
            log.error("Failed to extract User ID from token: {}", e.getMessage());
            filterChain.doFilter(request, response); // ✅ EXIT EARLY
            return;
        }


        /**         * If no authentication is set, extract roles and set authentication.
         */
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                List<Map<String, Object>> rawRoles =
                        jwtService.extractClaims(jwt, claims ->
                                claims.get("roles", List.class));

                if (rawRoles == null) rawRoles = Collections.emptyList();

                List<GrantedAuthority> authorities = rawRoles.stream()
                        .map(role -> (String) role.get("authority"))
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());

                log.info("User: {}, Extracted Authorities: {}", userId, authorities);

                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(
                                userId,
                                null,
                                authorities
                        );

                authToken.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request)
                );

                SecurityContextHolder.getContext().setAuthentication(authToken);

            } catch (Exception e) {
                log.error("Error setting authentication: {}", e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }
}
