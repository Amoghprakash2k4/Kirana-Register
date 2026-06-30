package com.kirana.kiranaregister.report.service;

//package com.kirana.kiranaregister.Reporting.kafka;

import com.kirana.kiranaregister.report.ReportEntity;
import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import com.kirana.kiranaregister.report.repository.ReportRepository;
import com.kirana.kiranaregister.Transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
/**
 * ReportConsumer
 * --------------
 *
 * Kafka consumer responsible for processing report requests.
 *
 * Responsibilities:
 * - Listen to report request events
 * - Generate reports asynchronously
 * - Persist report results
 *
 * This runs in the background and does NOT block user requests.
 */
public class ReportConsumer {

    private final ReportRepository reportRepository;
    private final TransactionRepository transactionRepository;

    @KafkaListener(topics = "report-requests", groupId = "report-consumers")
    public void consume(ReportRequestEvent event) {
        /**
         * Report RequestEvent because in spring json -> java object which required json deserializer
         */

        ReportEntity report =
                reportRepository.findById(event.getReportId())
                        .orElseThrow();

        try {
            BigDecimal credits =
                    transactionRepository.sumCredits(
                            event.getTargetUserId(),
                            event.getFromDate(),
                            event.getToDate()
                    );

            BigDecimal debits =
                    transactionRepository.sumDebits(
                            event.getTargetUserId(),
                            event.getFromDate(),
                            event.getToDate()
                    );

            report.setTotalCredits(credits);
            report.setTotalDebits(debits);
            report.setNetFlow(credits.subtract(debits));
            report.setStatus("COMPLETED");

        } catch (Exception e) {
            report.setStatus("FAILED");
        }

        reportRepository.save(report);
    }
}

