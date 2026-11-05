package com.hyrrapp.jobs.kafka;

import com.hyrrapp.common.search.kafka.HuspKafkaKeyBuilder;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEvent;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Reliable Outbox-to-Kafka publisher bridge for HUSP.
 * <p>
 * Reads pending outbox events from PostgreSQL and publishes them to Kafka with:
 * <ul>
 *   <li>Guaranteed deterministic partition keys (tenantId:aggregateId)</li>
 *   <li>Standardized governance headers for tracing and tenant safety</li>
 *   <li>Strict verification of broker acknowledgment (never marks PUBLISHED before ACK)</li>
 *   <li>Retry tracking and automatic Dead-Letter Topic (DLT) routing on exhausted retries</li>
 * </ul>
 */
@Slf4j
@Service
public class JobSearchOutboxPublisher {

    private final JobSearchOutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JobSearchKafkaProducerProperties properties;

    public JobSearchOutboxPublisher(
            JobSearchOutboxEventRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            JobSearchKafkaProducerProperties properties) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    /**
     * Publishes a batch of pending outbox events to Kafka.
     *
     * @param maxBatchSize maximum events to process in this run
     * @return count of successfully published events
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int publishPendingEvents(int maxBatchSize) {
        List<JobSearchOutboxEvent> pendingEvents = outboxRepository.findByStatusOrderByCreatedAtAsc(SearchOutboxStatus.PENDING);
        if (pendingEvents.isEmpty()) {
            return 0;
        }

        int limit = Math.min(pendingEvents.size(), maxBatchSize);
        int successCount = 0;

        for (int i = 0; i < limit; i++) {
            JobSearchOutboxEvent event = pendingEvents.get(i);
            boolean published = publishSingleEvent(event);
            if (published) {
                successCount++;
            }
        }

        return successCount;
    }

    /**
     * Publishes a single outbox event to Kafka with strict delivery verification.
     *
     * @param event outbox event to publish
     * @return true if broker acknowledged delivery and status updated to PUBLISHED; false otherwise
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean publishSingleEvent(JobSearchOutboxEvent event) {
        String topic = HuspKafkaTopicCatalog.resolveTopicForAggregate(event.getAggregateType());
        String tenantStr = String.valueOf(event.getTenantId());
        String aggregateStr = String.valueOf(event.getAggregateId());
        String partitionKey = HuspKafkaKeyBuilder.buildPartitionKey(tenantStr, aggregateStr);

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, partitionKey, event.getPayload());

        // Attach governance headers
        addHeader(record, HuspKafkaTopicCatalog.HEADER_EVENT_ID, event.getEventId());
        addHeader(record, HuspKafkaTopicCatalog.HEADER_TENANT_ID, tenantStr);
        addHeader(record, HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE, event.getAggregateType());
        addHeader(record, HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID, aggregateStr);
        addHeader(record, HuspKafkaTopicCatalog.HEADER_AGGREGATE_VERSION, String.valueOf(event.getAggregateVersion()));
        if (event.getCorrelationId() != null) {
            addHeader(record, HuspKafkaTopicCatalog.HEADER_CORRELATION_ID, event.getCorrelationId());
        }

        try {
            CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(record);
            // Wait for broker delivery confirmation (ACK)
            SendResult<String, String> result = future.get(properties.getRequestTimeoutMs(), TimeUnit.MILLISECONDS);

            log.info("Kafka publication confirmed for eventId={}, topic={}, partition={}, offset={}",
                    event.getEventId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());

            event.setStatus(SearchOutboxStatus.PUBLISHED);
            event.setPublishedAt(Instant.now());
            event.setErrorMessage(null);
            outboxRepository.save(event);
            return true;

        } catch (Exception ex) {
            String errorMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            log.error("Failed to publish outbox eventId={} to Kafka: {}", event.getEventId(), errorMsg);

            event.setRetryCount(event.getRetryCount() + 1);
            event.setErrorMessage(errorMsg != null && errorMsg.length() > 1000 ? errorMsg.substring(0, 1000) : errorMsg);

            if (event.getRetryCount() >= properties.getMaxPublishRetries()) {
                log.warn("Exceeded max publish retries ({}) for eventId={}. Transitioning to FAILED and routing to DLT",
                        properties.getMaxPublishRetries(), event.getEventId());
                event.setStatus(SearchOutboxStatus.FAILED);
                routeToDeadLetterTopic(event, partitionKey, errorMsg);
            }

            outboxRepository.save(event);
            return false;
        }
    }

    /**
     * Forwards an unprocessable or exhausted event to the designated Dead-Letter Topic.
     */
    private void routeToDeadLetterTopic(JobSearchOutboxEvent event, String partitionKey, String errorReason) {
        try {
            ProducerRecord<String, String> dltRecord = new ProducerRecord<>(
                    HuspKafkaTopicCatalog.TOPIC_JOBS_DLT,
                    partitionKey,
                    event.getPayload()
            );
            addHeader(dltRecord, HuspKafkaTopicCatalog.HEADER_EVENT_ID, event.getEventId());
            addHeader(dltRecord, HuspKafkaTopicCatalog.HEADER_TENANT_ID, String.valueOf(event.getTenantId()));
            addHeader(dltRecord, "X-DLT-Reason", errorReason != null ? errorReason : "MaxRetriesExceeded");
            addHeader(dltRecord, "X-Original-Topic", HuspKafkaTopicCatalog.TOPIC_JOBS);

            kafkaTemplate.send(dltRecord);
            log.info("Forwarded failed outbox eventId={} to DLT topic={}", event.getEventId(), HuspKafkaTopicCatalog.TOPIC_JOBS_DLT);
        } catch (Exception dltEx) {
            log.error("Failed to route eventId={} to DLT: {}", event.getEventId(), dltEx.getMessage());
        }
    }

    private void addHeader(ProducerRecord<String, String> record, String key, String value) {
        if (value != null) {
            record.headers().add(new RecordHeader(key, value.getBytes(StandardCharsets.UTF_8)));
        }
    }
}

