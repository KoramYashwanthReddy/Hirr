package com.hyrrapp.modules.integration.logs;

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
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.logs.dto.*;
import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import com.hyrrapp.modules.integration.logs.service.impl.IntegrationActivityExplorerServiceImpl;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetter;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAudit;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationActivityExplorerServiceTest {

    @Mock private WebhookConfigRepository webhookConfigRepository;
    @Mock private WebhookDeliveryRepository webhookDeliveryRepository;
    @Mock private WebhookDeadLetterRepository webhookDeadLetterRepository;
    @Mock private WebhookRecoveryAuditRepository webhookRecoveryAuditRepository;
    @Mock private AutomationRuleRepository automationRuleRepository;
    @Mock private AutomationExecutionRepository automationExecutionRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private IntegrationActivityLogRepository activityLogRepository;

    @InjectMocks
    private IntegrationActivityExplorerServiceImpl explorerService;

    private UserPrincipal principal;
    private WebhookConfig webhookConfig;
    private AutomationRule automationRule;
    private IntegrationInstance integrationInstance;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(100L).email("explorer-user@hyrrapp.com").build();

        webhookConfig = WebhookConfig.builder()
                .id(10L)
                .name("Slack Prod")
                .ownerUserId(100L)
                .url("https://hooks.slack.com/services/abc")
                .active(true)
                .build();

        automationRule = AutomationRule.builder()
                .id(20L)
                .name("Candidate notify")
                .ownerUserId(100L)
                .eventType(EventType.APPLICATION_SUBMITTED)
                .actionType(ActionType.SEND_NOTIFICATION)
                .enabled(true)
                .build();

        integrationInstance = IntegrationInstance.builder()
                .id(30L)
                .name("Greenhouse ATS")
                .providerId("greenhouse-ats")
                .userId(100L)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .scope(IntegrationScope.PERSONAL_USER)
                .build();
    }

    @Test
    @DisplayName("Search activities normalizes records across all 4 categories with stable sorting")
    void searchActivitiesAcrossCategories() {
        LocalDateTime now = LocalDateTime.now();

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-101")
                .endpointId(10L)
                .eventType("candidate.created")
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .createdAt(now.minusHours(2))
                .completedAt(now.minusHours(2).plusNanos(100_000_000L))
                .eventId("evt-common-1")
                .build();
        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(delivery));

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(automationRule));
        AutomationExecution execution = AutomationExecution.builder()
                .id(1L)
                .ruleId(20L)
                .actionType(ActionType.SEND_NOTIFICATION)
                .status(ExecutionStatus.SUCCESS)
                .attemptCount(1)
                .createdAt(now.minusHours(3))
                .startedAt(now.minusHours(3))
                .completedAt(now.minusHours(3).plusNanos(200_000_000L))
                .eventId("evt-common-1")
                .build();
        when(automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(eq(List.of(20L)), any(), any()))
                .thenReturn(List.of(execution));

        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-common-1")
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("APPLICATION")
                .aggregateId(500L)
                .status(OutboxStatus.PROCESSED)
                .occurredAt(now.minusHours(4))
                .processedAt(now.minusHours(4).plusNanos(300_000_000L))
                .build();
        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any()))
                .thenReturn(List.of(event));

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(integrationInstance));
        IntegrationActivityLog log = IntegrationActivityLog.builder()
                .id(1L)
                .instanceId(30L)
                .providerId("greenhouse-ats")
                .newStatus(IntegrationLifecycleState.CONNECTED)
                .details("Sync completed")
                .createdAt(now.minusHours(1))
                .build();
        when(activityLogRepository.findByInstanceIdInAndCreatedAtBetween(eq(List.of(30L)), any(), any()))
                .thenReturn(List.of(log));

        Page<UnifiedActivityItemDto> result = explorerService.searchActivities(
                principal, now.minusDays(1), now, null, null, null, null, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(4);
        // Most recent first: prov_act_1 (1h ago), wh_del_del-101 (2h ago), wf_exec_1 (3h ago), eb_evt_evt-common-1 (4h ago)
        assertThat(result.getContent().get(0).category()).isEqualTo(ActivityCategory.PROVIDER_ACTIVITY);
        assertThat(result.getContent().get(1).category()).isEqualTo(ActivityCategory.WEBHOOK_DELIVERY);
        assertThat(result.getContent().get(2).category()).isEqualTo(ActivityCategory.WORKFLOW_EXECUTION);
        assertThat(result.getContent().get(3).category()).isEqualTo(ActivityCategory.EVENT_BUS);
    }

    @Test
    @DisplayName("Search activities filters by category efficiently without querying other subsystems")
    void searchActivitiesCategoryFilter() {
        LocalDateTime now = LocalDateTime.now();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-only")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .createdAt(now)
                .build();
        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(delivery));

        Page<UnifiedActivityItemDto> result = explorerService.searchActivities(
                principal, now.minusDays(1), now, ActivityCategory.WEBHOOK_DELIVERY, null, null, null, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().category()).isEqualTo(ActivityCategory.WEBHOOK_DELIVERY);
        // Other repositories were not queried
        verifyNoInteractions(automationExecutionRepository);
        verifyNoInteractions(outboxEventRepository);
        verifyNoInteractions(activityLogRepository);
    }

    @Test
    @DisplayName("Search activities filters by outcome (FAILURE) and text query")
    void searchActivitiesOutcomeAndQueryFilter() {
        LocalDateTime now = LocalDateTime.now();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));

        WebhookDelivery d1 = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-success")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .createdAt(now.minusMinutes(10))
                .build();
        WebhookDelivery d2 = WebhookDelivery.builder()
                .id(2L)
                .deliveryId("del-fail-timeout")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.FAILED)
                .failureCode("HTTP_504_GATEWAY_TIMEOUT")
                .createdAt(now.minusMinutes(5))
                .build();

        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(d1, d2));

        // Filter outcome = FAILURE, query = "timeout"
        Page<UnifiedActivityItemDto> result = explorerService.searchActivities(
                principal, now.minusDays(1), now, ActivityCategory.WEBHOOK_DELIVERY, ActivityOutcome.FAILURE, null, "timeout", PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().identifier()).isEqualTo("del-fail-timeout");
        assertThat(result.getContent().getFirst().outcome()).isEqualTo(ActivityOutcome.FAILURE);
    }

    @Test
    @DisplayName("Get activity detail for webhook delivery with dead letter and recovery audit links")
    void getActivityDetailWebhookWithRecovery() {
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-recoverable")
                .endpointId(10L)
                .eventType("invoice.created")
                .status(WebhookDeliveryStatus.DEAD_LETTERED)
                .failureCode("HTTP_500")
                .failureMessage("Server error with Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz token")
                .attemptCount(5)
                .replayCount(1)
                .createdAt(LocalDateTime.now().minusHours(1))
                .eventId("evt-root-99")
                .build();

        when(webhookDeliveryRepository.findByDeliveryIdAndEndpointIdIn(eq("del-recoverable"), eq(List.of(10L))))
                .thenReturn(Optional.of(delivery));

        UnifiedActivityDetailResponse detail = explorerService.getActivityDetail(principal, "wh_del_del-recoverable");

        assertThat(detail).isNotNull();
        assertThat(detail.item().activityId()).isEqualTo("wh_del_del-recoverable");
        assertThat(detail.item().outcome()).isEqualTo(ActivityOutcome.FAILURE);
        assertThat(detail.failureCode()).isEqualTo("HTTP_500");
        assertThat(detail.failureReason()).doesNotContain("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz");
        assertThat(detail.failureReason()).contains("Bearer ***");
        assertThat(detail.hasCorrelationTrace()).isTrue();
    }

    @Test
    @DisplayName("Get activity detail for foreign activity throws ResourceNotFoundException (cross-tenant isolation)")
    void getActivityDetailCrossTenantIsolation() {
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig)); // owns 10L only
        when(webhookDeliveryRepository.findByDeliveryIdAndEndpointIdIn(eq("del-foreign"), eq(List.of(10L))))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                explorerService.getActivityDetail(principal, "wh_del_del-foreign"));
    }

    @Test
    @DisplayName("Trace graph connects root OutboxEvent, WorkflowExecution, WebhookDelivery, and Recovery actions")
    void getTraceGraphCompleteTree() {
        String eventId = "trace-event-100";
        LocalDateTime now = LocalDateTime.now();

        // 1. Root Event
        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId(eventId)
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("APPLICATION")
                .aggregateId(42L)
                .status(OutboxStatus.PROCESSED)
                .occurredAt(now.minusMinutes(15))
                .processedAt(now.minusMinutes(14))
                .build();
        when(outboxEventRepository.findByEventIdAndUserId(eventId, 100L)).thenReturn(Optional.of(event));

        // 2. Downstream Workflow
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(automationRule));
        AutomationExecution exec = AutomationExecution.builder()
                .id(55L)
                .ruleId(20L)
                .eventId(eventId)
                .actionType(ActionType.SEND_NOTIFICATION)
                .status(ExecutionStatus.SUCCESS)
                .attemptCount(1)
                .startedAt(now.minusMinutes(14))
                .completedAt(now.minusMinutes(14).plusNanos(200_000_000L))
                .createdAt(now.minusMinutes(14))
                .build();
        when(automationExecutionRepository.findByEventIdAndRuleIdIn(eventId, List.of(20L))).thenReturn(List.of(exec));

        // 3. Downstream Webhook
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(77L)
                .deliveryId("del-trace-77")
                .endpointId(10L)
                .eventId(eventId)
                .status(WebhookDeliveryStatus.DEAD_LETTERED)
                .attemptCount(5)
                .createdAt(now.minusMinutes(13))
                .build();
        when(webhookDeliveryRepository.findByEventIdAndEndpointIdIn(eventId, List.of(10L))).thenReturn(List.of(delivery));

        // 4. Dead letter & recovery audit
        WebhookDeadLetter deadLetter = WebhookDeadLetter.builder()
                .id(88L)
                .deliveryId("del-trace-77")
                .endpointId(10L)
                .failureMessage("Endpoint timed out")
                .deadLetteredAt(now.minusMinutes(12))
                .build();
        when(webhookDeadLetterRepository.findByDeliveryIdAndOwnerUserId("del-trace-77", 100L))
                .thenReturn(Optional.of(deadLetter));

        WebhookRecoveryAudit recoveryAudit = WebhookRecoveryAudit.builder()
                .id(99L)
                .deliveryId("del-trace-77")
                .endpointId(10L)
                .action("MANUAL_REPLAY")
                .outcome("REPLAYED")
                .createdAt(now.minusMinutes(10))
                .detail("Operator replayed message")
                .build();
        when(webhookRecoveryAuditRepository.findByDeliveryIdAndOwnerUserIdOrderByCreatedAtDesc("del-trace-77", 100L))
                .thenReturn(List.of(recoveryAudit));

        IntegrationTraceGraphResponse trace = explorerService.getTraceGraph(principal, eventId);

        assertThat(trace).isNotNull();
        assertThat(trace.eventId()).isEqualTo(eventId);
        assertThat(trace.rootEvent()).isNotNull();
        assertThat(trace.rootEvent().nodeType()).isEqualTo("EVENT");
        assertThat(trace.workflowNodes()).hasSize(1);
        assertThat(trace.workflowNodes().getFirst().nodeType()).isEqualTo("WORKFLOW");
        assertThat(trace.webhookNodes()).hasSize(1);
        assertThat(trace.webhookNodes().getFirst().nodeType()).isEqualTo("WEBHOOK");
        assertThat(trace.recoveryNodes()).hasSize(2); // 1 dead letter, 1 recovery audit
        assertThat(trace.totalNodes()).isEqualTo(5); // 1 root + 1 wf + 1 wh + 2 recovery
    }

    @Test
    @DisplayName("Trace graph for unknown or unauthorized eventId throws ResourceNotFoundException")
    void getTraceGraphNotFound() {
        when(outboxEventRepository.findByEventIdAndUserId("unknown-evt", 100L)).thenReturn(Optional.empty());
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(Collections.emptyList());

        assertThrows(ResourceNotFoundException.class, () ->
                explorerService.getTraceGraph(principal, "unknown-evt"));
    }

    @Test
    @DisplayName("CSV export generates valid RFC 4180 formatted rows with headers")
    void csvExportValidFormat() {
        LocalDateTime now = LocalDateTime.now();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-csv")
                .endpointId(10L)
                .eventType("user.signup")
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .createdAt(now)
                .eventId("evt-csv-1")
                .build();
        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(delivery));

        byte[] csvBytes = explorerService.exportCsv(principal, now.minusDays(1), now, ActivityCategory.WEBHOOK_DELIVERY, null, null, null);

        assertThat(csvBytes).isNotEmpty();
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("ActivityId,Category,EventType,Identifier,ResourceName,Outcome,Status,OccurredAt,CompletedAt,DurationMs,AttemptCount,Summary,EventId");
        assertThat(csv).contains("wh_del_del-csv");
        assertThat(csv).contains("WEBHOOK_DELIVERY");
        assertThat(csv).contains("Slack Prod");
    }

    @Test
    @DisplayName("Unauthenticated principal throws AccessDeniedException on all methods")
    void unauthenticatedThrowsAccessDenied() {
        assertThrows(AccessDeniedException.class, () ->
                explorerService.searchActivities(null, null, null, null, null, null, null, PageRequest.of(0, 10)));
        assertThrows(AccessDeniedException.class, () ->
                explorerService.getActivityDetail(null, "wh_del_1"));
        assertThrows(AccessDeniedException.class, () ->
                explorerService.getTraceGraph(null, "evt-1"));
        assertThrows(AccessDeniedException.class, () ->
                explorerService.getFilterOptions(null));
        assertThrows(AccessDeniedException.class, () ->
                explorerService.exportCsv(null, null, null, null, null, null, null));
    }
}
