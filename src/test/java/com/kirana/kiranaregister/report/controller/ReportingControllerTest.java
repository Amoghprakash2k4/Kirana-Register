package com.kirana.kiranaregister.report.controller;

import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.service.ReportingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * The type Reporting controller test.
 */
@ExtendWith(MockitoExtension.class)
class ReportingControllerTest {

    @Mock private ReportingService reportingService;
    @Mock private Authentication authentication;

    @InjectMocks
    private ReportingController reportingController;

    /**
     * Request report returns accepted.
     */
    @Test
    void requestReport_ReturnsAccepted() {
        // Arrange
        ReportRequestDto dto = new ReportRequestDto();
        UUID generatedId = UUID.randomUUID();

        when(authentication.getName()).thenReturn("101");
        when(reportingService.createReportRequest(eq(101), any(ReportRequestDto.class)))
                .thenReturn(generatedId);

        // Act
        ResponseEntity<?> response = reportingController.requestReport(dto, authentication);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isInstanceOf(ReportResponseDto.class);
        ReportResponseDto body = (ReportResponseDto) response.getBody();
        assertThat(body.getReportId()).isEqualTo(generatedId);
        assertThat(body.getStatus()).isEqualTo("PROCESSING");
    }

    /**
     * Gets report returns report entity.
     */


    @Test
    void getReport_ReturnsReportEntity() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        ReportEntity mockReport = new ReportEntity();
        mockReport.setId(reportId);

        when(authentication.getName()).thenReturn("101");
        when(reportingService.getReport(reportId, 101)).thenReturn(mockReport);

        // Act
        ResponseEntity<?> response = reportingController.getReport(reportId, authentication);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(mockReport);
    }
}