package com.hyrrapp.modules.integration.alerts.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.integration.alerts.dto.AlertEvaluationResultDto;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertEvaluationService;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationAlertEvaluationServiceImpl implements IntegrationAlertEvaluationService {

    private final IntegrationAlertRuleRepository ruleRepository;
    private final IntegrationAlertIncidentRepository incidentRepository;
    private final IntegrationAlertNotificationDispatcher notificationDispatcher;
    private final IntegrationInstanceRepository instanceRepository;
    private final WebhookConfigRepository webhookConfigRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final WebhookDeadLetterRepository webhookDeadLetterRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final OutboxEventRepository outboxEventRepository;

    @PostConstruct
    public void initDefaultRulesIfEmpty() {
        try {
            if (ruleRepository.count() == 0) {
                log.info("Seeding default integration alert rules for operational monitoring...");
                List<IntegrationAlertRule> defaultRules = List.of(
                        IntegrationAlertRule.builder()
                                .ruleName("Integration Instance Health Degradation")
                                .conditionType(AlertConditionType.INTEGRATION_HEALTH_DEGRADED)
                                .severity(AlertSeverity.CRITICAL)
                                .thresholdValue(0.0)
                                .windowMinutes(60)
                                .cooldownMinutes(15)
                                .notificationChannel(NotificationChannel.IN_APP)
                                .enabled(true)
                                .build(),
                        IntegrationAlertRule.builder()
                                .ruleName("Webhook Delivery Failure Spike")
                                .conditionType(AlertConditionType.WEBHOOK_DELIVERY_FAILURE_RATE)
                                .severity(AlertSeverity.ERROR)
                                .thresholdValue(20.0)
                                .windowMinutes(60)
                                .cooldownMinutes(15)
                                .notificationChannel(NotificationChannel.IN_APP)
                                .enabled(true)
                                .build(),
                        IntegrationAlertRule.builder()
                                .ruleName("Webhook Dead-Letter Backlog")
                                .conditionType(AlertConditionType.WEBHOOK_DEAD_LETTER_THRESHOLD)
                                .severity(AlertSeverity.WARNING)
                                .thresholdValue(1.0)
                                .windowMinutes(60)
                                .cooldownMinutes(15)
                                .notificationChannel(NotificationChannel.IN_APP)
                                .enabled(true)
                                .build(),
                        IntegrationAlertRule.builder()
                                .ruleName("Workflow Automation Failure Rate")
                                .conditionType(AlertConditionType.WORKFLOW_FAILURE_RATE)
                                .severity(AlertSeverity.ERROR)
                                .thresholdValue(25.0)
                                .windowMinutes(60)
                                .cooldownMinutes(15)
                                .notificationChannel(NotificationChannel.IN_APP)
                                .enabled(true)
                                .build(),
                        IntegrationAlertRule.builder()
                                .ruleName("Transactional Outbox Backlog")
                                .conditionType(AlertConditionType.EVENT_BUS_BACKLOG)
                                .severity(AlertSeverity.WARNING)
                                .thresholdValue(10.0)
                                .windowMinutes(60)
                                .cooldownMinutes(15)
                                .notificationChannel(NotificationChannel.IN_APP)
                                .enabled(true)
                                .build()
                );
                ruleRepository.saveAll(defaultRules);
            }
        } catch (Exception e) {
            log.warn("Could not seed default alert rules: {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public AlertEvaluationResultDto evaluateAll() {
        List<IntegrationAlertRule> enabledRules = ruleRepository.findByEnabledTrue();
        return evaluateRules(enabledRules);
    }

    @Override
    @Transactional
    public AlertEvaluationResultDto evaluateForUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return AlertEvaluationResultDto.builder().build();
        }
        List<IntegrationAlertRule> userRules = ruleRepository.findAccessibleRules(principal.getId()).stream()
                .filter(IntegrationAlertRule::getEnabled)
                .toList();
        return evaluateRules(userRules);
    }

    private AlertEvaluationResultDto evaluateRules(List<IntegrationAlertRule> rules) {
        int evaluatedCount = 0;
        int newIncidents = 0;
        int updatedIncidents = 0;
        int resolvedIncidents = 0;
        int notificationsDispatched = 0;

        LocalDateTime now = LocalDateTime.now();

        for (IntegrationAlertRule rule : rules) {
            evaluatedCount++;
            try {
                List<DetectedSignal> signals = evaluateRuleSignals(rule, now);
                Set<String> detectedFingerprints = new HashSet<>();

                for (DetectedSignal signal : signals) {
                    detectedFingerprints.add(signal.fingerprint);

                    Optional<IntegrationAlertIncident> existingOpt = incidentRepository.findByFingerprintAndStatusIn(
                            signal.fingerprint, List.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED)
                    );

                    if (existingOpt.isPresent()) {
                        IntegrationAlertIncident inc = existingOpt.get();
                        inc.setOccurrenceCount(inc.getOccurrenceCount() + 1);
                        inc.setLastDetectedAt(now);
                        inc.setCurrentValue(signal.currentValue);
                        inc.setSummary(signal.summary);
                        incidentRepository.save(inc);
                        updatedIncidents++;

                        notificationDispatcher.dispatch(inc, rule);
                        notificationsDispatched++;
                    } else {
                        IntegrationAlertIncident fresh = IntegrationAlertIncident.builder()
                                .ruleId(rule.getId())
                                .userId(rule.getUserId() != null ? rule.getUserId() : signal.userId)
                                .fingerprint(signal.fingerprint)
                                .componentType(signal.componentType)
                                .componentId(signal.componentId)
                                .componentName(signal.componentName)
                                .conditionType(rule.getConditionType())
                                .severity(rule.getSeverity())
                                .status(AlertStatus.ACTIVE)
                                .title(signal.title)
                                .summary(signal.summary)
                                .currentValue(signal.currentValue)
                                .thresholdValue(rule.getThresholdValue())
                                .occurrenceCount(1)
                                .firstDetectedAt(now)
                                .lastDetectedAt(now)
                                .build();

                        IntegrationAlertIncident saved = incidentRepository.save(fresh);
                        newIncidents++;

                        notificationDispatcher.dispatch(saved, rule);
                        notificationsDispatched++;
                    }
                }

                // Auto-resolve incidents for this rule that are no longer detecting failures
                List<IntegrationAlertIncident> activeRuleIncidents = incidentRepository.findAccessibleActive(
                        rule.getUserId(), List.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED)
                ).stream()
                        .filter(i -> Objects.equals(i.getRuleId(), rule.getId()))
                        .toList();

                for (IntegrationAlertIncident inc : activeRuleIncidents) {
                    if (!detectedFingerprints.contains(inc.getFingerprint())) {
                        inc.setStatus(AlertStatus.RESOLVED);
                        inc.setResolvedAt(now);
                        inc.setResolvedBy("SYSTEM_AUTO_RESOLVER");
                        inc.setResolutionNotes("Condition returned below threshold during scheduled evaluation.");
                        incidentRepository.save(inc);
                        resolvedIncidents++;
                    }
                }
            } catch (Exception e) {
                log.error("Error evaluating alert rule '{}' (ID: {}): {}", rule.getRuleName(), rule.getId(), e.getMessage(), e);
            }
        }

        return AlertEvaluationResultDto.builder()
                .evaluatedRulesCount(evaluatedCount)
                .newIncidentsCount(newIncidents)
                .updatedIncidentsCount(updatedIncidents)
                .resolvedIncidentsCount(resolvedIncidents)
                .notificationsDispatchedCount(notificationsDispatched)
                .build();
    }

    private List<DetectedSignal> evaluateRuleSignals(IntegrationAlertRule rule, LocalDateTime now) {
        LocalDateTime windowStart = now.minusMinutes(rule.getWindowMinutes() != null ? rule.getWindowMinutes() : 60);

        return switch (rule.getConditionType()) {
            case INTEGRATION_HEALTH_DEGRADED -> evaluateHealthDegraded(rule);
            case WEBHOOK_DELIVERY_FAILURE_RATE -> evaluateWebhookFailures(rule, windowStart);
            case WEBHOOK_DEAD_LETTER_THRESHOLD -> evaluateDeadLetterBacklog(rule);
            case WORKFLOW_FAILURE_RATE -> evaluateWorkflowFailures(rule, windowStart);
            case EVENT_BUS_BACKLOG -> evaluateEventBusBacklog(rule);
            case INTEGRATION_FAILURE_SPIKE -> evaluateFailureSpike(rule, windowStart);
            case OAUTH_TOKEN_EXPIRING -> evaluateOAuthExpiring(rule);
        };
    }

    private List<DetectedSignal> evaluateHealthDegraded(IntegrationAlertRule rule) {
        List<DetectedSignal> signals = new ArrayList<>();
        List<IntegrationInstance> instances;

        if (rule.getUserId() != null) {
            instances = instanceRepository.findByUserId(rule.getUserId());
        } else {
            instances = instanceRepository.findAll();
        }

        for (IntegrationInstance inst : instances) {
            IntegrationHealthStatus health = inst.getHealthStatus();
            if (health == IntegrationHealthStatus.DEGRADED || health == IntegrationHealthStatus.UNHEALTHY) {
                String fp = "RULE-" + rule.getId() + ":INSTANCE:" + inst.getId();
                signals.add(new DetectedSignal(
                        fp,
                        "INSTANCE",
                        inst.getId(),
                        inst.getProviderId(),
                        inst.getUserId(),
                        "Integration degraded: " + inst.getProviderId(),
                        "Instance ID " + inst.getId() + " is currently in health state: " + health + (inst.getLastErrorSummary() != null ? " (" + inst.getLastErrorSummary() + ")" : ""),
                        1.0
                ));
            }
        }
        return signals;
    }

    private List<DetectedSignal> evaluateWebhookFailures(IntegrationAlertRule rule, LocalDateTime windowStart) {
        List<DetectedSignal> signals = new ArrayList<>();
        List<WebhookConfig> configs;

        if (rule.getUserId() != null) {
            configs = webhookConfigRepository.findByOwnerUserId(rule.getUserId());
        } else {
            configs = webhookConfigRepository.findAll();
        }

        for (WebhookConfig cfg : configs) {
            List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEndpointIdAndCreatedAtAfter(cfg.getId(), windowStart);
            if (!deliveries.isEmpty()) {
                long total = deliveries.size();
                long failed = deliveries.stream()
                        .filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED || d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED)
                        .count();
                double failureRate = (failed * 100.0) / total;

                if (failureRate >= rule.getThresholdValue() && failed > 0) {
                    String fp = "RULE-" + rule.getId() + ":WEBHOOK:" + cfg.getId();
                    String endpointName = cfg.getName() != null ? cfg.getName() : cfg.getUrl();
                    signals.add(new DetectedSignal(
                            fp,
                            "WEBHOOK",
                            cfg.getId(),
                            endpointName,
                            cfg.getOwnerUserId(),
                            "Webhook failure rate spike on " + endpointName,
                            String.format("Failure rate is %.1f%% (%d of %d deliveries failed) over the last %d minutes (threshold: %.1f%%).",
                                    failureRate, failed, total, rule.getWindowMinutes(), rule.getThresholdValue()),
                            failureRate
                    ));
                }
            }
        }
        return signals;
    }

    private List<DetectedSignal> evaluateDeadLetterBacklog(IntegrationAlertRule rule) {
        List<DetectedSignal> signals = new ArrayList<>();
        long count;

        if (rule.getUserId() != null) {
            count = webhookDeadLetterRepository.countByOwnerUserId(rule.getUserId());
        } else {
            count = webhookDeadLetterRepository.count();
        }

        if (count >= rule.getThresholdValue() && count > 0) {
            String fp = "RULE-" + rule.getId() + ":WEBHOOK_DLQ:" + (rule.getUserId() != null ? rule.getUserId() : 0);
            signals.add(new DetectedSignal(
                    fp,
                    "WEBHOOK",
                    rule.getUserId(),
                    "Dead-Letter Queue",
                    rule.getUserId(),
                    "Webhook dead-letter queue exceeded threshold",
                    String.format("%d events currently unrecovered in the dead-letter queue (threshold: %.0f).", count, rule.getThresholdValue()),
                    (double) count
            ));
        }
        return signals;
    }

    private List<DetectedSignal> evaluateWorkflowFailures(IntegrationAlertRule rule, LocalDateTime windowStart) {
        List<DetectedSignal> signals = new ArrayList<>();
        List<AutomationExecution> executions;

        if (rule.getUserId() != null) {
            executions = automationExecutionRepository.findByUserIdAndCreatedAtBetween(rule.getUserId(), windowStart, LocalDateTime.now());
        } else {
            executions = automationExecutionRepository.findAll();
        }

        if (!executions.isEmpty()) {
            long total = executions.size();
            long failed = executions.stream()
                    .filter(e -> e.getStatus() == ExecutionStatus.FAILED)
                    .count();
            double failureRate = (failed * 100.0) / total;

            if (failureRate >= rule.getThresholdValue() && failed > 0) {
                String fp = "RULE-" + rule.getId() + ":WORKFLOW:" + (rule.getUserId() != null ? rule.getUserId() : 0);
                signals.add(new DetectedSignal(
                        fp,
                        "WORKFLOW",
                        rule.getUserId(),
                        "Workflow Engine",
                        rule.getUserId(),
                        "Workflow automation execution failure spike",
                        String.format("Workflow failure rate is %.1f%% (%d of %d failed) over the last %d minutes (threshold: %.1f%%).",
                                failureRate, failed, total, rule.getWindowMinutes(), rule.getThresholdValue()),
                        failureRate
                ));
            }
        }
        return signals;
    }

    private List<DetectedSignal> evaluateEventBusBacklog(IntegrationAlertRule rule) {
        List<DetectedSignal> signals = new ArrayList<>();
        long pending = 0;
        long failed = 0;

        if (rule.getUserId() != null) {
            pending = outboxEventRepository.countByUserIdAndStatus(rule.getUserId(), OutboxStatus.PENDING);
            failed = outboxEventRepository.countByUserIdAndStatus(rule.getUserId(), OutboxStatus.FAILED);
        } else {
            pending = outboxEventRepository.findByStatusOrderByCreatedAtDesc(OutboxStatus.PENDING, Pageable.unpaged()).getTotalElements();
            failed = outboxEventRepository.findByStatusOrderByCreatedAtDesc(OutboxStatus.FAILED, Pageable.unpaged()).getTotalElements();
        }

        long backlog = pending + failed;
        if (backlog >= rule.getThresholdValue() && backlog > 0) {
            String fp = "RULE-" + rule.getId() + ":EVENT_BUS:" + (rule.getUserId() != null ? rule.getUserId() : 0);
            signals.add(new DetectedSignal(
                    fp,
                    "EVENT_BUS",
                    rule.getUserId(),
                    "Transactional Outbox",
                    rule.getUserId(),
                    "Event bus outbox backlog accumulated",
                    String.format("Outbox event backlog is %d (%d pending, %d failed) exceeding threshold of %.0f.", backlog, pending, failed, rule.getThresholdValue()),
                    (double) backlog
            ));
        }
        return signals;
    }

    private List<DetectedSignal> evaluateFailureSpike(IntegrationAlertRule rule, LocalDateTime windowStart) {
        List<DetectedSignal> signals = new ArrayList<>();
        long failedWebhooks = webhookDeliveryRepository.findAll().stream()
                .filter(d -> d.getCreatedAt() != null && d.getCreatedAt().isAfter(windowStart))
                .filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED || d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED)
                .count();

        if (failedWebhooks >= rule.getThresholdValue() && failedWebhooks > 0) {
            String fp = "RULE-" + rule.getId() + ":FAILURE_SPIKE:" + (rule.getUserId() != null ? rule.getUserId() : 0);
            signals.add(new DetectedSignal(
                    fp,
                    "INTEGRATION",
                    rule.getUserId(),
                    "Integration Operations",
                    rule.getUserId(),
                    "High integration operation failure volume detected",
                    String.format("%d operation failures detected across integrations in the past %d minutes.", failedWebhooks, rule.getWindowMinutes()),
                    (double) failedWebhooks
            ));
        }
        return signals;
    }

    private List<DetectedSignal> evaluateOAuthExpiring(IntegrationAlertRule rule) {
        List<DetectedSignal> signals = new ArrayList<>();
        List<IntegrationInstance> instances = rule.getUserId() != null
                ? instanceRepository.findByUserId(rule.getUserId())
                : instanceRepository.findAll();

        for (IntegrationInstance inst : instances) {
            if (inst.getDecommissionedAt() != null) continue;
            if (inst.getLastValidationStatus() != null && "FAILED".equalsIgnoreCase(inst.getLastValidationStatus())) {
                String fp = "RULE-" + rule.getId() + ":OAUTH:" + inst.getId();
                signals.add(new DetectedSignal(
                        fp,
                        "OAUTH",
                        inst.getId(),
                        inst.getProviderId(),
                        inst.getUserId(),
                        "OAuth credentials invalid or validation failed for " + inst.getProviderId(),
                        "Credential validation failed for instance ID " + inst.getId() + (inst.getLastErrorSummary() != null ? ": " + inst.getLastErrorSummary() : ""),
                        1.0
                ));
            }
        }
        return signals;
    }

    private record DetectedSignal(
            String fingerprint,
            String componentType,
            Long componentId,
            String componentName,
            Long userId,
            String title,
            String summary,
            Double currentValue
    ) {}
}
