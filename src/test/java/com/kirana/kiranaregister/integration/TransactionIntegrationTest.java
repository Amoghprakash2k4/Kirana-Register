package com.kirana.kiranaregister.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.auth.service.AuthenticationService;
import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureWireMock(port = 0)
class TransactionIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuthenticationService authService;

    private String userToken;

    @BeforeEach
    void setupUser() {
        // 1. Generate a unique email
        String uniqueId = java.util.UUID.randomUUID().toString().substring(0, 8);
        String email = "trader-" + uniqueId + "@Test.com1";

        // 2. Register with password "pass@123A"
        authService.register(RegisterRequest.builder()
                .email(email)
                .password("pass@123A")
                .build());

        // 3. Authenticate with THE SAME password "pass@123A"
        userToken = "Bearer " + authService.authenticate(
                new AuthenticationRequest(email, "pass@123A")).getAccessToken(); // <--- FIXED HERE

        // 4. Stub External FX API
        stubFor(get(urlPathEqualTo("/api/v1/latest"))
                .withQueryParam("base", equalTo("USD"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"rates\": {\"EUR\": 0.92, \"INR\": 83.5}}")));
    }
    @Test
    void shouldProcessTransaction_WithRealLockingAndFx() throws Exception {
        // A. Credit 100 USD
        TransactionRequestDto credit = new TransactionRequestDto(
                "CREDIT", new BigDecimal("100.00"), "USD", "Initial Funding");

        mockMvc.perform(post("/api/v1/transactions")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(credit)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // B. Debit 50 USD
        TransactionRequestDto debit = new TransactionRequestDto(
                "DEBIT", new BigDecimal("50.00"), "USD", "Payment to Vendor");

        mockMvc.perform(post("/api/v1/transactions")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(debit)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // C. Fail on Overdraft
        TransactionRequestDto overDraft = new TransactionRequestDto(
                "DEBIT", new BigDecimal("100.00"), "USD", "Fail Me");

        mockMvc.perform(post("/api/v1/transactions")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overDraft)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_BALANCE"));
    }
}