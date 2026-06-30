package com.kirana.kiranaregister.report.service;

import com.kirana.kiranaregister.report.controller.ReportRequestDto;
import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.exception.RateLimitExceededException;
import com.kirana.kiranaregister.report.service.ReportProducer;
import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ReportingService
 * ----------------
 *
 * Service layer responsible for handling all business logic
 * related to report request creation and retrieval.
 *
 * Responsibilities:
 * - Enforce per-user rate limiting using Redis
 * - Persist report metadata with PROCESSING status
 * - Publish report request events to Kafka for async processing
 * - Enforce user-level access control when fetching reports
 * - Track observability metrics for blocked requests
 *
 * IMPORTANT:
 * - This service does NOT generate reports.
 * - Heavy computation is delegated to Kafka consumers.
 * - This service only coordinates intent, persistence, and messaging.
 */
@Service
@RequiredArgsConstructor
public class ReportingService {

    /**
     * Repository for persisting and fetching report metadata (MongoDB).
     */
    private final ReportRepository reportRepository;

    /**
     * Kafka producer used to publish report request events.
     */
    private final ReportProducer reportProducer;

    /**
     * Redis template used for fixed-window rate limiting.
     */
    private final StringRedisTemplate redisTemplate;

    /**
     * Micrometer registry used to publish application metrics.
     */
    private final MeterRegistry meterRegistry;

    // ===== RATE LIMIT CONFIG =====

    /**
     * Maximum number of report requests allowed per user per minute.
     */
    private static final int MAX_REQ_PER_MIN = 3;

    // ===== METRICS =====

    /**
     * Metric tracking how many report requests were blocked
     * by the rate limiter.
     */
    private Counter reportRateLimitBlockedCounter;

    /**
     * Initializes Micrometer metrics after dependency injection.
     */
    @PostConstruct
    void initMetrics() {
        this.reportRateLimitBlockedCounter =
                Counter.builder("rate_limit_blocked_total")
                        .description("Total number of report requests blocked by rate limiter")
                        .tag("type", "report")
                        .register(meterRegistry);
    }

    // ================= CREATE REPORT =================

    /**
     * Creates a new asynchronous report request.
     *
     * Flow:
     * 1. Enforce per-user rate limiting using Redis
     * 2. Generate a unique report ID (UUID)
     * 3. Persist report metadata with PROCESSING status
     * 4. Publish a report request event to Kafka
     * 5. Return the report ID immediately
     *
     * Failure Handling:
     * - If Kafka publish fails, the report status is updated to FAILED.
     * - An exception is thrown to the caller for visibility.
     *
     * @param requesterId ID of the user making the request
     * @param dto         Report request details (date range, target user)
     * @return Unique identifier of the created report
     */
    public UUID createReportRequest(Integer requesterId, ReportRequestDto dto) {

        checkRateLimit(requesterId);

        UUID reportId = UUID.randomUUID();

        ReportEntity report = new ReportEntity();
        report.setId(reportId);
        report.setRequestedBy(requesterId);
        report.setTargetUserId(dto.getTargetUserId());
        report.setFromDate(dto.getFromDate());
        report.setToDate(dto.getToDate());
        report.setStatus("PROCESSING");
        report.setCreatedAt(LocalDateTime.now());

        reportRepository.save(report);

        try {
            reportProducer.publish(
                    new ReportRequestEvent(
                            reportId,
                            requesterId,
                            dto.getTargetUserId(),
                            dto.getFromDate(),
                            dto.getToDate()
                    )
            );
        } catch (Exception e) {
            report.setStatus("FAILED");
            reportRepository.save(report);
            throw new RuntimeException("Failed to publish report request", e);
        }

        return reportId;
    }

    // ================= GET REPORT =================

    /**
     * Fetches a report by its unique identifier.
     *
     * Access Rules:
     * - A user may only access reports they originally requested.
     * - Cross-user access is forbidden.
     *
     * @param reportId    Unique identifier of the report
     * @param requesterId ID of the requesting user
     * @return The report entity
     * @throws RuntimeException if the report does not exist or access is denied
     */
    public ReportEntity getReport(UUID reportId, Integer requesterId) {

        ReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("Report not found"));

        if (!report.getRequestedBy().equals(requesterId)) {
            throw new RuntimeException("Access denied");
        }

        return report;
    }

    // ================= RATE LIMITER =================

    /**
     * Enforces a per-user fixed-window rate limit for report requests.
     *
     * Implementation:
     * - Uses Redis atomic INCR to count requests.
     * - Sets a TTL of 1 minute on first request.
     * - Rejects requests exceeding MAX_REQ_PER_MIN.
     *
     * Redis Key Format:
     * rate_limit:report:{userId}
     *
     * @param userId ID of the user making the request
     * @throws RateLimitExceededException if the rate limit is exceeded
     */
    private void checkRateLimit(Integer userId) {

        String key = "rate_limit:report:" + userId;

        Long count = redisTemplate.opsForValue().increment(key);

        if (count != null && count == 1) {
            redisTemplate.expire(key, Duration.ofMinutes(1));
        }

        if (count != null && count > MAX_REQ_PER_MIN) {
            reportRateLimitBlockedCounter.increment();
            throw new RateLimitExceededException(
                    "Rate limit exceeded: You can only request "
                            + MAX_REQ_PER_MIN + " reports per minute."
            );
        }
    }
}
