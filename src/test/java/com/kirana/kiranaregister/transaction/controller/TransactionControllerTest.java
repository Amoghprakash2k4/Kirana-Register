package com.kirana.kiranaregister.transaction.controller;



import com.fasterxml.jackson.databind.ObjectMapper;
import com.kirana.kiranaregister.Transaction.controller.TransactionController;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.dto.TransactionResponseDto;
import com.kirana.kiranaregister.Transaction.exception.InsufficientBalanceException;
import com.kirana.kiranaregister.Transaction.exception.RateLimitExceededException;
import com.kirana.kiranaregister.Transaction.service.TransactionService;
import com.kirana.kiranaregister.config.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
// Import csrf
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The type Transaction controller test.
 */
@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TransactionService transactionService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserDetailsService userDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Create transaction should return 200 when request is valid.
     *
     * @throws Exception the exception
     */
    @Test
    @WithMockUser(username = "123", roles = "USER")
    void createTransaction_ShouldReturn200_WhenRequestIsValid() throws Exception {
        // 1. Arrange
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", new BigDecimal("50.00"), "USD", "Lunch");

        TransactionResponseDto response = TransactionResponseDto.builder()
                .transactionId(UUID.randomUUID())
                .status("SUCCESS")
                .originalAmount(new BigDecimal("50.00"))
                .build();

        when(transactionService.createTransaction(eq(123), any(TransactionRequestDto.class)))
                .thenReturn(response);

        // 2. Act & Assert
        mockMvc.perform(post("/api/v1/transactions")
                        .with(csrf()) // Adds a valid CSRF token to the request
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.originalAmount").value(50.00));
    }

    /**
     * Create transaction should return 400 when balance is insufficient.
     *
     * @throws Exception the exception
     */
    @Test
    @WithMockUser(username = "123", roles = "USER")
    void createTransaction_ShouldReturn400_WhenBalanceIsInsufficient() throws Exception {
        // 1. Arrange
        TransactionRequestDto request = new TransactionRequestDto("DEBIT", new BigDecimal("5000.00"), "USD", "Big withdrawal");

        // Mock service to throw the custom exception
        when(transactionService.createTransaction(eq(123), any(TransactionRequestDto.class)))
                .thenThrow(new InsufficientBalanceException("Not enough funds"));

        // 2. Act & Assert
        mockMvc.perform(post("/api/v1/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest()) // Expect HTTP 400
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_BALANCE"))
                .andExpect(jsonPath("$.message").value("Not enough funds"));
    }

    /**
     * Create transaction should return 429 when rate limit exceeded.
     *
     * @throws Exception the exception
     */
    @Test
    @WithMockUser(username = "123", roles = "USER")
    void createTransaction_ShouldReturn429_WhenRateLimitExceeded() throws Exception {
        // 1. Arrange
        TransactionRequestDto request = new TransactionRequestDto("CREDIT", BigDecimal.TEN, "USD", "Spam");

        when(transactionService.createTransaction(eq(123), any(TransactionRequestDto.class)))
                .thenThrow(new RateLimitExceededException("Too many requests"));

        // 2. Act & Assert
        mockMvc.perform(post("/api/v1/transactions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isTooManyRequests()) // Expect HTTP 429
                .andExpect(jsonPath("$.error").value("RATE_LIMIT_EXCEEDED"));
    }
}