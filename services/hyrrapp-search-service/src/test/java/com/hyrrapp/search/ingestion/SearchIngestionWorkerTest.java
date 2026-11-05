package com.hyrrapp.search.ingestion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.JobSearchDocumentMapper;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchIngestionWorkerTest {

    @Mock
    private ObjectProvider<OpenSearchClient> clientProvider;

    @Mock
    private CanonicalIndexRegistry indexRegistry;

    @Mock
    private SearchInboxEventRepository inboxEventRepository;

    @Mock
    private JobSearchProjectionRepository projectionRepository;

    @Mock
    private ObjectProvider<KafkaTemplate<String, String>> dltTemplateProvider;

    @Mock
    private KafkaTemplate<String, String> dltKafkaTemplate;

    @Captor
    private ArgumentCaptor<SearchInboxEvent> inboxEventCaptor;

    private ObjectMapper objectMapper;
    private OpenSearchProperties openSearchProperties;
    private SearchIngestionConsumerProperties consumerProperties;
    private JobSearchDocumentMapper jobSearchDocumentMapper;
    private SearchIngestionMetrics metrics;
    private SearchIngestionWorker worker;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        openSearchProperties = new OpenSearchProperties();
        openSearchProperties.setEnabled(false); // test in simulation mode

        consumerProperties = new SearchIngestionConsumerProperties();
        consumerProperties.setEnableDltRouting(true);

        jobSearchDocumentMapper = new JobSearchDocumentMapper();
        metrics = new SearchIngestionMetrics(mock(ObjectProvider.class));

        lenient().when(dltTemplateProvider.getIfAvailable()).thenReturn(dltKafkaTemplate);

        worker = new SearchIngestionWorker(
                objectMapper,
                clientProvider,
                openSearchProperties,
                consumerProperties,
                indexRegistry,
                inboxEventRepository,
                projectionRepository,
                jobSearchDocumentMapper,
                metrics,
                dltTemplateProvider
        );
    }

    private ConsumerRecord<String, String> createRecord(String eventId, String tenantId, String aggId, String action, String status) {
        String payload = String.format(
                "{\"eventId\":\"%s\",\"aggregateId\":\"%s\",\"aggregateType\":\"JOB_POSTING\"," +
                "\"aggregateVersion\":1,\"action\":\"%s\",\"tenantId\":\"%s\"," +
                "\"occurredAt\":\"2026-11-01T21:45:00Z\",\"payload\":{\"title\":\"Staff Software Engineer\",\"department\":\"Platform\",\"status\":\"%s\"}}",
                eventId, aggId, action, tenantId, status
        );

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS,
                0, 100L,
                tenantId + ":" + aggId,
                payload
        );

        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_EVENT_ID, eventId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_TENANT_ID, tenantId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE, "JOB_POSTING".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID, aggId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader(HuspKafkaTopicCatalog.HEADER_AGGREGATE_VERSION, "1".getBytes(StandardCharsets.UTF_8)));

        return record;
    }

    @Test
    @DisplayName("Active job event is indexed and recorded in SearchInboxEvent")
    void testProcessEvent_successIndexed() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecord<String, String> record = createRecord(eventId, "1001", "42", "CREATED", "ACTIVE");

        when(inboxEventRepository.findById(eventId)).thenReturn(Optional.empty());

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_INDEXED);
        verify(inboxEventRepository).save(inboxEventCaptor.capture());
        SearchInboxEvent saved = inboxEventCaptor.getValue();
        assertThat(saved.getId()).isEqualTo(eventId);
        assertThat(saved.getStatus()).isEqualTo("PROCESSED");
        assertThat(saved.getAggregateId()).isEqualTo("42");
    }

    @Test
    @DisplayName("Ineligible job event (ARCHIVED/DRAFT) is skipped and removed from index")
    void testProcessEvent_skippedIneligible() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecord<String, String> record = createRecord(eventId, "1001", "42", "STATUS_CHANGED", "ARCHIVED");

        when(inboxEventRepository.findById(eventId)).thenReturn(Optional.empty());

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_INELIGIBLE);
        verify(inboxEventRepository).save(inboxEventCaptor.capture());
        SearchInboxEvent saved = inboxEventCaptor.getValue();
        assertThat(saved.getId()).isEqualTo(eventId);
        assertThat(saved.getStatus()).isEqualTo("PROCESSED");
    }

    @Test
    @DisplayName("Delete action is processed as SUCCESS_DELETED")
    void testProcessEvent_successDeleted() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecord<String, String> record = createRecord(eventId, "1001", "42", "DELETED", "DELETED");

        when(inboxEventRepository.findById(eventId)).thenReturn(Optional.empty());

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_DELETED);
        verify(inboxEventRepository).save(inboxEventCaptor.capture());
        SearchInboxEvent saved = inboxEventCaptor.getValue();
        assertThat(saved.getId()).isEqualTo(eventId);
        assertThat(saved.getStatus()).isEqualTo("PROCESSED");
    }

    @Test
    @DisplayName("Duplicate event with prior PROCESSED status is skipped idempotently")
    void testProcessEvent_skippedDuplicate() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecord<String, String> record = createRecord(eventId, "1001", "42", "UPDATED", "ACTIVE");

        SearchInboxEvent existing = SearchInboxEvent.builder()
                .id(eventId)
                .status("PROCESSED")
                .processedAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(inboxEventRepository.findById(eventId)).thenReturn(Optional.of(existing));

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE);
        verify(inboxEventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Malformed JSON or missing fields triggers DLT quarantine")
    void testProcessEvent_poisonQuarantined() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 101L, "key-1", "{invalid json..."
        );

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.FAILED_POISON_QUARANTINED);
        verify(dltKafkaTemplate).send(any(org.apache.kafka.clients.producer.ProducerRecord.class));
        verify(inboxEventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Authoritative projection repository data is utilized when present")
    void testProcessEvent_usesAuthoritativeProjection() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecord<String, String> record = createRecord(eventId, "1001", "55", "UPDATED", "ACTIVE");

        JobSearchProjection projection = JobSearchProjection.builder()
                .id(55L)
                .companyId(1001L)
                .companyName("Acme Corp")
                .title("Principal Cloud Architect")
                .department("Infrastructure")
                .status("ACTIVE")
                .skills("Java, Kafka, OpenSearch")
                .build();

        when(inboxEventRepository.findById(eventId)).thenReturn(Optional.empty());
        when(projectionRepository.findById(55L)).thenReturn(Optional.of(projection));

        SearchIngestionResult result = worker.processEvent(record);

        assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_INDEXED);
        verify(projectionRepository).findById(55L);
    }
}

