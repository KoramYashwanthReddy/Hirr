package com.hyrrapp.modules.eventbus;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventBusServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private AutomationRuleRepository automationRuleRepository;

    @Mock
    private AutomationExecutionRepository automationExecutionRepository;

    private EventBusService service;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal otherPrincipal;

    @BeforeEach
    void setUp() {
        service = new EventBusService(outboxEventRepository, automationRuleRepository, automationExecutionRepository);
        ownerPrincipal = UserPrincipal.builder().id(100L).email("owner@hyrrapp.com").build();
        otherPrincipal = UserPrincipal.builder().id(200L).email("other@hyrrapp.com").build();
    }

    @Test
    @DisplayName("Catalog returns all event types with correct trigger flags")
    void catalogReturnsAllEventTypes() {
        List<EventBusService.EventTypeCatalogEntry> catalog = service.catalog();

        assertThat(catalog).isNotEmpty();
        assertThat(catalog).anyMatch(e -> e.name().equals(EventType.APPLICATION_CREATED.name())
                && e.webhookSupported() && e.workflowSupported() && !e.internalOnly());

        assertThat(catalog).anyMatch(e -> e.name().equals(EventType.INACTIVITY.name())
                && !e.webhookSupported() && !e.workflowSupported() && e.internalOnly());

        assertThat(catalog).anyMatch(e -> e.name().equals(EventType.USER_REGISTERED.name())
                && e.webhookSupported() && !e.workflowSupported());
    }

    @Test
    @DisplayName("Event history enforces owner isolation and pagination")
    void eventHistoryEnforcesOwnerIsolation() {
        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-123")
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(50L)
                .userId(100L)
                .status(OutboxStatus.PROCESSED)
                .attemptCount(1)
                .createdAt(LocalDateTime.now())
                .build();

        when(outboxEventRepository.findByUserIdOrderByCreatedAtDesc(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(event)));

        Page<EventBusService.EventHistoryEntry> result = service.eventHistory(ownerPrincipal, null, null, 0, 10);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).eventId()).isEqualTo("evt-123");
        verify(outboxEventRepository).findByUserIdOrderByCreatedAtDesc(eq(100L), any(Pageable.class));
    }

    @Test
    @DisplayName("Event history filters by eventType when provided")
    void eventHistoryFiltersByEventType() {
        when(outboxEventRepository.findByUserIdAndEventTypeOrderByCreatedAtDesc(eq(100L), eq(EventType.STAGE_CHANGED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<EventBusService.EventHistoryEntry> result = service.eventHistory(ownerPrincipal, EventType.STAGE_CHANGED, null, 0, 10);

        assertThat(result.getContent()).isEmpty();
        verify(outboxEventRepository).findByUserIdAndEventTypeOrderByCreatedAtDesc(eq(100L), eq(EventType.STAGE_CHANGED), any(Pageable.class));
    }

    @Test
    @DisplayName("Event history filters by status when provided")
    void eventHistoryFiltersByStatus() {
        when(outboxEventRepository.findByUserIdAndStatusOrderByCreatedAtDesc(eq(100L), eq(OutboxStatus.FAILED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<EventBusService.EventHistoryEntry> result = service.eventHistory(ownerPrincipal, null, OutboxStatus.FAILED, 0, 10);

        assertThat(result.getContent()).isEmpty();
        verify(outboxEventRepository).findByUserIdAndStatusOrderByCreatedAtDesc(eq(100L), eq(OutboxStatus.FAILED), any(Pageable.class));
    }

    @Test
    @DisplayName("Unauthenticated caller is rejected with AccessDeniedException")
    void unauthenticatedCallerIsRejected() {
        assertThrows(AccessDeniedException.class, () -> service.eventHistory(null, null, null, 0, 10));
        assertThrows(AccessDeniedException.class, () -> service.getEventDetail(null, "evt-1"));
        assertThrows(AccessDeniedException.class, () -> service.triggerResults(null, "evt-1"));
        assertThrows(AccessDeniedException.class, () -> service.triggerSummary(null));
    }

    @Test
    @DisplayName("Event detail returns entry for owner")
    void getEventDetailReturnsForOwner() {
        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-123")
                .eventType(EventType.APPLICATION_CREATED)
                .userId(100L)
                .status(OutboxStatus.PENDING)
                .build();

        when(outboxEventRepository.findByEventIdAndUserId("evt-123", 100L))
                .thenReturn(Optional.of(event));

        EventBusService.EventHistoryEntry detail = service.getEventDetail(ownerPrincipal, "evt-123");

        assertThat(detail.eventId()).isEqualTo("evt-123");
        verify(outboxEventRepository).findByEventIdAndUserId("evt-123", 100L);
    }

    @Test
    @DisplayName("Event detail throws ResourceNotFoundException if event not owned or missing")
    void getEventDetailThrowsWhenNotFoundOrNotOwned() {
        when(outboxEventRepository.findByEventIdAndUserId("evt-999", 100L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getEventDetail(ownerPrincipal, "evt-999"));
    }

    @Test
    @DisplayName("Trigger results filter out other users' rules to prevent cross-tenant leakage")
    void triggerResultsFiltersOutUnownedRules() {
        String eventId = "evt-456";
        OutboxEvent event = OutboxEvent.builder().eventId(eventId).userId(100L).build();
        when(outboxEventRepository.findByEventIdAndUserId(eventId, 100L)).thenReturn(Optional.of(event));

        AutomationRule ownerRule = AutomationRule.builder().id(10L).ownerUserId(100L).build();
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L))
                .thenReturn(List.of(ownerRule));

        AutomationExecution ownerExec = AutomationExecution.builder()
                .id(1L).eventId(eventId).ruleId(10L).actionType(ActionType.SEND_NOTIFICATION)
                .status(ExecutionStatus.SUCCESS).attemptCount(1).build();

        AutomationExecution otherExec = AutomationExecution.builder()
                .id(2L).eventId(eventId).ruleId(99L).actionType(ActionType.SEND_NOTIFICATION)
                .status(ExecutionStatus.SUCCESS).attemptCount(1).build();

        when(automationExecutionRepository.findByEventIdOrderByCreatedAtDesc(eventId))
                .thenReturn(List.of(ownerExec, otherExec));

        List<EventBusService.TriggerExecutionResult> results = service.triggerResults(ownerPrincipal, eventId);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).ruleId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Trigger summary aggregates workflow counts and active triggers")
    void triggerSummaryAggregatesCorrectly() {
        AutomationRule rule1 = AutomationRule.builder()
                .id(1L).ownerUserId(100L).status("ACTIVE").eventType(EventType.APPLICATION_CREATED).build();
        AutomationRule rule2 = AutomationRule.builder()
                .id(2L).ownerUserId(100L).status("PAUSED").eventType(EventType.STAGE_CHANGED).build();
        AutomationRule rule3 = AutomationRule.builder()
                .id(3L).ownerUserId(100L).status("ACTIVE").eventType(EventType.APPLICATION_CREATED).build();

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L))
                .thenReturn(List.of(rule1, rule2, rule3));

        EventBusService.TriggerSummary summary = service.triggerSummary(ownerPrincipal);

        assertThat(summary.totalWorkflows()).isEqualTo(3);
        assertThat(summary.activeWorkflows()).isEqualTo(2);
        assertThat(summary.pausedWorkflows()).isEqualTo(1);
        assertThat(summary.subscribedTriggerTypes()).containsExactlyInAnyOrder("APPLICATION_CREATED", "STAGE_CHANGED");
    }

    @Test
    @DisplayName("Failure reasons are safely truncated to prevent data leaks")
    void failureReasonsSafelyTruncated() {
        String hugeError = "A".repeat(1000);
        OutboxEvent event = OutboxEvent.builder()
                .id(1L).eventId("evt-err").userId(100L).failureReason(hugeError).build();

        when(outboxEventRepository.findByEventIdAndUserId("evt-err", 100L))
                .thenReturn(Optional.of(event));

        EventBusService.EventHistoryEntry entry = service.getEventDetail(ownerPrincipal, "evt-err");
        assertThat(entry.failureReason()).hasSize(500);
    }
}
