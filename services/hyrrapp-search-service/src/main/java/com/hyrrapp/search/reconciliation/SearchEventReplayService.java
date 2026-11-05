package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Enterprise service for recovering and replaying search ingestion events.
 * Supports targeted replay of stranded or failed events without causing duplicate side effects.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchEventReplayService {

    private final SearchInboxEventRepository inboxRepository;
    private final SearchIngestionWorker ingestionWorker;

    /**
     * Replays a single event by eventId from the inbox ledger.
     *
     * @param eventId unique event identifier
     * @return true if replayed successfully, false otherwise
     */
    @Transactional
    public boolean replaySpecificEvent(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId cannot be null or blank for replay");
        }

        Optional<SearchInboxEvent> eventOpt = inboxRepository.findById(eventId.trim());
        if (eventOpt.isEmpty()) {
            log.warn("Cannot replay event {}: not found in search inbox ledger", eventId);
            return false;
        }

        SearchInboxEvent inboxEvent = eventOpt.get();
        log.info("Replaying search inbox eventId={}, type={}, aggregateId={}",
                inboxEvent.getId(), inboxEvent.getEventType(), inboxEvent.getAggregateId());

        ConsumerRecord<String, String> syntheticRecord = new ConsumerRecord<>(
                "husp.events.replay",
                0,
                0L,
                inboxEvent.getAggregateId(),
                inboxEvent.getPayload()
        );

        try {
            SearchIngestionResult result = ingestionWorker.processEvent(syntheticRecord);
            log.info("Replay result for eventId={}: {}", eventId, result);

            inboxEvent.setStatus("PROCESSED");
            inboxEvent.setProcessedAt(LocalDateTime.now());
            inboxRepository.save(inboxEvent);
            return true;
        } catch (Exception ex) {
            log.error("Replay failed for eventId={}: {}", eventId, ex.getMessage(), ex);
            inboxEvent.setStatus("FAILED");
            inboxRepository.save(inboxEvent);
            return false;
        }
    }

    /**
     * Bounded replay of events requiring reprocessing.
     *
     * @param maxEvents maximum number of events to replay
     * @return count of successfully replayed events
     */
    @Transactional
    public int replayPendingInboxEvents(int maxEvents) {
        int limit = Math.max(1, Math.min(maxEvents, 100));
        List<SearchInboxEvent> pendingList = inboxRepository.findAll(PageRequest.of(0, limit)).getContent();

        int replayedCount = 0;
        for (SearchInboxEvent event : pendingList) {
            if (!"PROCESSED".equalsIgnoreCase(event.getStatus())) {
                boolean success = replaySpecificEvent(event.getId());
                if (success) {
                    replayedCount++;
                }
            }
        }
        return replayedCount;
    }
}

