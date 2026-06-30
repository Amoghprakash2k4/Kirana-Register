package com.kirana.kiranaregister.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.repository.TransactionRepository;
import com.kirana.kiranaregister.auth.models.AuthenticationRequest;
import com.kirana.kiranaregister.auth.models.RegisterRequest;
import com.kirana.kiranaregister.auth.service.AuthenticationService;
import com.kirana.kiranaregister.auth.user.UserRepository;
import com.kirana.kiranaregister.report.controller.ReportRequestDto;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for Report generation flow.
 * Tests the complete async workflow: Transaction creation → Report request → Kafka processing → Report completion
 */
@AutoConfigureWireMock(port = 0)
@TestPropertySource(properties = {
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.consumer.max-poll-interval-ms=30000"
})
class ReportingIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthenticationService authService;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ReportRepository reportRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private TransactionRepository transactionRepository;

    @BeforeEach
    void setupFxMock() {
        // Mock external FX API to return 1:1 for USD
        stubFor(get(urlPathEqualTo("/api/v1/latest"))
                .withQueryParam("base", equalTo("USD"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"rates\": {\"USD\": 1.0}}")));
    }

    @Test
    void shouldGenerateReportAsynchronously() throws Exception {

        // --- 1. SETUP USER ---
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        String email = "manager-" + uniqueId + "@kirana.com";
        String password = "Pass@123";

        authService.register(RegisterRequest.builder().email(email).password(password).build());
        Integer userId = userRepository.findByEmail(email).orElseThrow().getId();
        String token = "Bearer " + authService.authenticate(new AuthenticationRequest(email, password)).getAccessToken();

        // --- 2. CREATE TRANSACTION ---
        TransactionRequestDto txn = new TransactionRequestDto("CREDIT", new BigDecimal("500"), "USD", "Sales");
        MvcResult txnResult = mockMvc.perform(post("/api/v1/transactions")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(txn)))
                .andExpect(status().isOk())
                .andReturn();


        // --- 4. VERIFY TRANSACTION IS IN DATABASE ---
        BigDecimal totalCredits = transactionRepository.totalCredits(userId);

        assertThat(totalCredits)
                .withFailMessage("Transaction not committed to DB! Expected 500.00 but got: " + totalCredits)
                .isEqualByComparingTo(new BigDecimal("500.00"));

        // --- 5. REQUEST REPORT ---
        ReportRequestDto reportRequest = new ReportRequestDto();
        reportRequest.setFromDate(LocalDateTime.now().minusDays(2));
        reportRequest.setToDate(LocalDateTime.now().plusDays(2));
        reportRequest.setTargetUserId(userId);

        MvcResult result = mockMvc.perform(post("/api/v1/reports")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reportRequest)))
                .andExpect(status().isAccepted())
                .andReturn();


        // --- 6. PARSE REPORT ID ---
        String json = result.getResponse().getContentAsString();
        String reportIdStr = objectMapper.readTree(json).get("reportId").asText();
        UUID reportId = UUID.fromString(reportIdStr);
        System.out.println("Report ID: " + reportId);

        // --- 7. AWAIT ASYNC PROCESSING ---

        await().atMost(15, TimeUnit.SECONDS)
                .pollInterval(1, TimeUnit.SECONDS)
                .pollDelay(2, TimeUnit.SECONDS) // Wait 2 seconds before first poll
                .untilAsserted(() -> {
                    var report = reportRepository.findById(reportId).orElseThrow();

                    System.out.println("--- Poll ---");
                    System.out.println("Status: " + report.getStatus());
                    System.out.println("Credits: " + report.getTotalCredits());
                    System.out.println("Debits: " + report.getTotalDebits());
                    System.out.println("Net Flow: " + report.getNetFlow());

                    assertThat(report.getStatus())
                            .withFailMessage("Report stuck in " + report.getStatus() + " status")
                            .isEqualTo("COMPLETED");

                    assertThat(report.getTotalCredits())
                            .withFailMessage("Report completed but credits = " + report.getTotalCredits() + " (expected 500.00)")
                            .isEqualByComparingTo(new BigDecimal("500.00"));
                });

    }
}