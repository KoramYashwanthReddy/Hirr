package com.hyrrapp.modules.support.delivery.service;

import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.impl.ReliableDeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ReliableDeliveryServiceTest {

    private ReliableDeliveryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReliableDeliveryServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load delivery summary with local outbox pattern and correct counts")
    void testGetSummary() {
        DeliveryGovernanceSummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("LOCAL_POSTGRESQL_TRANSACTIONAL_OUTBOX", summary.getOutboxPattern());
        assertEquals("PERSISTENCE_BACKED_INBOX_DEDUPLICATION", summary.getConsumerIdempotency());
        assertTrue(summary.getTotalOutboxEvents() >= 4);
        assertTrue(summary.getPublishedCount() >= 1);
        assertTrue(summary.getTotalInboxRecords() >= 3);
        assertTrue(summary.getDuplicateDeliveriesPrevented() >= 0);
    }

    @Test
    @DisplayName("Should retrieve outbox events and find specific event by ID")
    void testGetOutboxEventsAndFindById() {
        List<OutboxEventDto> events = service.getOutboxEvents(null, null, null);
        assertFalse(events.isEmpty());

        Optional<OutboxEventDto> event = service.getOutboxEventById("EVT-OUT-1001");
        assertTrue(event.isPresent());
        assertEquals("support.ticket.created", event.get().getEventType());
        assertEquals("SUPPORT_TICKET", event.get().getAggregateType());
        assertEquals("PUBLISHED", event.get().getStatus());
        assertEquals(1, event.get().getAttemptCount());

        Optional<OutboxEventDto> unknown = service.getOutboxEventById("UNKNOWN-9999");
        assertTrue(unknown.isEmpty());
    }

    @Test
    @DisplayName("Should filter outbox events by status and event type")
    void testFilterOutboxEvents() {
        List<OutboxEventDto> published = service.getOutboxEvents("PUBLISHED", null, null);
        assertFalse(published.isEmpty());
        assertTrue(published.stream().allMatch(e -> e.getStatus().equalsIgnoreCase("PUBLISHED")));

        List<OutboxEventDto> ticketCreated = service.getOutboxEvents(null, "support.ticket.created", null);
        assertFalse(ticketCreated.isEmpty());
        assertTrue(ticketCreated.stream().allMatch(e -> e.getEventType().equalsIgnoreCase("support.ticket.created")));
    }

    @Test
    @DisplayName("Should retrieve consumer inbox records and delivery failures")
    void testInboxAndFailures() {
        List<ConsumerInboxDto> inbox = service.getConsumerInboxRecords(null, null);
        assertFalse(inbox.isEmpty());
        assertTrue(inbox.stream().anyMatch(i -> i.getConsumerName().equals("support-notification-handler")));

        List<DeliveryFailureDto> failures = service.getDeliveryFailures();
        assertFalse(failures.isEmpty());
        assertTrue(failures.stream().anyMatch(f -> f.getEventId().equals("EVT-OUT-1004") && f.isReplayable()));
    }

    @Test
    @DisplayName("Should schedule outbox event retry and update status to PENDING")
    void testRetryOutboxEvent() {
        DeliveryRetryResultDto result = service.retryOutboxEvent("EVT-OUT-1004", "ADMIN_TESTER");
        assertNotNull(result);
        assertEquals("SCHEDULED", result.getStatus());
        assertEquals("ADMIN_TESTER", result.getOperator());
        assertNotNull(result.getScheduledRetryAt());

        Optional<OutboxEventDto> updated = service.getOutboxEventById("EVT-OUT-1004");
        assertTrue(updated.isPresent());
        assertEquals("PENDING", updated.get().getStatus());
        assertEquals("NONE", updated.get().getFailureCategory());

        DeliveryRetryResultDto notFound = service.retryOutboxEvent("NON-EXISTENT", "ADMIN_TESTER");
        assertEquals("NOT_FOUND", notFound.getStatus());
    }
}

