package com.kirana.kiranaregister.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest; // <--- IMPORTANT IMPORT
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
/**
 * SecurityConfiguration
 * ---------------------
 *
 * Configures security settings for the application using Spring Security.
 *
 * Responsibilities:
 * - Define security filter chain
 * - Set up JWT authentication filter
 * - Configure role-based access control
 * - Allow Actuator endpoints for monitoring
 *
 * Design Notes:
 * - Stateless session management for RESTful APIs
 * - Permits all requests to Actuator endpoints for Prometheus monitoring
 */
public class SecurityConfiguration {

    private final JWTAuthenticationFilter jwtAuthFilter;
    private final AuthenticationProvider authenticationProvider;



    /**     * Configures the security filter chain.
     *
     * Flow:
     * 1. Disable CSRF (not needed for stateless APIs)
     * 2. Define authorization rules:
     *    - Permit all Actuator endpoints
     *    - Permit auth endpoints
     *    - Role-based access for admin and user endpoints
     *    - Authenticate all other requests
     * 3. Set session management to stateless
     * 4. Add JWT authentication filter before username/password filter
     *
     * @param http HttpSecurity object to configure
     * @return Configured SecurityFilterChain
     * @throws Exception In case of configuration errors
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // 1. Allow Actuator (Prometheus) - The "Bulletproof" way
                        .requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll()

                        // 2. Allow Auth endpoints
                        .requestMatchers("/api/v1/auth/**").permitAll()

                        // 3. Role-based access
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/reports/**").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/api/v1/reports/test-auth").authenticated()

                        // 4. Everything else
                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}