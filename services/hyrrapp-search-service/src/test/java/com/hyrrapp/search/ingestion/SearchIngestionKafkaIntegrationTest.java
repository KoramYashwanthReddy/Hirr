package com.hyrrapp.search.ingestion;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
@EmbeddedKafka(
        partitions = 1,
        topics = {HuspKafkaTopicCatalog.TOPIC_JOBS, HuspKafkaTopicCatalog.TOPIC_JOBS_DLT}
)
@TestPropertySource(properties = {
        "hyrrapp.search.ingestion.enabled=true",
        "hyrrapp.search.ingestion.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "hyrrapp.search.ingestion.group-id=husp-search-ingestion-test-group",
        "hyrrapp.search.ingestion.auto-offset-reset=earliest"
})
class SearchIngestionKafkaIntegrationTest {

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @Autowired
    private SearchInboxEventRepository inboxEventRepository;

    @AfterEach
    void tearDown() {
        inboxEventRepository.deleteAll();
    }

    @Test
    @DisplayName("Live embedded broker integration: consumer ingests search event from Kafka and records PROCESSED inbox state")
    void testLiveBrokerIngestion() {
        String eventId = UUID.randomUUID().toString();
        String tenantId = "1001";
        String aggregateId = "8819";

        String payload = String.format(
                "{\"eventId\":\"%s\",\"aggregateId\":\"%s\",\"aggregateType\":\"JOB_POSTING\"," +
                "\"aggregateVersion\":1,\"action\":\"CREATED\",\"tenantId\":\"%s\"," +
                "\"occurredAt\":\"2026-11-01T21:45:00Z\",\"payload\":{\"title\":\"Senior Distributed Systems Engineer\",\"department\":\"Platform\",\"status\":\"ACTIVE\"}}",
                eventId, aggregateId, tenantId
        );

        Map<String, Object> producerProps = new HashMap<>();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, embeddedKafkaBroker.getBrokersAsString());
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        KafkaTemplate<String, String> testProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProps));

        ProducerRecord<String, String> record = new ProducerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS,
                tenantId + ":" + aggregateId,
                payload
        );
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_EVENT_ID, eventId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_TENANT_ID, tenantId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE, "JOB_POSTING".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID, aggregateId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_VERSION, "1".getBytes(StandardCharsets.UTF_8)));

        testProducer.send(record);

        // Await consumer processing
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            var inboxOpt = inboxEventRepository.findById(eventId);
            assertThat(inboxOpt).isPresent();
            SearchInboxEvent event = inboxOpt.get();
            assertThat(event.getStatus()).isEqualTo("PROCESSED");
            assertThat(event.getAggregateId()).isEqualTo(aggregateId);
        });
    }
}

