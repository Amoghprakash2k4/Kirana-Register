package com.kirana.kiranaregister.report;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
/**
 *  * ReportEntity
 *  * ------------
 *  *
 *  * Database entity representing a generated report.
 *  *
 *  * This table stores:
 *  * - Metadata about the report
 *  * - Status of report generation
 *  * - Optional report output reference
 *  */
@Document(collection = "reports") // MongoDB equivalent of @Table
public class ReportEntity {

    @Id // org.springframework.data.annotation.Id
    private UUID id;

    @Field("requested_by") // Optional: defines field name in Mongo JSON
    private Integer requestedBy;

    @Field("target_user_id")
    private Integer targetUserId;

    private LocalDateTime fromDate;
    private LocalDateTime toDate;

    // Mongo handles BigDecimal as Decimal128 automatically for precision
    private BigDecimal totalCredits;
    private BigDecimal totalDebits;
    private BigDecimal netFlow;

    private String status;

    private LocalDateTime createdAt;
}