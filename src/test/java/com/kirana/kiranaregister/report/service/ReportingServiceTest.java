package com.kirana.kiranaregister.report.service;

import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.controller.ReportRequestDto;
import com.kirana.kiranaregister.report.exception.RateLimitExceededException;
import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The type Reporting service test.
 */
@ExtendWith(MockitoExtension.class)
class ReportingServiceTest {

    @Mock
    private ReportRepository reportRepository;
    @Mock
    private ReportProducer reportProducer;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    // Use a real SimpleMeterRegistry instead of a Mock
    private MeterRegistry meterRegistry = new SimpleMeterRegistry();

    private ReportingService reportingService;

    /**
     * Sets up.
     */
    @BeforeEach
    void setUp() {
        // Mock Redis operations chain
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        // Manually construct the service to inject the real MeterRegistry
        // (Lombok @RequiredArgsConstructor generates this constructor)
        reportingService = new ReportingService(
                reportRepository,
                reportProducer,
                redisTemplate,
                meterRegistry
        );

        // Manually trigger initMetrics because @PostConstruct doesn't run in unit tests
        reportingService.initMetrics();
    }

    /**
     * Create report request success.
     */
    @Test
    void createReportRequest_Success() {
        // Arrange
        Integer requesterId = 101;
        ReportRequestDto dto = new ReportRequestDto();
        dto.setTargetUserId(202);
        dto.setFromDate(LocalDateTime.now().minusDays(7));
        dto.setToDate(LocalDateTime.now());

        when(valueOperations.increment(anyString())).thenReturn(1L);

        // Act
        UUID reportId = reportingService.createReportRequest(requesterId, dto);

        // Assert
        assertThat(reportId).isNotNull();

        verify(reportRepository).save(argThat(report ->
                report.getStatus().equals("PROCESSING") &&
                        report.getRequestedBy().equals(requesterId)
        ));

        verify(reportProducer).publish(any(ReportRequestEvent.class));
        verify(redisTemplate).expire(eq("rate_limit:report:101"), any(Duration.class));
    }


    /**
     * Create report request rate limit exceeded.
     */
    @Test
    void createReportRequest_RateLimitExceeded() {
        // Arrange
        Integer requesterId = 101;
        ReportRequestDto dto = new ReportRequestDto();

        // Simulate that the limit (3) has been exceeded
        when(valueOperations.increment(anyString())).thenReturn(4L);

        // Act & Assert
        assertThatThrownBy(() -> reportingService.createReportRequest(requesterId, dto))
                .isInstanceOf(RateLimitExceededException.class) //
                .hasMessageContaining("Rate limit exceeded");

        // Verify that the counter in our real registry was incremented
        assertThat(meterRegistry.counter("rate_limit_blocked_total", "type", "report").count())
                .isEqualTo(1.0);

        // Verify strict isolation: no DB save, no Kafka publish
        verifyNoInteractions(reportRepository);
        verifyNoInteractions(reportProducer);
    }

    /**
     * Gets report success.
     */
    @Test
    void getReport_Success() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        Integer requesterId = 101;
        ReportEntity entity = new ReportEntity();
        entity.setId(reportId);
        entity.setRequestedBy(requesterId);

        when(reportRepository.findById(reportId)).thenReturn(Optional.of(entity));

        // Act
        ReportEntity result = reportingService.getReport(reportId, requesterId);

        // Assert
        assertThat(result).isEqualTo(entity);
    }

    /**
     * Gets report access denied.
     */
    @Test
    void getReport_AccessDenied() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        Integer requesterId = 101;
        Integer ownerId = 999;

        ReportEntity entity = new ReportEntity();
        entity.setId(reportId);
        entity.setRequestedBy(ownerId);

        when(reportRepository.findById(reportId)).thenReturn(Optional.of(entity));

        // Act & Assert
        assertThatThrownBy(() -> reportingService.getReport(reportId, requesterId))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Access denied");
    }


    /**
     * Create report request enforces limit of three.
     */
    @Test
    void createReportRequest_EnforcesLimitOfThree() {
        // Arrange
        Integer userId = 101;
        ReportRequestDto dto = new ReportRequestDto();

        // Simulate current count in Redis
        // Case 1: Count is 1 (Allowed)
        when(valueOperations.increment(anyString())).thenReturn(1L);
        reportingService.createReportRequest(userId, dto); // Should succeed

        // Case 2: Count is 2 (Allowed)
        when(valueOperations.increment(anyString())).thenReturn(2L);
        reportingService.createReportRequest(userId, dto); // Should succeed

        // Case 3: Count is 3 (Allowed - Limit Reached)
        when(valueOperations.increment(anyString())).thenReturn(3L);
        reportingService.createReportRequest(userId, dto); // Should succeed

        // Case 4: Count is 4 (Blocked)
        when(valueOperations.increment(anyString())).thenReturn(4L);

        // Assert
        assertThatThrownBy(() -> reportingService.createReportRequest(userId, dto))
                .isInstanceOf(RateLimitExceededException.class) //
                .hasMessageContaining("only request 3 reports");

        // Verify that we didn't process the 4th report
        // (We called createReportRequest 4 times, but verify save was called only 3 times)
        verify(reportRepository, times(3)).save(any(ReportEntity.class));
    }
}