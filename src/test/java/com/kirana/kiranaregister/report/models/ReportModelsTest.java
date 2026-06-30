package com.kirana.kiranaregister.report.models;

import com.kirana.kiranaregister.report.controller.ReportRequestDto;
import com.kirana.kiranaregister.report.controller.ReportResponseDto;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The type Report models test.
 */
class ReportModelsTest {

    /**
     * Test report request dto.
     */
    @Test
    void testReportRequestDto() {
        ReportRequestDto dto = new ReportRequestDto();
        LocalDateTime now = LocalDateTime.now();
        dto.setFromDate(now);
        dto.setToDate(now);
        dto.setTargetUserId(10);

        assertThat(dto.getFromDate()).isEqualTo(now);
        assertThat(dto.getTargetUserId()).isEqualTo(10);
    }

    /**
     * Test report response dto.
     */
    @Test
    void testReportResponseDto() {
        UUID id = UUID.randomUUID();
        ReportResponseDto dto = new ReportResponseDto(id, "PROCESSING");

        assertThat(dto.getReportId()).isEqualTo(id);
        assertThat(dto.getStatus()).isEqualTo("PROCESSING");
    }

    /**
     * Test report request event constructor.
     */
    @Test
    void testReportRequestEvent_Constructor() {
        UUID id = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        ReportRequestEvent event = new ReportRequestEvent(id, 1, 2, now, now);

        assertThat(event.getReportId()).isEqualTo(id);
        assertThat(event.getRequestedBy()).isEqualTo(1);
    }
}