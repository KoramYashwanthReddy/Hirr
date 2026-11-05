package com.hyrrapp.common.observability.alert;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AlertEvaluationEngine {

    private final Map<String, AlertRule> registeredRules = new ConcurrentHashMap<>();
    private final Map<String, AlertEvent> activeAlerts = new ConcurrentHashMap<>();
    private final List<AlertEvent> alertHistory = Collections.synchronizedList(new ArrayList<>());

    public AlertEvaluationEngine() {
        seedStandardAlertRules();
    }

    private void seedStandardAlertRules() {
        registerRule(AlertRule.builder()
                .ruleName("HirrAppSloBudgetFastBurn")
                .category(AlertCategory.AVAILABILITY)
                .severity(AlertSeverity.SEV_1_CRITICAL)
                .metricName("hyrrapp_slo_error_budget_burn_rate")
                .operator(">")
                .threshold(14.4)
                .evaluationWindowSeconds(120)
                .summary("Fast error budget burn on HirrApp critical user journeys (14.4x burn rate)")
                .description("HirrApp is burning >2% of its monthly 30-day error budget in a single hour.")
                .runbookUrl("docs/observability/incident-response-runbook.md#runbook-1-elevated-api-error-rate--slo-burn")
                .build());

        registerRule(AlertRule.builder()
                .ruleName("HirrAppDatabasePoolSaturation")
                .category(AlertCategory.INFRASTRUCTURE)
                .severity(AlertSeverity.SEV_1_CRITICAL)
                .metricName("hyrrapp_db_pool_utilization_percent")
                .operator(">")
                .threshold(85.0)
                .evaluationWindowSeconds(120)
                .summary("HikariCP database connection pool utilization > 85%")
                .description("Database connection pool is nearing exhaustion. Pending threads will queue.")
                .runbookUrl("docs/observability/incident-response-runbook.md#runbook-2-database-connectivity--connection-pool-saturation")
                .build());

        registerRule(AlertRule.builder()
                .ruleName("HirrAppP95LatencyDegraded")
                .category(AlertCategory.LATENCY)
                .severity(AlertSeverity.SEV_2_MAJOR)
                .metricName("hyrrapp_http_p95_latency_ms")
                .operator(">")
                .threshold(500.0)
                .evaluationWindowSeconds(300)
                .summary("P95 HTTP latency exceeds 500ms")
                .description("Overall 95th percentile request latency has exceeded 500ms for > 5 minutes.")
                .runbookUrl("docs/observability/incident-response-runbook.md#runbook-3-high-request-latency--downstream-bottlenecks")
                .build());

        registerRule(AlertRule.builder()
                .ruleName("BillingRedisFallbackDegraded")
                .category(AlertCategory.DEPENDENCY)
                .severity(AlertSeverity.SEV_3_MODERATE)
                .metricName("hirr_billing_redis_fallback_active")
                .operator(">")
                .threshold(0.0)
                .evaluationWindowSeconds(180)
                .summary("Redis unavailable; local in-memory fallback limiter active")
                .description("Redis connection degraded; fallback limiter operating in bounded local memory.")
                .runbookUrl("docs/observability/incident-response-runbook.md#runbook-4-redis-connectivity-failure--cache-fallback")
                .build());
    }

    public void registerRule(AlertRule rule) {
        registeredRules.put(rule.getRuleName(), rule);
        log.info("Registered alert rule: [{}] ({}, threshold={})", rule.getRuleName(), rule.getSeverity(), rule.getThreshold());
    }

    public List<AlertRule> getRegisteredRules() {
        return new ArrayList<>(registeredRules.values());
    }

    public Optional<AlertEvent> evaluateMetric(String metricName, double value) {
        for (AlertRule rule : registeredRules.values()) {
            if (rule.getMetricName().equalsIgnoreCase(metricName)) {
                boolean isBreached = false;
                if (">".equals(rule.getOperator())) {
                    isBreached = value > rule.getThreshold();
                } else if ("<".equals(rule.getOperator())) {
                    isBreached = value < rule.getThreshold();
                } else if ("==".equals(rule.getOperator())) {
                    isBreached = Math.abs(value - rule.getThreshold()) < 0.0001;
                }

                String ruleName = rule.getRuleName();
                if (isBreached) {
                    if (!activeAlerts.containsKey(ruleName)) {
                        String alertId = "ALT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                        AlertEvent event = AlertEvent.builder()
                                .alertId(alertId)
                                .ruleName(ruleName)
                                .category(rule.getCategory())
                                .severity(rule.getSeverity())
                                .currentMetricValue(value)
                                .threshold(rule.getThreshold())
                                .status("FIRING")
                                .triggeredAt(Instant.now())
                                .build();
                        event.getAnnotations().put("summary", rule.getSummary());
                        event.getAnnotations().put("description", rule.getDescription());
                        event.getAnnotations().put("runbook", rule.getRunbookUrl());

                        activeAlerts.put(ruleName, event);
                        alertHistory.add(event);
                        log.warn("[ALERT-FIRING] {} (Severity: {}, Value: {}, Threshold: {})",
                                ruleName, rule.getSeverity(), value, rule.getThreshold());
                        return Optional.of(event);
                    }
                } else {
                    if (activeAlerts.containsKey(ruleName)) {
                        AlertEvent firing = activeAlerts.remove(ruleName);
                        firing.setStatus("RESOLVED");
                        firing.setResolvedAt(Instant.now());
                        log.info("[ALERT-RESOLVED] {} (Value: {}, Threshold: {})",
                                ruleName, value, rule.getThreshold());
                        return Optional.of(firing);
                    }
                }
            }
        }
        return Optional.empty();
    }

    public List<AlertEvent> getActiveAlerts() {
        return new ArrayList<>(activeAlerts.values());
    }

    public List<AlertEvent> getActiveAlertsBySeverity(AlertSeverity severity) {
        return activeAlerts.values().stream()
                .filter(a -> a.getSeverity() == severity)
                .collect(Collectors.toList());
    }

    public List<AlertEvent> getAlertHistory() {
        return new ArrayList<>(alertHistory);
    }
}
