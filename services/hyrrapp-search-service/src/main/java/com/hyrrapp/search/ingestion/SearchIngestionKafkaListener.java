package com.hyrrapp.search.ingestion;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Ingestion Kafka Listener for HUSP search event topics.
 * <p>
 * Listens on all registered search event topics with {@code AckMode.MANUAL_IMMEDIATE}.
 * Acknowledges offsets only after verified document indexing, safe deletion, or durable DLT quarantine.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hyrrapp.search.ingestion", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SearchIngestionKafkaListener {

    private final SearchIngestionWorker ingestionWorker;

    @KafkaListener(
            topics = {
                    HuspKafkaTopicCatalog.TOPIC_JOBS,
                    HuspKafkaTopicCatalog.TOPIC_CANDIDATES,
                    HuspKafkaTopicCatalog.TOPIC_COMPANIES,
                    HuspKafkaTopicCatalog.TOPIC_CONTENT
            },
            containerFactory = "searchIngestionKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        log.info("Received search event on topic={}, partition={}, offset={}, key={}",
                record.topic(), record.partition(), record.offset(), record.key());

        try {
            SearchIngestionResult result = ingestionWorker.processEvent(record);
            log.info("Completed processing for record at topic={}, offset={} with result={}",
                    record.topic(), record.offset(), result);

            // Safe Offset Acknowledgment Invariant:
            // Commit offset only when processing successfully completed or permanently quarantined
            if (acknowledgment != null) {
                acknowledgment.acknowledge();
            }

        } catch (Exception ex) {
            log.error("Transient ingestion failure on topic={}, partition={}, offset={}. Offset NOT acknowledged: {}",
                    record.topic(), record.partition(), record.offset(), ex.getMessage());
            // Rethrow so Kafka DefaultErrorHandler can execute bounded retries
            throw ex;
        }
    }
}

