package com.hyrrapp.jobs.kafka;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEvent;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEventRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobSearchOutboxPublisherTest {

    @Mock
    private JobSearchOutboxEventRepository outboxRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Captor
    private ArgumentCaptor<ProducerRecord<String, String>> recordCaptor;

    private JobSearchKafkaProducerProperties properties;
    private JobSearchOutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        properties = new JobSearchKafkaProducerProperties();
        properties.setRequestTimeoutMs(1000);
        properties.setMaxPublishRetries(5);
        publisher = new JobSearchOutboxPublisher(outboxRepository, kafkaTemplate, properties);
    }

    private JobSearchOutboxEvent createPendingEvent(int retryCount) {
        JobSearchOutboxEvent event = new JobSearchOutboxEvent();
        event.setId(1L);
        event.setEventId(UUID.randomUUID().toString());
        event.setEventType("JobSearchEvent");
        event.setAggregateId(8819L);
        event.setAggregateType("JOB_POSTING");
        event.setAggregateVersion(1L);
        event.setAction(SearchOutboxAction.CREATED);
        event.setTenantId(1001L);
        event.setOccurredAt(Instant.now());
        event.setStatus(SearchOutboxStatus.PENDING);
        event.setRetryCount(retryCount);
        event.setCorrelationId("corr-req-12345");
        event.setPayload("{\"title\":\"Senior Backend Engineer\",\"status\":\"OPEN\"}");
        return event;
    }

    @Test
    @DisplayName("Successful broker ACK transitions status from PENDING to PUBLISHED with publishedAt timestamp")
    void testSuccessfulPublication_transitionsToPublished() {
        JobSearchOutboxEvent event = createPendingEvent(0);

        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition(HuspKafkaTopicCatalog.TOPIC_JOBS, 0),
                0L, 0, 1000L, 0, 0
        );
        SendResult<String, String> sendResult = new SendResult<>(null, metadata);
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(sendResult);

        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        boolean success = publisher.publishSingleEvent(event);

        assertThat(success).isTrue();
        assertThat(event.getStatus()).isEqualTo(SearchOutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getErrorMessage()).isNull();

        verify(kafkaTemplate).send(recordCaptor.capture());
        ProducerRecord<String, String> record = recordCaptor.getValue();
        assertThat(record.topic()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(record.key()).isEqualTo("1001:8819");
        assertThat(record.value()).isEqualTo(event.getPayload());

        // Verify governance headers
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_EVENT_ID).value())
                .isEqualTo(event.getEventId().getBytes());
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_TENANT_ID).value())
                .isEqualTo("1001".getBytes());
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE).value())
                .isEqualTo("JOB_POSTING".getBytes());
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID).value())
                .isEqualTo("8819".getBytes());
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_VERSION).value())
                .isEqualTo("1".getBytes());
        assertThat(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_CORRELATION_ID).value())
                .isEqualTo("corr-req-12345".getBytes());

        verify(outboxRepository).save(event);
    }

    @Test
    @DisplayName("Broker failure leaves status as PENDING, increments retry count, and never marks PUBLISHED")
    void testFailedPublication_incrementsRetry_neverMarksPublished() {
        JobSearchOutboxEvent event = createPendingEvent(1);

        CompletableFuture<SendResult<String, String>> future = new CompletableFuture<>();
        future.completeExceptionally(new RuntimeException("Connection refused to Kafka broker"));

        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        boolean success = publisher.publishSingleEvent(event);

        assertThat(success).isFalse();
        assertThat(event.getStatus()).isEqualTo(SearchOutboxStatus.PENDING);
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getRetryCount()).isEqualTo(2);
        assertThat(event.getErrorMessage()).contains("Connection refused");

        verify(outboxRepository).save(event);
    }

    @Test
    @DisplayName("Exhausted retries transitions status to FAILED and forwards to DLT")
    void testExhaustedRetries_transitionsToFailedAndRoutesToDlt() {
        JobSearchOutboxEvent event = createPendingEvent(4); // 4 retries already

        CompletableFuture<SendResult<String, String>> future = new CompletableFuture<>();
        future.completeExceptionally(new RuntimeException("Broker broker-1:9094 timed out"));

        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        boolean success = publisher.publishSingleEvent(event);

        assertThat(success).isFalse();
        assertThat(event.getStatus()).isEqualTo(SearchOutboxStatus.FAILED);
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getRetryCount()).isEqualTo(5);
        assertThat(event.getErrorMessage()).contains("timed out");

        // Verify sent once to main topic and once to DLT
        verify(kafkaTemplate, times(2)).send(recordCaptor.capture());
        List<ProducerRecord<String, String>> captured = recordCaptor.getAllValues();
        assertThat(captured.get(0).topic()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(captured.get(1).topic()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT);
        assertThat(captured.get(1).key()).isEqualTo("1001:8819");

        verify(outboxRepository).save(event);
    }

    @Test
    @DisplayName("Batch publishing processes pending events up to maxBatchSize")
    void testPublishPendingEventsBatch() {
        JobSearchOutboxEvent event1 = createPendingEvent(0);
        JobSearchOutboxEvent event2 = createPendingEvent(0);

        when(outboxRepository.findByStatusOrderByCreatedAtAsc(SearchOutboxStatus.PENDING))
                .thenReturn(List.of(event1, event2));

        RecordMetadata metadata = new RecordMetadata(new TopicPartition(HuspKafkaTopicCatalog.TOPIC_JOBS, 0), 0L, 0, 1000L, 0, 0);
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<>(null, metadata)));

        int processed = publisher.publishPendingEvents(1); // limit to 1
        assertThat(processed).isEqualTo(1);
        assertThat(event1.getStatus()).isEqualTo(SearchOutboxStatus.PUBLISHED);
        assertThat(event2.getStatus()).isEqualTo(SearchOutboxStatus.PENDING); // not processed
    }
}

