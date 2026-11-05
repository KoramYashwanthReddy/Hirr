package com.hyrrapp.search.ingestion;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchIngestionKafkaListenerTest {

    @Mock
    private SearchIngestionWorker ingestionWorker;

    @Mock
    private Acknowledgment acknowledgment;

    private SearchIngestionKafkaListener listener;

    @BeforeEach
    void setUp() {
        listener = new SearchIngestionKafkaListener(ingestionWorker);
    }

    @Test
    @DisplayName("Successful processing acknowledges Kafka offset immediately")
    void testSuccessfulProcessing_acknowledgesOffset() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 10L, "1001:42", "{}"
        );

        when(ingestionWorker.processEvent(record)).thenReturn(SearchIngestionResult.SUCCESS_INDEXED);

        listener.onMessage(record, acknowledgment);

        verify(ingestionWorker).processEvent(record);
        verify(acknowledgment).acknowledge();
    }

    @Test
    @DisplayName("Poison quarantined record acknowledges offset to prevent infinite processing loops")
    void testQuarantinedRecord_acknowledgesOffset() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 11L, "1001:42", "{invalid"
        );

        when(ingestionWorker.processEvent(record)).thenReturn(SearchIngestionResult.FAILED_POISON_QUARANTINED);

        listener.onMessage(record, acknowledgment);

        verify(ingestionWorker).processEvent(record);
        verify(acknowledgment).acknowledge();
    }

    @Test
    @DisplayName("Transient processing failure does NOT acknowledge offset and re-throws exception")
    void testTransientFailure_doesNotAcknowledgeOffset() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 12L, "1001:42", "{}"
        );

        when(ingestionWorker.processEvent(record))
                .thenThrow(new RuntimeException("OpenSearch cluster connection timed out"));

        assertThatThrownBy(() -> listener.onMessage(record, acknowledgment))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("connection timed out");

        verify(ingestionWorker).processEvent(record);
        verify(acknowledgment, never()).acknowledge();
    }
}

