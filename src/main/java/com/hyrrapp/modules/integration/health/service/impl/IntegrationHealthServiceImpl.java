package com.hyrrapp.modules.integration.health.service.impl;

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
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.HealthComponentType;
import com.hyrrapp.modules.integration.health.model.HealthState;
import com.hyrrapp.modules.integration.health.service.IntegrationHealthService;
import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationHealthServiceImpl implements IntegrationHealthService {

    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationInstanceService instanceService;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final WebhookConfigRepository webhookConfigRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final WebhookDeadLetterRepository webhookDeadLetterRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final IntegrationAlertingEngine alertingEngine;

    @Override
    @Transactional(readOnly = true)
    public IntegrationHealthDashboardResponse getDashboard(UserPrincipal principal, int windowMinutes) {
        requirePrincipal(principal);
        int boundedWindow = Math.min(Math.max(windowMinutes, 5), 10080); // 5 mins to 7 days
        LocalDateTime since = LocalDateTime.now().minusMinutes(boundedWindow);

        // 1. Instances Health
        List<IntegrationInstance> instances = instanceRepository.findByUserId(principal.getId());
        List<InstanceHealthDetailResponse> instanceDetails = instances.stream()
                .map(this::mapInstance)
                .toList();

        int healthy = 0, degraded = 0, unhealthy = 0, disabled = 0, unknown = 0;
        for (InstanceHealthDetailResponse inst : instanceDetails) {
            switch (inst.healthState()) {
                case HEALTHY -> healthy++;
                case DEGRADED -> degraded++;
                case UNHEALTHY -> unhealthy++;
                case DISABLED -> disabled++;
                case UNKNOWN -> unknown++;
            }
        }

        // 2. Webhooks Health
        List<WebhookConfig> webhookConfigs = webhookConfigRepository.findByOwnerUserId(principal.getId());
        List<WebhookHealthDetailResponse> webhookDetails = webhookConfigs.stream()
                .map(cfg -> mapWebhook(cfg, since))
                .toList();

        // 3. Workflows Health
        WorkflowHealthDetailResponse workflowHealth = computeWorkflowHealth(principal.getId(), since);

        // 4. Event Bus Health
        EventBusHealthDetailResponse eventBusHealth = computeEventBusHealth(principal.getId(), since);

        // 5. Evaluate Alerts
        List<IntegrationHealthAlertDto> detectedAlerts = new ArrayList<>();
        collectAlerts(instanceDetails, webhookDetails, workflowHealth, eventBusHealth, detectedAlerts);
        List<IntegrationHealthAlertDto> activeAlerts = alertingEngine.processAlerts(principal.getId(), detectedAlerts);

        // 6. Overall Health calculation
        HealthState overall = computeOverallHealth(instanceDetails, webhookDetails, workflowHealth, eventBusHealth);

        return IntegrationHealthDashboardResponse.builder()
                .overallHealth(overall)
                .healthyCount(healthy)
                .degradedCount(degraded)
                .unhealthyCount(unhealthy)
                .disabledCount(disabled)
                .unknownCount(unknown)
                .windowMinutes(boundedWindow)
                .instances(instanceDetails)
                .webhooks(webhookDetails)
                .workflowHealth(workflowHealth)
                .eventBusHealth(eventBusHealth)
                .activeAlerts(activeAlerts)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InstanceHealthDetailResponse getInstanceHealth(UserPrincipal principal, Long instanceId, int windowMinutes) {
        requirePrincipal(principal);
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .filter(i -> Objects.equals(i.getUserId(), principal.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));
        return mapInstance(instance);
    }

    @Override
    @Transactional
    public InstanceHealthDetailResponse checkInstanceHealth(UserPrincipal principal, Long instanceId) {
        requirePrincipal(principal);
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .filter(i -> Objects.equals(i.getUserId(), principal.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        if (!instance.isEnabled() || instance.getStatus() == IntegrationLifecycleState.DISABLED) {
            return mapInstance(instance);
        }

        try {
            IntegrationValidationResultDto res = instanceService.validateConnection(principal, instanceId);
            log.info("Ran health check on instance id={} result={}", instanceId, res.isSuccessful());
        } catch (Exception e) {
            log.warn("Health check exception on instance id={}: {}", instanceId, e.getMessage());
        }

        IntegrationInstance refreshed = instanceRepository.findById(instanceId).orElse(instance);
        return mapInstance(refreshed);
    }

    @Override
    @Transactional(readOnly = true)
    public WebhookHealthDetailResponse getWebhookHealth(UserPrincipal principal, Long endpointId, int windowMinutes) {
        requirePrincipal(principal);
        WebhookConfig config = webhookConfigRepository.findByIdAndOwnerUserId(endpointId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found: " + endpointId));
        int boundedWindow = Math.min(Math.max(windowMinutes, 5), 10080);
        return mapWebhook(config, LocalDateTime.now().minusMinutes(boundedWindow));
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowHealthDetailResponse getWorkflowHealth(UserPrincipal principal, int windowMinutes) {
        requirePrincipal(principal);
        int boundedWindow = Math.min(Math.max(windowMinutes, 5), 10080);
        return computeWorkflowHealth(principal.getId(), LocalDateTime.now().minusMinutes(boundedWindow));
    }

    @Override
    @Transactional(readOnly = true)
    public EventBusHealthDetailResponse getEventBusHealth(UserPrincipal principal, int windowMinutes) {
        requirePrincipal(principal);
        int boundedWindow = Math.min(Math.max(windowMinutes, 5), 10080);
        return computeEventBusHealth(principal.getId(), LocalDateTime.now().minusMinutes(boundedWindow));
    }

    @Override
    public List<IntegrationHealthAlertDto> getAlerts(UserPrincipal principal) {
        requirePrincipal(principal);
        return alertingEngine.getActiveAlerts(principal.getId());
    }

    @Override
    public IntegrationHealthAlertDto acknowledgeAlert(UserPrincipal principal, String alertId, AcknowledgeAlertRequest request) {
        requirePrincipal(principal);
        return alertingEngine.acknowledge(principal.getId(), alertId, principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found or already resolved: " + alertId));
    }

    // Mappers and Calculations

    private InstanceHealthDetailResponse mapInstance(IntegrationInstance instance) {
        boolean supportsLive = adapterRegistry != null && adapterRegistry.hasAdapter(instance.getProviderId());

        HealthState state;
        if (!instance.isEnabled() || instance.getStatus() == IntegrationLifecycleState.DISABLED) {
            state = HealthState.DISABLED;
        } else if (instance.getStatus() == IntegrationLifecycleState.ERROR
                || instance.getHealthStatus() == IntegrationHealthStatus.UNHEALTHY) {
            state = HealthState.UNHEALTHY;
        } else if (instance.getStatus() == IntegrationLifecycleState.DEGRADED
                || instance.getHealthStatus() == IntegrationHealthStatus.DEGRADED) {
            state = HealthState.DEGRADED;
        } else if (instance.getHealthStatus() == IntegrationHealthStatus.HEALTHY
                && instance.getStatus() == IntegrationLifecycleState.CONNECTED) {
            state = HealthState.HEALTHY;
        } else {
            state = HealthState.UNKNOWN;
        }

        String safeError = instance.getLastErrorSummary() == null ? null
                : instance.getLastErrorSummary().substring(0, Math.min(500, instance.getLastErrorSummary().length()));

        return InstanceHealthDetailResponse.builder()
                .id(instance.getId())
                .instanceKey(instance.getInstanceKey())
                .providerId(instance.getProviderId())
                .name(instance.getName())
                .scope(instance.getScope())
                .companyId(instance.getCompanyId())
                .userId(instance.getUserId())
                .enabled(instance.isEnabled())
                .lifecycleState(instance.getStatus())
                .healthState(state)
                .statusMessage(instance.getStatusMessage())
                .lastHealthCheckedAt(instance.getLastHealthCheckedAt())
                .lastValidationStatus(instance.getLastValidationStatus())
                .lastErrorSummary(safeError)
                .adapterSupportsLiveProbe(supportsLive)
                .build();
    }

    private WebhookHealthDetailResponse mapWebhook(WebhookConfig config, LocalDateTime since) {
        List<WebhookDelivery> deliveries = webhookDeliveryRepository
                .findByEndpointIdAndCreatedAtAfter(config.getId(), since);

        long succeeded = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.SUCCEEDED).count();
        long failed = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED).count();
        long retrying = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.RETRY_SCHEDULED).count();
        long pending = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.PENDING
                || d.getStatus() == WebhookDeliveryStatus.DELIVERING).count();

        long total = deliveries.size();
        double successRate = total > 0 ? (succeeded * 100.0) / total : 100.0;

        long deadLetters = webhookDeadLetterRepository.countByOwnerUserIdAndEndpointId(config.getOwnerUserId(), config.getId());

        Optional<WebhookDelivery> oldestPending = webhookDeliveryRepository
                .findFirstByEndpointIdAndStatusInOrderByCreatedAtAsc(config.getId(),
                        List.of(WebhookDeliveryStatus.PENDING, WebhookDeliveryStatus.DELIVERING));

        Long oldestPendingAgeSeconds = oldestPending
                .map(d -> Duration.between(d.getCreatedAt(), LocalDateTime.now()).toSeconds())
                .orElse(null);

        HealthState healthState;
        if (Boolean.FALSE.equals(config.getActive()) || "DISABLED".equalsIgnoreCase(config.getStatus())) {
            healthState = HealthState.DISABLED;
        } else if (deadLetters > 0 || (total >= 3 && successRate < 75.0)) {
            healthState = HealthState.UNHEALTHY;
        } else if (total >= 3 && successRate < 95.0) {
            healthState = HealthState.DEGRADED;
        } else if (config.getLastTriggered() != null || total > 0) {
            healthState = HealthState.HEALTHY;
        } else {
            healthState = HealthState.UNKNOWN;
        }

        String lastFailure = deliveries.stream()
                .filter(d -> d.getFailureMessage() != null)
                .max(Comparator.comparing(WebhookDelivery::getCreatedAt))
                .map(d -> d.getFailureMessage().substring(0, Math.min(500, d.getFailureMessage().length())))
                .orElse(null);

        return WebhookHealthDetailResponse.builder()
                .endpointId(config.getId())
                .endpointName(config.getName())
                .url(config.getUrl())
                .active(Boolean.TRUE.equals(config.getActive()))
                .status(config.getStatus())
                .healthState(healthState)
                .totalDeliveriesWindow(total)
                .succeededDeliveriesWindow(succeeded)
                .failedDeliveriesWindow(failed)
                .retryingDeliveriesWindow(retrying)
                .successRate(successRate)
                .pendingDeliveriesCount(pending)
                .oldestPendingAgeSeconds(oldestPendingAgeSeconds)
                .deadLetterCount(deadLetters)
                .lastTriggeredAt(config.getLastTriggered())
                .lastFailureReason(lastFailure)
                .build();
    }

    private WorkflowHealthDetailResponse computeWorkflowHealth(Long userId, LocalDateTime since) {
        List<AutomationRule> rules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(userId);
        int total = rules.size();
        int active = (int) rules.stream().filter(r -> "ACTIVE".equalsIgnoreCase(r.getStatus())).count();
        int paused = (int) rules.stream().filter(r -> "PAUSED".equalsIgnoreCase(r.getStatus())).count();

        if (total == 0) {
            return WorkflowHealthDetailResponse.builder()
                    .totalWorkflows(0)
                    .activeWorkflows(0)
                    .pausedWorkflows(0)
                    .healthState(HealthState.UNKNOWN)
                    .totalExecutionsWindow(0)
                    .successfulExecutionsWindow(0)
                    .failedExecutionsWindow(0)
                    .successRate(100.0)
                    .stalledExecutionsCount(0)
                    .retryExhaustedCount(0)
                    .build();
        }

        Set<Long> ruleIds = rules.stream().map(AutomationRule::getId).collect(Collectors.toSet());
        List<AutomationExecution> executions = automationExecutionRepository.findByRuleIdInAndCreatedAtAfter(ruleIds, since);

        long successCount = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.SUCCESS).count();
        long failedCount = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.FAILED).count();
        long stalledCount = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.RUNNING
                && e.getClaimUntil() != null && e.getClaimUntil().isBefore(LocalDateTime.now())).count();

        long execTotal = executions.size();
        double rate = execTotal > 0 ? (successCount * 100.0) / execTotal : 100.0;

        HealthState state;
        if (active == 0) {
            state = HealthState.DISABLED;
        } else if (execTotal >= 3 && rate < 75.0) {
            state = HealthState.UNHEALTHY;
        } else if (stalledCount > 0 || (execTotal >= 3 && rate < 95.0)) {
            state = HealthState.DEGRADED;
        } else if (execTotal > 0) {
            state = HealthState.HEALTHY;
        } else {
            state = HealthState.UNKNOWN;
        }

        LocalDateTime lastExec = executions.stream()
                .map(AutomationExecution::getCreatedAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        return WorkflowHealthDetailResponse.builder()
                .totalWorkflows(total)
                .activeWorkflows(active)
                .pausedWorkflows(paused)
                .healthState(state)
                .totalExecutionsWindow(execTotal)
                .successfulExecutionsWindow(successCount)
                .failedExecutionsWindow(failedCount)
                .successRate(rate)
                .stalledExecutionsCount(stalledCount)
                .retryExhaustedCount(failedCount)
                .lastExecutionAt(lastExec)
                .build();
    }

    private EventBusHealthDetailResponse computeEventBusHealth(Long userId, LocalDateTime since) {
        long pending = outboxEventRepository.countByUserIdAndStatus(userId, OutboxStatus.PENDING);
        long processing = outboxEventRepository.countByUserIdAndStatus(userId, OutboxStatus.PROCESSING);
        long totalBacklog = pending + processing;

        Optional<OutboxEvent> oldestUnprocessed = outboxEventRepository
                .findFirstByUserIdAndStatusInOrderByCreatedAtAsc(userId, List.of(OutboxStatus.PENDING, OutboxStatus.PROCESSING));

        Long oldestAgeSeconds = oldestUnprocessed
                .map(e -> Duration.between(e.getCreatedAt(), LocalDateTime.now()).toSeconds())
                .orElse(null);

        List<OutboxEvent> recentEvents = outboxEventRepository.findByUserIdAndCreatedAtAfter(userId, since);
        long processed = recentEvents.stream().filter(e -> e.getStatus() == OutboxStatus.PROCESSED).count();
        long failed = recentEvents.stream().filter(e -> e.getStatus() == OutboxStatus.FAILED).count();

        HealthState state;
        if (totalBacklog > 20 || (oldestAgeSeconds != null && oldestAgeSeconds >= 900)) {
            state = HealthState.UNHEALTHY;
        } else if (totalBacklog > 5 || (oldestAgeSeconds != null && oldestAgeSeconds >= 300)) {
            state = HealthState.DEGRADED;
        } else {
            state = HealthState.HEALTHY;
        }

        LocalDateTime lastOccurred = recentEvents.stream()
                .map(OutboxEvent::getOccurredAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        return EventBusHealthDetailResponse.builder()
                .healthState(state)
                .pendingBacklogCount(pending)
                .processingCount(processing)
                .oldestUnprocessedAgeSeconds(oldestAgeSeconds)
                .processedWindow(processed)
                .failedWindow(failed)
                .lastEventOccurredAt(lastOccurred)
                .build();
    }

    private void collectAlerts(
            List<InstanceHealthDetailResponse> instances,
            List<WebhookHealthDetailResponse> webhooks,
            WorkflowHealthDetailResponse workflow,
            EventBusHealthDetailResponse eventBus,
            List<IntegrationHealthAlertDto> alerts
    ) {
        // Instances
        for (InstanceHealthDetailResponse inst : instances) {
            if (inst.healthState() == HealthState.UNHEALTHY) {
                alerts.add(IntegrationHealthAlertDto.builder()
                        .alertKey("INSTANCE_UNHEALTHY:" + inst.id())
                        .componentType(HealthComponentType.INTEGRATION_INSTANCE)
                        .componentId(inst.id())
                        .componentName(inst.name())
                        .severity(AlertSeverity.CRITICAL)
                        .title("Integration Connection Failed: " + inst.name())
                        .description("Connection validation failed for provider " + inst.providerId() + ". " + (inst.lastErrorSummary() != null ? inst.lastErrorSummary() : ""))
                        .build());
            } else if (inst.healthState() == HealthState.DEGRADED) {
                alerts.add(IntegrationHealthAlertDto.builder()
                        .alertKey("INSTANCE_DEGRADED:" + inst.id())
                        .componentType(HealthComponentType.INTEGRATION_INSTANCE)
                        .componentId(inst.id())
                        .componentName(inst.name())
                        .severity(AlertSeverity.WARNING)
                        .title("Integration Degraded: " + inst.name())
                        .description("Elevated latency or partial issues detected on provider " + inst.providerId())
                        .build());
            }
        }

        // Webhooks
        for (WebhookHealthDetailResponse wh : webhooks) {
            if (wh.deadLetterCount() > 0) {
                alerts.add(IntegrationHealthAlertDto.builder()
                        .alertKey("WEBHOOK_DEAD_LETTER:" + wh.endpointId())
                        .componentType(HealthComponentType.WEBHOOK_ENDPOINT)
                        .componentId(wh.endpointId())
                        .componentName(wh.endpointName())
                        .severity(AlertSeverity.CRITICAL)
                        .title("Webhook Dead Letters Detected: " + wh.endpointName())
                        .description("Endpoint has " + wh.deadLetterCount() + " dead-lettered deliveries requiring recovery.")
                        .build());
            } else if (wh.healthState() == HealthState.UNHEALTHY) {
                alerts.add(IntegrationHealthAlertDto.builder()
                        .alertKey("WEBHOOK_FAILURE_RATE:" + wh.endpointId())
                        .componentType(HealthComponentType.WEBHOOK_ENDPOINT)
                        .componentId(wh.endpointId())
                        .componentName(wh.endpointName())
                        .severity(AlertSeverity.WARNING)
                        .title("High Webhook Delivery Failure Rate: " + wh.endpointName())
                        .description("Success rate dropped to " + String.format(Locale.ROOT, "%.1f", wh.successRate()) + "%.")
                        .build());
            }
        }

        // Workflows
        if (workflow.healthState() == HealthState.UNHEALTHY) {
            alerts.add(IntegrationHealthAlertDto.builder()
                    .alertKey("WORKFLOW_ELEVATED_FAILURES")
                    .componentType(HealthComponentType.WORKFLOW_AUTOMATION)
                    .componentId(null)
                    .componentName("Workflow Engine")
                    .severity(AlertSeverity.CRITICAL)
                    .title("Sustained Workflow Execution Failures")
                    .description("Workflow automation success rate dropped to " + String.format(Locale.ROOT, "%.1f", workflow.successRate()) + "%.")
                    .build());
        } else if (workflow.stalledExecutionsCount() > 0) {
            alerts.add(IntegrationHealthAlertDto.builder()
                    .alertKey("WORKFLOW_STALLED_EXECUTIONS")
                    .componentType(HealthComponentType.WORKFLOW_AUTOMATION)
                    .componentId(null)
                    .componentName("Workflow Engine")
                    .severity(AlertSeverity.WARNING)
                    .title("Stalled Workflow Executions")
                    .description("Detected " + workflow.stalledExecutionsCount() + " stalled execution leases.")
                    .build());
        }

        // Event Bus
        if (eventBus.healthState() == HealthState.UNHEALTHY) {
            alerts.add(IntegrationHealthAlertDto.builder()
                    .alertKey("EVENT_BUS_BACKLOG")
                    .componentType(HealthComponentType.EVENT_BUS)
                    .componentId(null)
                    .componentName("Internal Event Bus")
                    .severity(AlertSeverity.CRITICAL)
                    .title("Severe Event Bus Outbox Backlog")
                    .description("Outbox queue has " + eventBus.pendingBacklogCount() + " pending events with oldest age " + eventBus.oldestUnprocessedAgeSeconds() + "s.")
                    .build());
        }
    }

    private HealthState computeOverallHealth(
            List<InstanceHealthDetailResponse> instances,
            List<WebhookHealthDetailResponse> webhooks,
            WorkflowHealthDetailResponse workflow,
            EventBusHealthDetailResponse eventBus
    ) {
        boolean hasUnhealthy = instances.stream().anyMatch(i -> i.healthState() == HealthState.UNHEALTHY)
                || webhooks.stream().anyMatch(w -> w.healthState() == HealthState.UNHEALTHY)
                || workflow.healthState() == HealthState.UNHEALTHY
                || eventBus.healthState() == HealthState.UNHEALTHY;

        if (hasUnhealthy) {
            return HealthState.UNHEALTHY;
        }

        boolean hasDegraded = instances.stream().anyMatch(i -> i.healthState() == HealthState.DEGRADED)
                || webhooks.stream().anyMatch(w -> w.healthState() == HealthState.DEGRADED)
                || workflow.healthState() == HealthState.DEGRADED
                || eventBus.healthState() == HealthState.DEGRADED;

        if (hasDegraded) {
            return HealthState.DEGRADED;
        }

        // Check if user has configured components
        boolean hasConfiguredComponents = !instances.isEmpty() || !webhooks.isEmpty() || workflow.totalWorkflows() > 0;
        if (!hasConfiguredComponents) {
            return HealthState.UNKNOWN;
        }

        boolean instancesAllDisabled = instances.isEmpty() || instances.stream().allMatch(i -> i.healthState() == HealthState.DISABLED);
        boolean webhooksAllDisabled = webhooks.isEmpty() || webhooks.stream().allMatch(w -> w.healthState() == HealthState.DISABLED);
        boolean workflowsAllDisabled = workflow.totalWorkflows() == 0 || workflow.healthState() == HealthState.DISABLED;

        if (instancesAllDisabled && webhooksAllDisabled && workflowsAllDisabled) {
            return HealthState.DISABLED;
        }

        boolean hasHealthy = instances.stream().anyMatch(i -> i.healthState() == HealthState.HEALTHY)
                || webhooks.stream().anyMatch(w -> w.healthState() == HealthState.HEALTHY)
                || workflow.healthState() == HealthState.HEALTHY
                || eventBus.healthState() == HealthState.HEALTHY;

        if (hasHealthy) {
            return HealthState.HEALTHY;
        }

        return HealthState.UNKNOWN;
    }

    private void requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required for health monitoring");
        }
    }
}
