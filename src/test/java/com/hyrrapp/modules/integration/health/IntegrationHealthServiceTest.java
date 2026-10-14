package com.hyrrapp.modules.integration.health;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.dto.IntegrationValidationResultDto;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.health.dto.*;
import java.util.UUID;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.health.model.HealthState;
import com.hyrrapp.modules.integration.health.service.impl.IntegrationAlertingEngine;
import com.hyrrapp.modules.integration.health.service.impl.IntegrationHealthServiceImpl;
import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationHealthServiceTest {

    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private IntegrationInstanceService instanceService;
    @Mock private IntegrationAdapterRegistry adapterRegistry;
    @Mock private WebhookConfigRepository webhookConfigRepository;
    @Mock private WebhookDeliveryRepository webhookDeliveryRepository;
    @Mock private WebhookDeadLetterRepository webhookDeadLetterRepository;
    @Mock private AutomationRuleRepository automationRuleRepository;
    @Mock private AutomationExecutionRepository automationExecutionRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private NotificationService notificationService;

    private IntegrationAlertingEngine alertingEngine;
    private IntegrationHealthServiceImpl healthService;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal otherPrincipal;

    @BeforeEach
    void setUp() {
        alertingEngine = new IntegrationAlertingEngine(notificationService);
        healthService = new IntegrationHealthServiceImpl(
                instanceRepository,
                instanceService,
                adapterRegistry,
                webhookConfigRepository,
                webhookDeliveryRepository,
                webhookDeadLetterRepository,
                automationRuleRepository,
                automationExecutionRepository,
                outboxEventRepository,
                alertingEngine
        );

        ownerPrincipal = UserPrincipal.builder().id(100L).email("owner@hyrrapp.com").build();
        otherPrincipal = UserPrincipal.builder().id(200L).email("intruder@hyrrapp.com").build();
    }

    @Test
    @DisplayName("Dashboard returns HEALTHY when all components operational")
    void dashboardSummaryHealthyWhenAllComponentsOperational() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(1L).userId(100L).scope(IntegrationScope.PERSONAL_USER)
                .name("Slack Alerting").providerId("slack")
                .status(IntegrationLifecycleState.CONNECTED)
                .healthStatus(IntegrationHealthStatus.HEALTHY)
                .enabled(true)
                .build();
        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(inst));

        WebhookConfig wh = WebhookConfig.builder()
                .id(10L).ownerUserId(100L).name("Zapier Webhook")
                .active(true).status("ACTIVE").lastTriggered(LocalDateTime.now())
                .build();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(wh));
        when(webhookDeliveryRepository.findByEndpointIdAndCreatedAtAfter(eq(10L), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        WebhookDelivery.builder().id(1L).status(WebhookDeliveryStatus.SUCCEEDED).build()
                ));
        when(webhookDeadLetterRepository.countByOwnerUserIdAndEndpointId(100L, 10L)).thenReturn(0L);

        AutomationRule rule = AutomationRule.builder().id(50L).ownerUserId(100L).status("ACTIVE").build();
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(rule));
        when(automationExecutionRepository.findByRuleIdInAndCreatedAtAfter(any(), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        AutomationExecution.builder().id(1L).status(ExecutionStatus.SUCCESS).build()
                ));

        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(0L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);

        IntegrationHealthDashboardResponse dashboard = healthService.getDashboard(ownerPrincipal, 1440);

        assertThat(dashboard.overallHealth()).isEqualTo(HealthState.HEALTHY);
        assertThat(dashboard.healthyCount()).isEqualTo(1);
        assertThat(dashboard.instances()).hasSize(1);
        assertThat(dashboard.webhooks()).hasSize(1);
        assertThat(dashboard.webhooks().get(0).healthState()).isEqualTo(HealthState.HEALTHY);
        assertThat(dashboard.workflowHealth().healthState()).isEqualTo(HealthState.HEALTHY);
        assertThat(dashboard.eventBusHealth().healthState()).isEqualTo(HealthState.HEALTHY);
    }

    @Test
    @DisplayName("Dashboard returns DEGRADED when webhook failure rate is elevated or outbox has moderate backlog")
    void dashboardSummaryDegradedWhenWebhookLatencyOrRetriesElevated() {
        when(instanceRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        WebhookConfig wh = WebhookConfig.builder()
                .id(10L).ownerUserId(100L).name("Zapier Webhook")
                .active(true).status("ACTIVE")
                .build();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(wh));

        // 4 deliveries: 3 succeeded, 1 failed -> 75% success rate (between 75% and 95% = DEGRADED)
        when(webhookDeliveryRepository.findByEndpointIdAndCreatedAtAfter(eq(10L), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        WebhookDelivery.builder().id(1L).status(WebhookDeliveryStatus.SUCCEEDED).build(),
                        WebhookDelivery.builder().id(2L).status(WebhookDeliveryStatus.SUCCEEDED).build(),
                        WebhookDelivery.builder().id(3L).status(WebhookDeliveryStatus.SUCCEEDED).build(),
                        WebhookDelivery.builder().id(4L).status(WebhookDeliveryStatus.FAILED).failureMessage("504 Gateway Timeout").build()
                ));
        when(webhookDeadLetterRepository.countByOwnerUserIdAndEndpointId(100L, 10L)).thenReturn(0L);

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(0L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);

        IntegrationHealthDashboardResponse dashboard = healthService.getDashboard(ownerPrincipal, 1440);

        assertThat(dashboard.overallHealth()).isEqualTo(HealthState.DEGRADED);
        assertThat(dashboard.webhooks().get(0).healthState()).isEqualTo(HealthState.DEGRADED);
    }

    @Test
    @DisplayName("Dashboard returns UNHEALTHY when dead letters exist or integration instance in error")
    void dashboardSummaryUnhealthyWhenDeadLettersOrConnectionFails() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(2L).userId(100L).scope(IntegrationScope.PERSONAL_USER)
                .name("Greenhouse ATS").providerId("greenhouse-ats")
                .status(IntegrationLifecycleState.ERROR)
                .healthStatus(IntegrationHealthStatus.UNHEALTHY)
                .lastErrorSummary("Invalid OAuth access token")
                .enabled(true)
                .build();
        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(inst));

        WebhookConfig wh = WebhookConfig.builder()
                .id(10L).ownerUserId(100L).name("Failing Webhook")
                .active(true).status("ACTIVE")
                .build();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(wh));
        when(webhookDeadLetterRepository.countByOwnerUserIdAndEndpointId(100L, 10L)).thenReturn(3L);

        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(0L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);

        IntegrationHealthDashboardResponse dashboard = healthService.getDashboard(ownerPrincipal, 1440);

        assertThat(dashboard.overallHealth()).isEqualTo(HealthState.UNHEALTHY);
        assertThat(dashboard.unhealthyCount()).isEqualTo(1);
        assertThat(dashboard.webhooks().get(0).healthState()).isEqualTo(HealthState.UNHEALTHY);
        assertThat(dashboard.activeAlerts()).isNotEmpty();
    }

    @Test
    @DisplayName("Dashboard returns DISABLED when all components deactivated")
    void dashboardSummaryDisabledWhenAllComponentsDeactivated() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(1L).userId(100L).enabled(false).status(IntegrationLifecycleState.DISABLED).build();
        when(instanceRepository.findByUserId(100L)).thenReturn(List.of(inst));

        WebhookConfig wh = WebhookConfig.builder()
                .id(10L).ownerUserId(100L).active(false).status("DISABLED").build();
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(List.of(wh));

        AutomationRule rule = AutomationRule.builder().id(50L).ownerUserId(100L).status("PAUSED").build();
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(rule));

        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(0L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);

        IntegrationHealthDashboardResponse dashboard = healthService.getDashboard(ownerPrincipal, 1440);

        assertThat(dashboard.overallHealth()).isEqualTo(HealthState.DISABLED);
        assertThat(dashboard.disabledCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Dashboard returns UNKNOWN when no signals exist and does not invent success")
    void dashboardSummaryUnknownWhenNoTelemetryOrProbingSupported() {
        when(instanceRepository.findByUserId(100L)).thenReturn(Collections.emptyList());
        when(webhookConfigRepository.findByOwnerUserId(100L)).thenReturn(Collections.emptyList());
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(Collections.emptyList());
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(0L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);

        IntegrationHealthDashboardResponse dashboard = healthService.getDashboard(ownerPrincipal, 1440);

        assertThat(dashboard.overallHealth()).isEqualTo(HealthState.UNKNOWN);
    }

    @Test
    @DisplayName("Owner isolation prevents unauthorized cross-tenant inspection")
    void ownerIsolationEnforcedAcrossAllTenants() {
        IntegrationInstance inst = IntegrationInstance.builder().id(99L).userId(200L).build();
        when(instanceRepository.findById(99L)).thenReturn(Optional.of(inst));

        assertThrows(ResourceNotFoundException.class, () -> healthService.getInstanceHealth(ownerPrincipal, 99L, 1440));
        assertThrows(ResourceNotFoundException.class, () -> healthService.checkInstanceHealth(ownerPrincipal, 99L));
    }

    @Test
    @DisplayName("Unauthenticated request is rejected with AccessDeniedException")
    void unauthenticatedRequestRejected() {
        assertThrows(AccessDeniedException.class, () -> healthService.getDashboard(null, 1440));
        assertThrows(AccessDeniedException.class, () -> healthService.getInstanceHealth(null, 1L, 1440));
        assertThrows(AccessDeniedException.class, () -> healthService.getWebhookHealth(null, 1L, 1440));
    }

    @Test
    @DisplayName("Sensitive secrets are excluded and error messages are capped safely")
    void sensitiveInformationExcludedFromResponses() {
        String hugeStacktrace = "Exception at line 100...".repeat(50);
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(1L).userId(100L)
                .name("Secure API")
                .providerId("rest-api")
                .status(IntegrationLifecycleState.CONNECTED)
                .healthStatus(IntegrationHealthStatus.HEALTHY)
                .lastErrorSummary(hugeStacktrace)
                .configMetadata("{\"client_secret\":\"super_secret_token\"}")
                .enabled(true)
                .build();
        when(instanceRepository.findById(1L)).thenReturn(Optional.of(inst));

        InstanceHealthDetailResponse detail = healthService.getInstanceHealth(ownerPrincipal, 1L, 1440);

        assertThat(detail.lastErrorSummary()).hasSize(500);
        assertThat(detail.toString()).doesNotContain("super_secret_token");
    }

    @Test
    @DisplayName("Alert deduplication and cooldown prevents alert storms")
    void alertDeduplicationAndCooldownHandling() {
        IntegrationHealthAlertDto alert1 = IntegrationHealthAlertDto.builder()
                .alertKey("INSTANCE_UNHEALTHY:1")
                .title("Connection Failed")
                .description("Bad token")
                .build();

        List<IntegrationHealthAlertDto> firstPass = alertingEngine.processAlerts(100L, List.of(alert1));
        assertThat(firstPass).hasSize(1);
        String alertId = firstPass.get(0).alertId();

        // Second pass immediately with same alert key
        List<IntegrationHealthAlertDto> secondPass = alertingEngine.processAlerts(100L, List.of(alert1));
        assertThat(secondPass).hasSize(1);
        assertThat(secondPass.get(0).alertId()).isEqualTo(alertId); // Same alert preserved, no duplicate created

        // Acknowledge alert
        Optional<IntegrationHealthAlertDto> ack = alertingEngine.acknowledge(100L, alertId, "owner");
        assertThat(ack).isPresent();
        assertThat(ack.get().status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
    }

    @Test
    @DisplayName("Live health check triggers validation via existing instance service")
    void checkInstanceHealthTriggersLiveValidationForAuthorizedOwner() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(1L).userId(100L).enabled(true).status(IntegrationLifecycleState.CONNECTED).providerId("slack").build();
        when(instanceRepository.findById(1L)).thenReturn(Optional.of(inst));
        when(instanceService.validateConnection(ownerPrincipal, 1L))
                .thenReturn(IntegrationValidationResultDto.builder().successful(true).statusMessage("Connected").build());

        InstanceHealthDetailResponse res = healthService.checkInstanceHealth(ownerPrincipal, 1L);

        verify(instanceService).validateConnection(ownerPrincipal, 1L);
        assertThat(res.id()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Event bus health boundaries: backlog and oldest unprocessed event age")
    void eventBusHealthBoundaries() {
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(6L);
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PROCESSING)).thenReturn(0L);
        when(outboxEventRepository.findFirstByUserIdAndStatusInOrderByCreatedAtAsc(eq(100L), any()))
                .thenReturn(Optional.of(OutboxEvent.builder().id(101L).createdAt(LocalDateTime.now().minusSeconds(100)).build()));
        when(outboxEventRepository.findByUserIdAndCreatedAtAfter(eq(100L), any()))
                .thenReturn(Collections.emptyList());

        // Backlog 6 is > 5, so DEGRADED
        EventBusHealthDetailResponse resDegraded = healthService.getEventBusHealth(ownerPrincipal, 60);
        assertThat(resDegraded.healthState()).isEqualTo(HealthState.DEGRADED);
        assertThat(resDegraded.pendingBacklogCount()).isEqualTo(6L);

        // Backlog 25 is > 20, so UNHEALTHY
        when(outboxEventRepository.countByUserIdAndStatus(100L, OutboxStatus.PENDING)).thenReturn(25L);
        EventBusHealthDetailResponse resUnhealthy = healthService.getEventBusHealth(ownerPrincipal, 60);
        assertThat(resUnhealthy.healthState()).isEqualTo(HealthState.UNHEALTHY);
        assertThat(resUnhealthy.pendingBacklogCount()).isEqualTo(25L);
    }

    @Test
    @DisplayName("Workflow health boundaries: stalled executions cause DEGRADED state")
    void workflowHealthStalledExecutionsBoundary() {
        AutomationRule rule = AutomationRule.builder().id(50L).ownerUserId(100L).status("ACTIVE").build();
        when(automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(100L)).thenReturn(List.of(rule));

        // 1 running execution that is stalled (claimUntil in past)
        AutomationExecution stalledExec = AutomationExecution.builder()
                .id(1L)
                .ruleId(50L)
                .status(ExecutionStatus.RUNNING)
                .claimUntil(LocalDateTime.now().minusMinutes(5))
                .createdAt(LocalDateTime.now().minusMinutes(10))
                .build();
        when(automationExecutionRepository.findByRuleIdInAndCreatedAtAfter(any(), any()))
                .thenReturn(List.of(stalledExec));

        WorkflowHealthDetailResponse res = healthService.getWorkflowHealth(ownerPrincipal, 60);
        assertThat(res.healthState()).isEqualTo(HealthState.DEGRADED);
        assertThat(res.stalledExecutionsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Alert auto-resolution when failing condition recovers")
    void alertAutoResolutionWhenConditionRecovers() {
        IntegrationHealthAlertDto alert = IntegrationHealthAlertDto.builder()
                .alertKey("WEBHOOK_DEAD_LETTER:10")
                .componentType(com.hyrrapp.modules.integration.health.model.HealthComponentType.WEBHOOK_ENDPOINT)
                .componentId(10L)
                .componentName("Hook")
                .severity(com.hyrrapp.modules.integration.health.model.AlertSeverity.CRITICAL)
                .title("Dead letter detected")
                .description("Dead letter count > 0")
                .build();

        // 1. Alert is detected
        List<IntegrationHealthAlertDto> active = alertingEngine.processAlerts(100L, List.of(alert));
        assertThat(active).hasSize(1);
        assertThat(active.get(0).status()).isEqualTo(AlertStatus.ACTIVE);

        // 2. Telemetry recovers: no detections
        List<IntegrationHealthAlertDto> resolved = alertingEngine.processAlerts(100L, Collections.emptyList());
        assertThat(resolved).isEmpty();

        // 3. Active alerts query returns empty
        List<IntegrationHealthAlertDto> current = alertingEngine.getActiveAlerts(100L);
        assertThat(current).isEmpty();
    }
}

