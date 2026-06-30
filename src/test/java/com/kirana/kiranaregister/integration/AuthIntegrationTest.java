package com.kirana.kiranaregister.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration test for Authentication flow.
 * Tests user registration and login with real database.
 */
class AuthIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    /**
     * Generates a GUARANTEED unique email using UUID + timestamp + nano time.
     * This ensures NO collisions even if cleanup fails.
     */
    private String generateUniqueEmail(String prefix) {
        return prefix + "." +
                UUID.randomUUID().toString() + "." +
                System.currentTimeMillis() + "." +
                System.nanoTime() +
                "@test.com";
    }

    @Test
    void shouldRegisterAndLoginUser() throws Exception {
        String email = generateUniqueEmail("john.doe");
        String password = "SecurePass@123";

        System.out.println("=== Test: shouldRegisterAndLoginUser ===");
        System.out.println("Email: " + email);

        // 1. Register a new user
        RegisterRequest registerRequest = RegisterRequest.builder()
                .email(email)
                .password(password)
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists());

        System.out.println("✓ Registration successful");

        // 2. Login with the same user
        AuthenticationRequest loginRequest = AuthenticationRequest.builder()
                .email(email)
                .password(password)
                .build();

        mockMvc.perform(post("/api/v1/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists());

        System.out.println("✓ Login successful");
    }

    @Test
    void shouldFailLogin_WithWrongPassword() throws Exception {
        String email = generateUniqueEmail("test.user");
        String correctPassword = "CorrectPass@123";
        String wrongPassword = "WrongPass@123";

        System.out.println("=== Test: shouldFailLogin_WithWrongPassword ===");
        System.out.println("Email: " + email);

        // 1. Register user
        RegisterRequest registerRequest = RegisterRequest.builder()
                .email(email)
                .password(correctPassword)
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk());

        System.out.println("✓ Registration successful");

        // 2. Try to login with wrong password
        AuthenticationRequest loginRequest = AuthenticationRequest.builder()
                .email(email)
                .password(wrongPassword)
                .build();

        mockMvc.perform(post("/api/v1/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().is4xxClientError());

        System.out.println("✓ Login correctly failed with wrong password");
    }
    }
