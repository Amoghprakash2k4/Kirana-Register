package com.kirana.kiranaregister.report.service;

import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * The type Report producer test.
 */
@ExtendWith(MockitoExtension.class)
class ReportProducerTest {

    @Mock
    private KafkaTemplate<String, ReportRequestEvent> kafkaTemplate;

    @InjectMocks
    private ReportProducer reportProducer;

    /**
     * Publish sends message to kafka.
     */
    @Test
    void publish_SendsMessageToKafka() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        ReportRequestEvent event = new ReportRequestEvent(
                reportId, 1, 2, LocalDateTime.now(), LocalDateTime.now()
        );

        // Act
        reportProducer.publish(event);

        // Assert
        verify(kafkaTemplate).send(eq("report-requests"), eq(reportId.toString()), eq(event));
    }
}