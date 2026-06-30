package com.kirana.kiranaregister.report.service;

import com.kirana.kiranaregister.Transaction.repository.TransactionRepository;
import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * The type Report consumer test.
 */
@ExtendWith(MockitoExtension.class)
class ReportConsumerTest {

    @Mock private ReportRepository reportRepository;
    @Mock private TransactionRepository transactionRepository;

    @InjectMocks
    private ReportConsumer reportConsumer;

    /**
     * Consume success calculates flows.
     */
    @Test
    void consume_Success_CalculatesFlows() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        ReportRequestEvent event = new ReportRequestEvent(
                reportId, 1, 2, LocalDateTime.now(), LocalDateTime.now()
        );

        ReportEntity entity = new ReportEntity();
        entity.setId(reportId);
        entity.setStatus("PROCESSING");

        when(reportRepository.findById(reportId)).thenReturn(Optional.of(entity));

        // Mock DB returns
        when(transactionRepository.sumCredits(any(), any(), any())).thenReturn(new BigDecimal("100.00"));
        when(transactionRepository.sumDebits(any(), any(), any())).thenReturn(new BigDecimal("40.00"));

        // Act
        reportConsumer.consume(event);

        // Assert
        ArgumentCaptor<ReportEntity> captor = ArgumentCaptor.forClass(ReportEntity.class);
        verify(reportRepository).save(captor.capture());

        ReportEntity saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo("COMPLETED");
        assertThat(saved.getTotalCredits()).isEqualTo(new BigDecimal("100.00"));
        assertThat(saved.getTotalDebits()).isEqualTo(new BigDecimal("40.00"));
        // 100 - 40 = 60
        assertThat(saved.getNetFlow()).isEqualTo(new BigDecimal("60.00"));
    }

    /**
     * Consume failure updates status to failed.
     */
    @Test
    void consume_Failure_UpdatesStatusToFailed() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        ReportRequestEvent event = new ReportRequestEvent(
                reportId, 1, 2, LocalDateTime.now(), LocalDateTime.now()
        );

        when(reportRepository.findById(reportId)).thenReturn(Optional.of(new ReportEntity()));
        // Simulate DB Error
        when(transactionRepository.sumCredits(any(), any(), any())).thenThrow(new RuntimeException("DB Down"));

        // Act
        reportConsumer.consume(event);

        // Assert
        ArgumentCaptor<ReportEntity> captor = ArgumentCaptor.forClass(ReportEntity.class);
        verify(reportRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("FAILED");
    }
}