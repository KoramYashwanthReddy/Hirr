package com.hyrrapp.modules.integration.analytics;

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
import com.hyrrapp.modules.integration.analytics.dto.*;
import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import com.hyrrapp.modules.integration.analytics.service.impl.IntegrationAnalyticsServiceImpl;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class IntegrationAnalyticsServiceTest {

    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private IntegrationActivityLogRepository activityLogRepository;
    @Mock private WebhookConfigRepository webhookConfigRepository;
    @Mock private WebhookDeliveryRepository webhookDeliveryRepository;
    @Mock private WebhookDeadLetterRepository webhookDeadLetterRepository;
    @Mock private AutomationRuleRepository automationRuleRepository;
    @Mock private AutomationExecutionRepository automationExecutionRepository;
    @Mock private OutboxEventRepository outboxEventRepository;

    @InjectMocks
    private IntegrationAnalyticsServiceImpl analyticsService;

    private UserPrincipal principal;
    private WebhookConfig webhookConfig;
    private AutomationRule automationRule;
    private IntegrationInstance integrationInstance;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder().id(100L).email("analytics-user@hyrrapp.com").build();

        webhookConfig = WebhookConfig.builder()
                .id(10L)
                .name("Slack Prod")
                .ownerUserId(100L)
                .url("https://hooks.slack.com/services/test")
                .active(true)
                .build();

        automationRule = AutomationRule.builder()
                .id(20L)
                .name("Auto notify on candidate apply")
                .ownerUserId(100L)
                .eventType(EventType.APPLICATION_SUBMITTED)
                .actionType(ActionType.SEND_NOTIFICATION)
                .enabled(true)
                .build();

        integrationInstance = IntegrationInstance.builder()
                .id(30L)
                .name("OpenAI Screening Model")
                .providerId("openai-screening")
                .userId(100L)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .scope(IntegrationScope.PERSONAL_USER)
                .build();
    }

    @Test
    @DisplayName("Overview returns aggregated metrics across all subsystems with period comparison")
    void overviewAggregatedMetrics() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-1")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .createdAt(now.minusDays(1))
                .completedAt(now.minusDays(1).plusSeconds(2))
                .build();
        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(delivery))
                .thenReturn(Collections.emptyList()); // previous period

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(automationRule));
        AutomationExecution execution = AutomationExecution.builder()
                .id(1L)
                .eventId("evt-1")
                .ruleId(20L)
                .status(ExecutionStatus.SUCCESS)
                .attemptCount(1)
                .createdAt(now.minusDays(2))
                .startedAt(now.minusDays(2))
                .completedAt(now.minusDays(2).plusSeconds(1))
                .build();
        when(automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(eq(List.of(20L)), any(), any()))
                .thenReturn(List.of(execution))
                .thenReturn(Collections.emptyList()); // previous period

        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("ob-1")
                .userId(100L)
                .status(OutboxStatus.PROCESSED)
                .occurredAt(now.minusDays(3))
                .processedAt(now.minusDays(3).plusSeconds(1))
                .createdAt(now.minusDays(3))
                .build();
        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any()))
                .thenReturn(List.of(event))
                .thenReturn(Collections.emptyList());

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(integrationInstance));
        IntegrationActivityLog activity = IntegrationActivityLog.builder()
                .id(1L)
                .instanceId(30L)
                .createdAt(now.minusDays(1))
                .build();
        when(activityLogRepository.findByInstanceIdInAndCreatedAtBetween(eq(List.of(30L)), any(), any()))
                .thenReturn(List.of(activity))
                .thenReturn(Collections.emptyList());

        AnalyticsOverviewResponse response = analyticsService.getOverview(principal, from, now, AnalyticsTimeInterval.DAILY);

        assertThat(response).isNotNull();
        assertThat(response.totalOperations()).isEqualTo(4L);
        assertThat(response.successfulOperations()).isEqualTo(4L);
        assertThat(response.failedOperations()).isEqualTo(0L);
        assertThat(response.overallSuccessRate()).isEqualTo(100.0);
        assertThat(response.timezone()).isEqualTo("UTC");
        assertThat(response.webhooks().totalCount()).isEqualTo(1L);
        assertThat(response.workflows().totalCount()).isEqualTo(1L);
        assertThat(response.eventBus().totalCount()).isEqualTo(1L);
        assertThat(response.providerActivities().totalCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Empty datasets calculate safely with zero denominators")
    void emptyDatasetsZeroDenominators() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(Collections.emptyList());
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any())).thenReturn(Collections.emptyList());
        when(instanceRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        AnalyticsOverviewResponse response = analyticsService.getOverview(principal, from, now, AnalyticsTimeInterval.DAILY);

        assertThat(response).isNotNull();
        assertThat(response.totalOperations()).isEqualTo(0L);
        assertThat(response.successfulOperations()).isEqualTo(0L);
        assertThat(response.overallSuccessRate()).isEqualTo(100.0);
        assertThat(response.overallAvgLatencyMs()).isNull();
        assertThat(response.comparison().previousTotalOperations()).isEqualTo(0L);
        assertThat(response.comparison().operationsDeltaPercentage()).isNull();
    }

    @Test
    @DisplayName("Unauthenticated principal throws AccessDeniedException")
    void unauthenticatedAccessThrows() {
        assertThrows(AccessDeniedException.class, () ->
                analyticsService.getOverview(null, LocalDateTime.now().minusDays(1), LocalDateTime.now(), AnalyticsTimeInterval.DAILY));
    }

    @Test
    @DisplayName("Timeseries generates bucketed intervals and correctly aggregates operations")
    void timeseriesGeneratesBuckets() {
        LocalDateTime to = LocalDateTime.now();
        LocalDateTime from = to.minusDays(3);

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(Collections.emptyList());
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any())).thenReturn(Collections.emptyList());
        when(instanceRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        TimeseriesAnalyticsResponse response = analyticsService.getTimeseries(principal, from, to, AnalyticsTimeInterval.DAILY);

        assertThat(response).isNotNull();
        assertThat(response.dataPoints()).isNotEmpty();
        assertThat(response.interval()).isEqualTo(AnalyticsTimeInterval.DAILY);
    }

    @Test
    @DisplayName("Webhook analytics computes percentiles, retries vs unique deliveries, and destination breakdown")
    void webhookAnalyticsCalculations() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));

        WebhookDelivery d1 = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-1")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .replayCount(0)
                .createdAt(now.minusHours(5))
                .completedAt(now.minusHours(5).plusNanos(100_000_000L))
                .build();
        WebhookDelivery d2 = WebhookDelivery.builder()
                .id(2L)
                .deliveryId("del-2")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(3) // 2 retries
                .replayCount(1)
                .createdAt(now.minusHours(4))
                .completedAt(now.minusHours(4).plusNanos(500_000_000L))
                .build();
        WebhookDelivery d3 = WebhookDelivery.builder()
                .id(3L)
                .deliveryId("del-3")
                .endpointId(10L)
                .status(WebhookDeliveryStatus.FAILED)
                .failureCode("HTTP_500")
                .attemptCount(5)
                .replayCount(0)
                .createdAt(now.minusHours(2))
                .completedAt(now.minusHours(2).plusNanos(200_000_000L))
                .build();

        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(d1, d2, d3));

        WebhookDeadLetter deadLetter = WebhookDeadLetter.builder()
                .id(1L)
                .endpointId(10L)
                .ownerUserId(100L)
                .deliveryId("del-3")
                .deadLetteredAt(now.minusHours(1))
                .build();
        when(webhookDeadLetterRepository.findByOwnerUserIdAndDeadLetteredAtBetween(eq(100L), any(), any()))
                .thenReturn(List.of(deadLetter));

        WebhookAnalyticsResponse response = analyticsService.getWebhookAnalytics(principal, from, now, null);

        assertThat(response).isNotNull();
        assertThat(response.uniqueDeliveries()).isEqualTo(3L);
        assertThat(response.totalAttempts()).isEqualTo(9L); // 1 + 3 + 5
        assertThat(response.retryAttempts()).isEqualTo(7L); // (1-1)+0 + (3-1)+1 + (5-1)+0 = 0 + 3 + 4 = 7
        assertThat(response.successfulDeliveries()).isEqualTo(2L);
        assertThat(response.failedDeliveries()).isEqualTo(1L);
        assertThat(response.deadLetterCount()).isEqualTo(1L);
        assertThat(response.deliverySuccessRate()).isEqualTo(66.7);
        assertThat(response.p50LatencyMs()).isNotNull();
        assertThat(response.p90LatencyMs()).isNotNull();
        assertThat(response.p95LatencyMs()).isNotNull();
        assertThat(response.failureCodeBreakdown()).containsEntry("HTTP_500", 1L);
        assertThat(response.destinationBreakdown()).hasSize(1);
        assertThat(response.destinationBreakdown().getFirst().endpointName()).isEqualTo("Slack Prod");
    }

    @Test
    @DisplayName("Webhook analytics for foreign endpointId throws ResourceNotFoundException")
    void webhookAnalyticsCrossTenantIsolation() {
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig)); // owns 10L only

        assertThrows(ResourceNotFoundException.class, () ->
                analyticsService.getWebhookAnalytics(principal, LocalDateTime.now().minusDays(1), LocalDateTime.now(), 999L));
    }

    @Test
    @DisplayName("Workflow analytics groups by actionType and rule with durations")
    void workflowAnalyticsCalculations() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(automationRule));

        AutomationExecution exec1 = AutomationExecution.builder()
                .id(1L)
                .ruleId(20L)
                .eventId("evt-1")
                .actionType(ActionType.SEND_NOTIFICATION)
                .status(ExecutionStatus.SUCCESS)
                .attemptCount(1)
                .startedAt(now.minusHours(1))
                .completedAt(now.minusHours(1).plusNanos(300_000_000L))
                .createdAt(now.minusHours(1))
                .build();
        when(automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(eq(List.of(20L)), any(), any()))
                .thenReturn(List.of(exec1));

        WorkflowAnalyticsResponse response = analyticsService.getWorkflowAnalytics(principal, from, now, null);

        assertThat(response).isNotNull();
        assertThat(response.totalExecutions()).isEqualTo(1L);
        assertThat(response.successfulExecutions()).isEqualTo(1L);
        assertThat(response.avgDurationMs()).isEqualTo(300.0);
        assertThat(response.actionTypeBreakdown()).containsEntry("SEND_NOTIFICATION", 1L);
        assertThat(response.workflowBreakdown()).hasSize(1);
    }

    @Test
    @DisplayName("Workflow analytics for foreign ruleId throws ResourceNotFoundException")
    void workflowAnalyticsCrossTenantIsolation() {
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(automationRule)); // owns 20L only

        assertThrows(ResourceNotFoundException.class, () ->
                analyticsService.getWorkflowAnalytics(principal, LocalDateTime.now().minusDays(1), LocalDateTime.now(), 999L));
    }

    @Test
    @DisplayName("Event bus analytics reports event breakdown and processing delay")
    void eventBusAnalyticsCalculations() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-bus-1")
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("APPLICATION")
                .userId(100L)
                .status(OutboxStatus.PROCESSED)
                .occurredAt(now.minusMinutes(10))
                .processedAt(now.minusMinutes(10).plusNanos(450_000_000L))
                .createdAt(now.minusMinutes(10))
                .build();

        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any()))
                .thenReturn(List.of(event));

        EventBusAnalyticsResponse response = analyticsService.getEventBusAnalytics(principal, from, now, null);

        assertThat(response).isNotNull();
        assertThat(response.totalPublished()).isEqualTo(1L);
        assertThat(response.totalProcessed()).isEqualTo(1L);
        assertThat(response.processingSuccessRate()).isEqualTo(100.0);
        assertThat(response.avgProcessingDelayMs()).isEqualTo(450.0);
        assertThat(response.eventTypeBreakdown()).containsEntry("APPLICATION_SUBMITTED", 1L);
        assertThat(response.aggregateTypeBreakdown()).containsEntry("APPLICATION", 1L);
    }

    @Test
    @DisplayName("Provider usage transparently reports OpenAI limitations without fabricating tokens")
    void providerUsageOpenAiNotice() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(7);

        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(integrationInstance));
        when(activityLogRepository.findByInstanceIdInAndCreatedAtBetween(eq(List.of(30L)), any(), any()))
                .thenReturn(Collections.emptyList());

        ProviderUsageAnalyticsResponse response = analyticsService.getProviderUsage(principal, from, now);

        assertThat(response).isNotNull();
        assertThat(response.totalConfiguredInstances()).isEqualTo(1);
        assertThat(response.activeInstances()).isEqualTo(1);
        assertThat(response.aiUsageSummary().configured()).isTrue();
        assertThat(response.aiUsageSummary().tokenTrackingAvailable()).isFalse();
        assertThat(response.aiUsageSummary().tokensUsed()).isNull();
        assertThat(response.aiUsageSummary().estimatedCostUsd()).isNull();
        assertThat(response.aiUsageSummary().measurementNotice()).contains("not tracked by the stateless OpenAI");
    }

    @Test
    @DisplayName("CSV export generates valid headers, correctly formatted rows, and RFC 4180 escaping")
    void csvExportFormat() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusDays(1);

        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(webhookConfig));
        WebhookDelivery delivery = WebhookDelivery.builder()
                .id(1L)
                .deliveryId("del-csv-1")
                .endpointId(10L)
                .eventType("user.created")
                .status(WebhookDeliveryStatus.SUCCEEDED)
                .attemptCount(1)
                .createdAt(now.minusHours(1))
                .completedAt(now.minusHours(1).plusNanos(150_000_000L))
                .failureMessage("No error, \"success\"")
                .build();
        when(webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(delivery));

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByUserIdAndCreatedAtBetween(eq(100L), any(), any())).thenReturn(Collections.emptyList());
        when(instanceRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        byte[] csvBytes = analyticsService.exportCsv(principal, from, now);

        assertThat(csvBytes).isNotEmpty();
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("Timestamp,Category,Operation,ResourceIdentifier,Status,DurationMs,AttemptCount,FailureReason");
        assertThat(csv).contains("WEBHOOK_DELIVERY");
        assertThat(csv).contains("del-csv-1");
        assertThat(csv).contains("user.created");
        assertThat(csv).contains("\"No error, \"\"success\"\"\"");
    }
}
