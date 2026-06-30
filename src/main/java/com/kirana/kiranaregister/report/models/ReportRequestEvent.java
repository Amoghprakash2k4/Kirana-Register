package com.kirana.kiranaregister.report.models;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@AllArgsConstructor
@NoArgsConstructor
/**
 * ReportRequestEvent
 * ------------------
 *
 * Event published to Kafka when a report is requested.
 *
 * This event is immutable and represents
 * a single intent to generate a report.
 */
public class ReportRequestEvent {

    private UUID reportId;
    private Integer requestedBy;
    private Integer targetUserId;
    private LocalDateTime fromDate;
    private LocalDateTime toDate;
}
