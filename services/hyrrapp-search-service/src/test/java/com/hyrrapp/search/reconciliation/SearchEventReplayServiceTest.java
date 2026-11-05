package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchEventReplayServiceTest {

    @Mock
    private SearchInboxEventRepository inboxRepository;

    @Mock
    private SearchIngestionWorker ingestionWorker;

    private SearchEventReplayService replayService;

    @BeforeEach
    void setUp() {
        replayService = new SearchEventReplayService(inboxRepository, ingestionWorker);
    }

    @Test
    @DisplayName("replaySpecificEvent replays existing event and marks PROCESSED")
    void testReplaySpecificEvent_Success() {
        SearchInboxEvent inboxEvent = SearchInboxEvent.builder()
                .id("evt-123")
                .eventType("JOB_CREATED")
                .aggregateId("1001")
                .payload("{\"jobId\":1001,\"title\":\"Backend Engineer\"}")
                .status("FAILED")
                .processedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(inboxRepository.findById("evt-123")).thenReturn(Optional.of(inboxEvent));
        when(ingestionWorker.processEvent(any(ConsumerRecord.class))).thenReturn(SearchIngestionResult.SUCCESS_INDEXED);

        boolean result = replayService.replaySpecificEvent("evt-123");

        assertThat(result).isTrue();
        assertThat(inboxEvent.getStatus()).isEqualTo("PROCESSED");
        assertThat(inboxEvent.getProcessedAt()).isNotNull();
        verify(inboxRepository, times(1)).save(inboxEvent);
    }

    @Test
    @DisplayName("replaySpecificEvent returns false when event does not exist")
    void testReplaySpecificEvent_NotFound() {
        when(inboxRepository.findById("evt-missing")).thenReturn(Optional.empty());

        boolean result = replayService.replaySpecificEvent("evt-missing");

        assertThat(result).isFalse();
        verify(ingestionWorker, never()).processEvent(any());
    }

    @Test
    @DisplayName("replaySpecificEvent marks FAILED and returns false on ingestion error")
    void testReplaySpecificEvent_IngestionFailure() {
        SearchInboxEvent inboxEvent = SearchInboxEvent.builder()
                .id("evt-err")
                .eventType("JOB_UPDATED")
                .aggregateId("1002")
                .payload("{\"bad\":true}")
                .status("PENDING")
                .processedAt(LocalDateTime.now())
                .build();

        when(inboxRepository.findById("evt-err")).thenReturn(Optional.of(inboxEvent));
        when(ingestionWorker.processEvent(any(ConsumerRecord.class))).thenThrow(new RuntimeException("Ingestion error"));

        boolean result = replayService.replaySpecificEvent("evt-err");

        assertThat(result).isFalse();
        assertThat(inboxEvent.getStatus()).isEqualTo("FAILED");
        verify(inboxRepository, times(1)).save(inboxEvent);
    }

    @Test
    @DisplayName("replaySpecificEvent rejects null or blank eventId")
    void testReplaySpecificEvent_InvalidInput() {
        assertThatThrownBy(() -> replayService.replaySpecificEvent(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> replayService.replaySpecificEvent("  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("replayPendingInboxEvents processes only uncompleted events up to limit")
    void testReplayPendingInboxEvents_FiltersProcessed() {
        SearchInboxEvent evt1 = SearchInboxEvent.builder()
                .id("evt-1")
                .eventType("JOB_CREATED")
                .aggregateId("1001")
                .payload("{}")
                .status("PROCESSED")
                .processedAt(LocalDateTime.now())
                .build();

        SearchInboxEvent evt2 = SearchInboxEvent.builder()
                .id("evt-2")
                .eventType("JOB_CREATED")
                .aggregateId("1002")
                .payload("{}")
                .status("FAILED")
                .processedAt(LocalDateTime.now())
                .build();

        when(inboxRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(evt1, evt2)));

        when(inboxRepository.findById("evt-2")).thenReturn(Optional.of(evt2));
        when(ingestionWorker.processEvent(any(ConsumerRecord.class))).thenReturn(SearchIngestionResult.SUCCESS_INDEXED);

        int replayedCount = replayService.replayPendingInboxEvents(10);

        assertThat(replayedCount).isEqualTo(1);
        verify(inboxRepository, never()).findById("evt-1");
        verify(inboxRepository, times(1)).findById("evt-2");
    }
}
