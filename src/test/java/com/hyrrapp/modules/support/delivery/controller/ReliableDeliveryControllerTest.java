package com.hyrrapp.modules.support.delivery.controller;

import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.ReliableDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ReliableDeliveryControllerTest {

    @Mock
    private ReliableDeliveryService reliableDeliveryService;

    @InjectMocks
    private ReliableDeliveryController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/delivery/summary returns 200 with summary payload")
    void testGetSummary() throws Exception {
        DeliveryGovernanceSummaryDto summary = DeliveryGovernanceSummaryDto.builder()
                .outboxPattern("LOCAL_POSTGRESQL_TRANSACTIONAL_OUTBOX")
                .atomicityGuarantee("Atomically committed with business transaction")
                .consumerIdempotency("PERSISTENCE_BACKED_INBOX_DEDUPLICATION")
                .totalOutboxEvents(42)
                .publishedCount(38)
                .pendingCount(2)
                .totalInboxRecords(76)
                .build();

        when(reliableDeliveryService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/delivery/summary")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outboxPattern").value("LOCAL_POSTGRESQL_TRANSACTIONAL_OUTBOX"))
                .andExpect(jsonPath("$.totalOutboxEvents").value(42))
                .andExpect(jsonPath("$.publishedCount").value(38));
    }

    @Test
    @DisplayName("GET /api/v1/support/delivery/outbox returns 200 with outbox event list")
    void testGetOutboxEvents() throws Exception {
        OutboxEventDto event = OutboxEventDto.builder()
                .eventId("EVT-OUT-1001")
                .eventType("support.ticket.created")
                .aggregateType("SUPPORT_TICKET")
                .aggregateId("TCK-8821")
                .status("PUBLISHED")
                .build();

        when(reliableDeliveryService.getOutboxEvents(any(), any(), any())).thenReturn(List.of(event));

        mockMvc.perform(get("/api/v1/support/delivery/outbox")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value("EVT-OUT-1001"))
                .andExpect(jsonPath("$[0].eventType").value("support.ticket.created"))
                .andExpect(jsonPath("$[0].status").value("PUBLISHED"));
    }

    @Test
    @DisplayName("GET /api/v1/support/delivery/outbox/{id} returns 200 when found and 404 when not found")
    void testGetOutboxEventById() throws Exception {
        OutboxEventDto event = OutboxEventDto.builder()
                .eventId("EVT-OUT-1001")
                .eventType("support.ticket.created")
                .build();

        when(reliableDeliveryService.getOutboxEventById("EVT-OUT-1001")).thenReturn(Optional.of(event));
        when(reliableDeliveryService.getOutboxEventById("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/support/delivery/outbox/EVT-OUT-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value("EVT-OUT-1001"));

        mockMvc.perform(get("/api/v1/support/delivery/outbox/UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/support/delivery/inbox returns 200 with consumer inbox records")
    void testGetConsumerInbox() throws Exception {
        ConsumerInboxDto inbox = ConsumerInboxDto.builder()
                .eventId("EVT-OUT-1001")
                .consumerName("support-notification-handler")
                .status("PROCESSED")
                .duplicateCount(1)
                .build();

        when(reliableDeliveryService.getConsumerInboxRecords(any(), any())).thenReturn(List.of(inbox));

        mockMvc.perform(get("/api/v1/support/delivery/inbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].consumerName").value("support-notification-handler"))
                .andExpect(jsonPath("$[0].duplicateCount").value(1));
    }

    @Test
    @DisplayName("POST /api/v1/support/delivery/retry/{id} returns 200 when scheduled and 404 when not found")
    void testRetryOutboxEvent() throws Exception {
        DeliveryRetryResultDto successResult = DeliveryRetryResultDto.builder()
                .eventId("EVT-OUT-1004")
                .status("SCHEDULED")
                .message("Outbox event queued for immediate delivery retry")
                .scheduledRetryAt("2026-11-13T15:40:00Z")
                .build();

        DeliveryRetryResultDto notFoundResult = DeliveryRetryResultDto.builder()
                .eventId("UNKNOWN")
                .status("NOT_FOUND")
                .build();

        when(reliableDeliveryService.retryOutboxEvent("EVT-OUT-1004", "ADMIN_OPERATOR")).thenReturn(successResult);
        when(reliableDeliveryService.retryOutboxEvent("UNKNOWN", "ADMIN_OPERATOR")).thenReturn(notFoundResult);

        mockMvc.perform(post("/api/v1/support/delivery/retry/EVT-OUT-1004"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.eventId").value("EVT-OUT-1004"));

        mockMvc.perform(post("/api/v1/support/delivery/retry/UNKNOWN"))
                .andExpect(status().isNotFound());
    }
}

