package com.hyrrapp.jobs.kafka;

import com.hyrrapp.common.search.kafka.HuspKafkaKeyBuilder;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEvent;
import com.hyrrapp.jobs.outbox.JobSearchOutboxEventRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
@EmbeddedKafka(
        partitions = 1,
        topics = {HuspKafkaTopicCatalog.TOPIC_JOBS, HuspKafkaTopicCatalog.TOPIC_JOBS_DLT}
)
@TestPropertySource(properties = {
        "husp.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "husp.kafka.request-timeout-ms=5000",
        "husp.kafka.delivery-timeout-ms=10000"
})
class JobSearchKafkaBrokerIntegrationTest {

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @Autowired
    private JobSearchOutboxEventRepository outboxRepository;

    @Autowired
    private JobSearchOutboxPublisher outboxPublisher;

    private Consumer<String, String> testConsumer;

    @BeforeEach
    void setUp() {
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                "husp-test-group-" + UUID.randomUUID(),
                "true",
                embeddedKafkaBroker
        );
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        DefaultKafkaConsumerFactory<String, String> cf = new DefaultKafkaConsumerFactory<>(consumerProps);
        testConsumer = cf.createConsumer();
        testConsumer.subscribe(Collections.singletonList(HuspKafkaTopicCatalog.TOPIC_JOBS));
    }

    @AfterEach
    void tearDown() {
        if (testConsumer != null) {
            testConsumer.close();
        }
        outboxRepository.deleteAll();
    }

    @Test
    @DisplayName("Live broker integration: publishes outbox event to embedded Kafka, receives message, and transitions status to PUBLISHED")
    void testLiveBrokerPublishAndVerification() {
        String eventId = UUID.randomUUID().toString();
        Long tenantId = 9999L;
        Long aggregateId = 2026L;

        JobSearchOutboxEvent event = new JobSearchOutboxEvent();
        event.setEventId(eventId);
        event.setEventType("JobSearchEvent");
        event.setAggregateId(aggregateId);
        event.setAggregateType("JOB_POSTING");
        event.setAggregateVersion(1L);
        event.setAction(SearchOutboxAction.CREATED);
        event.setTenantId(tenantId);
        event.setOccurredAt(Instant.now());
        event.setStatus(SearchOutboxStatus.PENDING);
        event.setRetryCount(0);
        event.setCorrelationId("corr-test-broker-1");
        event.setPayload("{\"title\":\"Distributed Systems Engineer\",\"department\":\"Platform\"}");

        JobSearchOutboxEvent saved = outboxRepository.save(event);

        boolean published = outboxPublisher.publishSingleEvent(saved);
        assertThat(published).isTrue();

        // Verify outbox state in DB
        JobSearchOutboxEvent updated = outboxRepository.findById(saved.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(SearchOutboxStatus.PUBLISHED);
        assertThat(updated.getPublishedAt()).isNotNull();
        assertThat(updated.getErrorMessage()).isNull();

        // Verify record received on live Kafka broker
        ConsumerRecords<String, String> records = KafkaTestUtils.getRecords(testConsumer, Duration.ofSeconds(10));
        assertThat(records).isNotEmpty();

        ConsumerRecord<String, String> record = records.iterator().next();
        assertThat(record.topic()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(record.key()).isEqualTo(HuspKafkaKeyBuilder.buildPartitionKey(String.valueOf(tenantId), String.valueOf(aggregateId)));
        assertThat(record.value()).isEqualTo(event.getPayload());

        // Verify Kafka record headers
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_EVENT_ID).value()))
                .isEqualTo(eventId);
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_TENANT_ID).value()))
                .isEqualTo(String.valueOf(tenantId));
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE).value()))
                .isEqualTo("JOB_POSTING");
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID).value()))
                .isEqualTo(String.valueOf(aggregateId));
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_VERSION).value()))
                .isEqualTo("1");
        assertThat(new String(record.headers().lastHeader(HuspKafkaTopicCatalog.HEADER_CORRELATION_ID).value()))
                .isEqualTo("corr-test-broker-1");
    }
}

