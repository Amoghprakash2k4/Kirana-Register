package com.kirana.kiranaregister.report.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

/**
 * ReportResponseDto
 * -----------------
 *
 * Lightweight DTO returned to clients when a report is requested.
 *
 * Purpose:
 * - Encapsulates the minimal response needed for asynchronous workflows.
 * - Allows the client to:
 *   1. Store the reportId
 *   2. Poll the GET /reports/{reportId} endpoint later
 *
 * Design Notes:
 * - The status will always be PROCESSING at creation time.
 * - Final status (COMPLETED / FAILED) is retrieved via the fetch API.
 * - This DTO avoids returning heavy report payloads prematurely.
 */
@Data
@AllArgsConstructor
public class ReportResponseDto {

    /**
     * Unique identifier of the requested report.
     *
     * Used by the client to:
     * - Poll report status
     * - Fetch final results once processing completes
     */
    private UUID reportId;

    /**
     * Current lifecycle status of the report.
     *
     * Expected values:
     * - PROCESSING → Report is being generated asynchronously
     * - COMPLETED  → Report generation finished successfully
     * - FAILED     → Report generation failed
     *
     * At creation time this is always PROCESSING.
     */
    private String status;
}
