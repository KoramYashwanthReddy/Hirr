package com.hyrrapp.modules.billing.observability.alert;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Enterprise Alerting Engine for Billing & Subscription Infrastructure (Module 59).
 * Evaluates real-time anomaly conditions, suppresses alert storms through deduplication windows,
 * and maintains active alert state for operational dashboards.
 *
 * Guarantees that alert evaluation or delivery failures NEVER propagate exceptions
 * or roll back commercial database transactions.
 */
@Slf4j
@Service
public class BillingAlertService {

    private static final long COOLDOWN_SECONDS = 300; // 5-minute deduplication window

    // Thread-safe active alerts map: alertName -> BillingAlertEvent
    private final Map<String, BillingAlertEvent> activeAlerts = new ConcurrentHashMap<>();

    // Historical alert record buffer (bounded to last 100 alerts)
    private final List<BillingAlertEvent> alertHistory = new CopyOnWriteArrayList<>();

    // Last trigger timestamp map for cooldown: alertName -> LocalDateTime
    private final Map<String, LocalDateTime> lastTriggerTimes = new ConcurrentHashMap<>();

    /**
     * Triggers an alert if not currently in cooldown.
     * Guaranteed fail-safe: never throws exceptions.
     */
    public Optional<BillingAlertEvent> triggerAlert(
            String alertName,
            BillingAlertSeverity severity,
            String subsystem,
            String summary,
            String description,
            String triggerCondition,
            String currentValue,
            String runbook
    ) {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime lastTrigger = lastTriggerTimes.get(alertName);

            // Deduplication check
            if (lastTrigger != null && lastTrigger.plusSeconds(COOLDOWN_SECONDS).isAfter(now)) {
                log.debug("Alert '{}' suppressed due to active deduplication window (last triggered: {})",
                        alertName, lastTrigger);
                return Optional.empty();
            }

            BillingAlertEvent alert = BillingAlertEvent.builder()
                    .alertId("alert_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                    .alertName(alertName)
                    .severity(severity)
                    .subsystem(subsystem)
                    .summary(summary)
                    .description(description)
                    .triggerCondition(triggerCondition)
                    .currentValue(currentValue)
                    .runbook(runbook)
                    .triggeredAt(now)
                    .resolved(false)
                    .build();

            activeAlerts.put(alertName, alert);
            lastTriggerTimes.put(alertName, now);
            addHistory(alert);

            log.warn("[BILLING_ALERT_{}] Alert: {} | Summary: {} | Value: {} | Runbook: {}",
                    severity, alertName, summary, currentValue, runbook);

            return Optional.of(alert);

        } catch (Exception ex) {
            log.error("Fail-safe: Error triggering billing alert '{}': {}", alertName, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Resolves an active alert and records recovery.
     */
    public Optional<BillingAlertEvent> resolveAlert(String alertName, String resolutionMessage) {
        try {
            BillingAlertEvent active = activeAlerts.remove(alertName);
            if (active != null) {
                active.setResolved(true);
                active.setResolvedAt(LocalDateTime.now());
                active.setDescription(active.getDescription() + " | Resolved: " + resolutionMessage);

                log.info("[BILLING_ALERT_RESOLVED] Alert: {} | Recovery: {}", alertName, resolutionMessage);
                return Optional.of(active);
            }
            return Optional.empty();
        } catch (Exception ex) {
            log.error("Fail-safe: Error resolving billing alert '{}': {}", alertName, ex.getMessage());
            return Optional.empty();
        }
    }

    // =========================================================================
    // Operational Condition Evaluators
    // =========================================================================

    public void evaluatePaymentFailureRate(long failures, long attempts) {
        if (attempts >= 10) {
            double failureRate = ((double) failures / attempts) * 100.0;
            if (failureRate > 40.0) {
                triggerAlert(
                        "PaymentFailureRateCritical",
                        BillingAlertSeverity.CRITICAL,
                        "payment",
                        "High commercial payment failure rate (>40%)",
                        String.format("Payment failure rate is %.2f%% (%d failures out of %d attempts)", failureRate, failures, attempts),
                        "failure_rate > 40%",
                        String.format("%.2f%%", failureRate),
                        "Check payment gateway status, network partitions, or widespread bank issuer declines"
                );
            } else if (failureRate > 20.0) {
                triggerAlert(
                        "PaymentFailureRateElevated",
                        BillingAlertSeverity.WARNING,
                        "payment",
                        "Elevated payment failure rate (>20%)",
                        String.format("Payment failure rate is %.2f%%", failureRate),
                        "failure_rate > 20%",
                        String.format("%.2f%%", failureRate),
                        "Monitor gateway latency and error categories"
                );
            } else {
                resolveAlert("PaymentFailureRateCritical", "Payment failure rate normalized below threshold");
                resolveAlert("PaymentFailureRateElevated", "Payment failure rate normalized below threshold");
            }
        }
    }

    public void evaluateWebhookBacklog(long queueDepth, long oldestPendingAgeSeconds) {
        if (queueDepth > 500 || oldestPendingAgeSeconds > 900) {
            triggerAlert(
                    "WebhookProcessingBacklogCritical",
                    BillingAlertSeverity.CRITICAL,
                    "webhook",
                    "Webhook processing queue severely delayed",
                    String.format("Queue depth is %d events; oldest pending event is %d seconds old", queueDepth, oldestPendingAgeSeconds),
                    "queue_depth > 500 OR oldest_age > 900s",
                    String.format("depth=%d, oldest=%ds", queueDepth, oldestPendingAgeSeconds),
                    "Inspect WebhookEventProcessingService workers, worker thread saturation, or database lock contention"
            );
        } else if (queueDepth > 100) {
            triggerAlert(
                    "WebhookProcessingBacklogWarning",
                    BillingAlertSeverity.WARNING,
                    "webhook",
                    "Webhook queue backlog accumulating",
                    String.format("Queue depth is %d events", queueDepth),
                    "queue_depth > 100",
                    String.format("depth=%d", queueDepth),
                    "Review webhook throughput and background retry schedules"
            );
        } else {
            resolveAlert("WebhookProcessingBacklogCritical", "Webhook backlog cleared");
            resolveAlert("WebhookProcessingBacklogWarning", "Webhook backlog cleared");
        }
    }

    public void evaluateVerificationFailureSurge(long verificationFailures) {
        if (verificationFailures >= 5) {
            triggerAlert(
                    "PaymentVerificationFailureSpike",
                    BillingAlertSeverity.CRITICAL,
                    "security",
                    "Spike in payment cryptographic verification failures",
                    String.format("Detected %d cryptographic signature verification failures", verificationFailures),
                    "verification_failures >= 5",
                    String.valueOf(verificationFailures),
                    "Investigate possible tampering, credential rotation desynchronization, or replay attacks"
            );
        } else {
            resolveAlert("PaymentVerificationFailureSpike", "Verification failures normalized");
        }
    }

    public void evaluateRenewalFailureRate(long failedRenewals, long totalRenewals) {
        if (totalRenewals >= 5) {
            double rate = ((double) failedRenewals / totalRenewals) * 100.0;
            if (rate > 30.0) {
                triggerAlert(
                        "SubscriptionRenewalFailureSurge",
                        BillingAlertSeverity.HIGH,
                        "renewal",
                        "Elevated subscription recurring renewal failure rate",
                        String.format("Renewal failure rate is %.2f%% (%d of %d failed)", rate, failedRenewals, totalRenewals),
                        "renewal_failure_rate > 30%",
                        String.format("%.2f%%", rate),
                        "Check automated card charging, customer card expirations, or gateway recurring billing API"
                );
            } else {
                resolveAlert("SubscriptionRenewalFailureSurge", "Renewal failure rate normalized");
            }
        }
    }

    public List<BillingAlertEvent> getActiveAlerts() {
        return new ArrayList<>(activeAlerts.values());
    }

    public List<BillingAlertEvent> getAlertHistory() {
        return new ArrayList<>(alertHistory);
    }

    public void clearAlertsForTesting() {
        activeAlerts.clear();
        alertHistory.clear();
        lastTriggerTimes.clear();
    }

    private void addHistory(BillingAlertEvent event) {
        if (alertHistory.size() >= 100) {
            alertHistory.remove(0);
        }
        alertHistory.add(event);
    }
}
