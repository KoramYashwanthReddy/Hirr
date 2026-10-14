package com.hyrrapp.modules.eventbus;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventBusControllerTest {

    @Mock
    private EventBusService service;

    @InjectMocks
    private EventBusController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(42L).email("tester@hyrrapp.com").build();
    }

    @Test
    @DisplayName("GET /catalog returns event type list wrapped in ApiResponse")
    void catalogReturnsCatalogList() {
        var entry = new EventBusService.EventTypeCatalogEntry(
                "APPLICATION_CREATED", "Application Created", "Application created", true, true, false);
        when(service.catalog()).thenReturn(List.of(entry));

        ApiResponse<List<EventBusService.EventTypeCatalogEntry>> response = controller.catalog();

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).hasSize(1);
        assertThat(response.getData().get(0).name()).isEqualTo("APPLICATION_CREATED");
        verify(service).catalog();
    }

    @Test
    @DisplayName("GET /history passes query params and principal to service")
    void eventHistoryPassesParameters() {
        var eventEntry = new EventBusService.EventHistoryEntry(
                1L, "evt-1", "APPLICATION_CREATED", "JOB_APPLICATION", 10L,
                "PROCESSED", 1, LocalDateTime.now(), LocalDateTime.now(), null, LocalDateTime.now());
        Page<EventBusService.EventHistoryEntry> page = new PageImpl<>(List.of(eventEntry));

        when(service.eventHistory(eq(principal), eq(EventType.APPLICATION_CREATED), eq(OutboxStatus.PROCESSED), eq(0), eq(20)))
                .thenReturn(page);

        ApiResponse<Page<EventBusService.EventHistoryEntry>> response = controller.eventHistory(
                principal, EventType.APPLICATION_CREATED, OutboxStatus.PROCESSED, 0, 20);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().getContent()).hasSize(1);
        verify(service).eventHistory(principal, EventType.APPLICATION_CREATED, OutboxStatus.PROCESSED, 0, 20);
    }

    @Test
    @DisplayName("GET /history/{eventId} returns single event detail")
    void eventDetailReturnsEntry() {
        var eventEntry = new EventBusService.EventHistoryEntry(
                1L, "evt-1", "APPLICATION_CREATED", "JOB_APPLICATION", 10L,
                "PROCESSED", 1, LocalDateTime.now(), LocalDateTime.now(), null, LocalDateTime.now());

        when(service.getEventDetail(principal, "evt-1")).thenReturn(eventEntry);

        ApiResponse<EventBusService.EventHistoryEntry> response = controller.eventDetail(principal, "evt-1");

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().eventId()).isEqualTo("evt-1");
        verify(service).getEventDetail(principal, "evt-1");
    }

    @Test
    @DisplayName("GET /history/{eventId}/triggers returns execution results")
    void triggerResultsReturnsList() {
        var result = new EventBusService.TriggerExecutionResult(
                1L, "evt-1", 5L, "SEND_EMAIL", "COMPLETED", 1,
                LocalDateTime.now(), LocalDateTime.now(), null, null);

        when(service.triggerResults(principal, "evt-1")).thenReturn(List.of(result));

        ApiResponse<List<EventBusService.TriggerExecutionResult>> response = controller.triggerResults(principal, "evt-1");

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).hasSize(1);
        assertThat(response.getData().get(0).actionType()).isEqualTo("SEND_EMAIL");
        verify(service).triggerResults(principal, "evt-1");
    }

    @Test
    @DisplayName("GET /summary returns trigger summary")
    void summaryReturnsAggregatedSummary() {
        var summary = new EventBusService.TriggerSummary(4, 3, 1, Set.of("APPLICATION_CREATED"));
        when(service.triggerSummary(principal)).thenReturn(summary);

        ApiResponse<EventBusService.TriggerSummary> response = controller.summary(principal);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData().totalWorkflows()).isEqualTo(4);
        assertThat(response.getData().activeWorkflows()).isEqualTo(3);
        verify(service).triggerSummary(principal);
    }
}
