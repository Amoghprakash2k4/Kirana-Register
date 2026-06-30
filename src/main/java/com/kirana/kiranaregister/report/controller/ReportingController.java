package com.kirana.kiranaregister.report.controller;

import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.service.ReportingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * ReportingController
 * -------------------
 *
 * REST controller responsible for handling all HTTP requests
 * related to financial report generation and retrieval.
 *
 * Responsibilities:
 * - Accept report generation requests from authenticated users
 * - Delegate business logic to ReportingService
 * - Return an immediate 202 Accepted response for async processing
 * - Enforce user-level isolation when fetching reports
 *
 * Design Notes:
 * - Report generation is asynchronous (Kafka-based).
 * - This controller never blocks on long-running calculations.
 * - Authentication is handled via JWT and Spring Security.
 * - Ownership checks are enforced in the service layer.
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportingController {

    /**
     * Service layer handling report-related business logic.
     */
    private final ReportingService reportingService;

    /**
     * Request a new financial report.
     *
     * Flow:
     * 1. Extract authenticated user identity from JWT
     * 2. Delegate report creation to ReportingService
     * 3. Return 202 Accepted with reportId and PROCESSING status
     *
     * Important:
     * - This endpoint is non-blocking.
     * - Actual report generation happens asynchronously via Kafka.
     * - Rate limiting is enforced in the service layer.
     *
     * @param dto             Report request details (date range, target user)
     * @param authentication Spring Security authentication object (JWT-backed)
     * @return 202 Accepted response containing reportId and status=PROCESSING
     */
    @PostMapping
    public ResponseEntity<?> requestReport(
            @RequestBody ReportRequestDto dto,
            Authentication authentication
    ) {
        Integer requesterId = Integer.valueOf(authentication.getName());

        UUID reportId = reportingService.createReportRequest(requesterId, dto);

        return ResponseEntity.accepted().body(
                new ReportResponseDto(reportId, "PROCESSING")
        );
    }

    /**
     * Fetch an existing financial report by its ID.
     *
     * Access Rules:
     * - A user may only fetch reports they originally requested.
     * - Cross-user access is forbidden and results in AccessDeniedException.
     *
     * Flow:
     * 1. Extract authenticated user identity from JWT
     * 2. Delegate retrieval and ownership validation to ReportingService
     * 3. Return the report JSON if authorized
     *
     * Possible States Returned:
     * - PROCESSING → Report is still being generated
     * - COMPLETED  → Report generation finished successfully
     * - FAILED     → Report generation failed
     *
     * @param reportId        Unique identifier of the report
     * @param authentication Spring Security authentication object (JWT-backed)
     * @return 200 OK response containing the report document
     */
    @GetMapping("/{reportId}")
    public ResponseEntity<?> getReport(
            @PathVariable UUID reportId,
            Authentication authentication
    ) {
        Integer requesterId = Integer.valueOf(authentication.getName());

        ReportEntity report =
                reportingService.getReport(reportId, requesterId);

        return ResponseEntity.ok(report);
    }
}
