package com.kirana.kiranaregister.report.service;

import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
/**
 * ReportProducer
 * --------------
 *
 * Responsible for publishing report request events to Kafka.
 *
 * This class acts as the bridge between:
 * - Synchronous HTTP layer
 * - Asynchronous reporting pipeline
 */
public class ReportProducer {

    private static final String TOPIC = "report-requests";

    private final KafkaTemplate<String, ReportRequestEvent> kafkaTemplate;

    public void publish(ReportRequestEvent event) {
        kafkaTemplate.send(TOPIC, event.getReportId().toString(), event);
    }
}
