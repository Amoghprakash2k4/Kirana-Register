package com.kirana.kiranaregister.report.config;

import com.kirana.kiranaregister.report.models.ReportRequestEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;


/**
 * KafkaConfig
 * -----------
 *
 * Central configuration class for Kafka producers and consumers
 * used by the Reporting module.
 *
 * Why this exists:
 * - Kafka setup is verbose and error-prone
 * - We define all serializers, deserializers, and factories in one place
 *
 * This config enables:
 * - Producing report request events
 * - Consuming report request events asynchronously
 *
 * IMPORTANT:
 * Transaction module does NOT wait for reporting.
 * Kafka makes reporting eventually consistent and non-blocking.
 */
@Configuration
@EnableMongoRepositories(
        basePackages = "com.kirana.kiranaregister.report.repository"
)
public class KafkaConfig {
    /**
     * Producer configuration for sending messages to Kafka.
     *
     * Used by:
     * - ReportProducer
     *
     * Serializers:
     * - Key: String
     * - Value: JSON (ReportRequestEvent)
     */

    /* =========================
       PRODUCER
       ========================= */

    @Bean
    public ProducerFactory<String, ReportRequestEvent> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        /**
         * KafkaTemplate
         * -------------
         *
         * High-level abstraction used to publish messages to Kafka topics.
         *
         * This is what the application code interacts with,
         * not the low-level Kafka client.
         */

        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);

        return new DefaultKafkaProducerFactory<>(props);
    }

    /**
     * Consumer configuration for listening to Kafka topics.
     *
     * Used by:
     * - ReportConsumer
     *
     * Deserializers:
     * - Key: String
     * - Value: JSON → ReportRequestEvent
     */
    @Bean
    public KafkaTemplate<String, ReportRequestEvent> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    /* =========================
       CONSUMER
       ========================= */
    /**
     * Kafka listener container factory.
     *
     * Controls:
     * - Consumer concurrency
     * - Error handling
     * - Message acknowledgment behavior
     */
    @Bean
    public ConsumerFactory<String, ReportRequestEvent> consumerFactory() {

        JsonDeserializer<ReportRequestEvent> jsonDeserializer =
                new JsonDeserializer<>(ReportRequestEvent.class);

        jsonDeserializer.addTrustedPackages(
                "com.kirana.kiranaregister.Reporting.kafka",
                "com.kirana.kiranaregister.report.models"
        );

        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "report-consumers");
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        return new DefaultKafkaConsumerFactory<>(
                props,
                new ErrorHandlingDeserializer<>(new StringDeserializer()),
                new ErrorHandlingDeserializer<>(jsonDeserializer)
        );
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ReportRequestEvent>
    kafkaListenerContainerFactory() {

        ConcurrentKafkaListenerContainerFactory<String, ReportRequestEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(consumerFactory());
        return factory;
    }
}