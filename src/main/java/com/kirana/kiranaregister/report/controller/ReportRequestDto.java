package com.kirana.kiranaregister.report.controller;
import lombok.Getter;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

@Getter
@Setter
/**
 * ReportRequestDto
 * ----------------
 *
 * Represents the request payload for generating a report.
 *
 * This DTO defines:
 * - What kind of report is requested
 * - Time range for the report
 * - Optional filters
 */

public class ReportRequestDto {

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime fromDate;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime toDate;

    private Integer targetUserId;
}
