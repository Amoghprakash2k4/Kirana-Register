package com.kirana.kiranaregister.report.controller;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;
/**
 * ReportResponseDto
 * -----------------
 *
 * Represents the immediate response returned
 * after a report request is submitted.
 *
 * NOTE:
 * This does NOT contain the report itself.
 * It only confirms that the request was accepted.
 */
@Getter
@AllArgsConstructor
public class ReportResponseDto {
    private UUID reportId;
    private String status;
}
