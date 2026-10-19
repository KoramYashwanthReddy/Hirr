package com.hyrrapp.modules.billing.module59;

import com.hyrrapp.modules.billing.observability.alert.BillingAlertEvent;
import com.hyrrapp.modules.billing.observability.alert.BillingAlertService;
import com.hyrrapp.modules.billing.observability.alert.BillingAlertSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 59 — Test Suite 4: Production Alert Engine, Deduplication & Anomaly Recovery
 */
@DisplayName("Module 59 — Production Alert Engine, Deduplication & Anomaly Recovery")
class BillingAlertsAndRecoveryTestSuiteTest {

    private BillingAlertService alertService;

    @BeforeEach
    void setUp() {
        alertService = new BillingAlertService();
        alertService.clearAlertsForTesting();
    }

    @Nested
    @DisplayName("Alert Triggering & Deduplication Windows")
    class AlertTriggeringTests {

        @Test
        @DisplayName("Triggers alert and populates active alerts and history")
        void testTriggerAlert() {
            Optional<BillingAlertEvent> alertOpt = alertService.triggerAlert(
                    "TestCriticalAlert",
                    BillingAlertSeverity.CRITICAL,
                    "payment",
                    "Payment system critical",
                    "Database lock contention observed",
                    "latency > 5000ms",
                    "5400ms",
                    "Check pg_stat_activity"
            );

            assertTrue(alertOpt.isPresent());
            BillingAlertEvent alert = alertOpt.get();
            assertNotNull(alert.getAlertId());
            assertEquals("TestCriticalAlert", alert.getAlertName());
            assertEquals(BillingAlertSeverity.CRITICAL, alert.getSeverity());
            assertFalse(alert.isResolved());
            assertNotNull(alert.getTriggeredAt());

            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals(1, alertService.getAlertHistory().size());
        }

        @Test
        @DisplayName("Suppresses duplicate alert triggers within 5-minute cooldown window")
        void testAlertDeduplicationSuppression() {
            Optional<BillingAlertEvent> first = alertService.triggerAlert(
                    "DuplicateAlert",
                    BillingAlertSeverity.WARNING,
                    "webhook",
                    "Lag detected",
                    "Queue delay",
                    "lag > 60s",
                    "65s",
                    "Scale workers"
            );
            assertTrue(first.isPresent());

            // Immediate second trigger with same alert name must be suppressed
            Optional<BillingAlertEvent> second = alertService.triggerAlert(
                    "DuplicateAlert",
                    BillingAlertSeverity.WARNING,
                    "webhook",
                    "Lag detected again",
                    "Queue delay",
                    "lag > 60s",
                    "70s",
                    "Scale workers"
            );
            assertTrue(second.isEmpty(), "Second trigger must be suppressed by cooldown");

            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals(1, alertService.getAlertHistory().size());
        }

        @Test
        @DisplayName("Resolves active alert, marks recovery timestamp, and moves to resolved state")
        void testResolveAlert() {
            alertService.triggerAlert(
                    "ResolvableAlert",
                    BillingAlertSeverity.HIGH,
                    "renewal",
                    "Renewal stalled",
                    "Worker timeout",
                    "stalled > 1",
                    "1",
                    "Restart worker"
            );
            assertEquals(1, alertService.getActiveAlerts().size());

            Optional<BillingAlertEvent> resolvedOpt = alertService.resolveAlert(
                    "ResolvableAlert", "Worker restarted and backlog cleared");

            assertTrue(resolvedOpt.isPresent());
            BillingAlertEvent resolved = resolvedOpt.get();
            assertTrue(resolved.isResolved());
            assertNotNull(resolved.getResolvedAt());
            assertTrue(resolved.getDescription().contains("Worker restarted"));

            assertEquals(0, alertService.getActiveAlerts().size(), "Active alerts must be empty after resolution");
            assertEquals(1, alertService.getAlertHistory().size(), "History must preserve resolved alert record");
        }
    }

    @Nested
    @DisplayName("Automated Condition Evaluators")
    class EvaluatorTests {

        @Test
        @DisplayName("Evaluates payment failure rate: triggers CRITICAL (>40%) and WARNING (>20%)")
        void testEvaluatePaymentFailureRate() {
            // Under minimum attempts (<10), no alert
            alertService.evaluatePaymentFailureRate(4, 8);
            assertEquals(0, alertService.getActiveAlerts().size());

            // > 40% failure rate triggers CRITICAL
            alertService.evaluatePaymentFailureRate(5, 10);
            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals("PaymentFailureRateCritical", alertService.getActiveAlerts().get(0).getAlertName());
            assertEquals(BillingAlertSeverity.CRITICAL, alertService.getActiveAlerts().get(0).getSeverity());

            // Recovery: normalized failure rate resolves alert
            alertService.evaluatePaymentFailureRate(1, 10);
            assertEquals(0, alertService.getActiveAlerts().size());
        }

        @Test
        @DisplayName("Evaluates webhook backlog: triggers CRITICAL when depth > 500 or oldest age > 900s")
        void testEvaluateWebhookBacklog() {
            // Depth 600 triggers CRITICAL
            alertService.evaluateWebhookBacklog(600, 100);
            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals("WebhookProcessingBacklogCritical", alertService.getActiveAlerts().get(0).getAlertName());

            // Recovery: queue depth cleared resolves alert
            alertService.evaluateWebhookBacklog(10, 50);
            assertEquals(0, alertService.getActiveAlerts().size());
        }

        @Test
        @DisplayName("Evaluates verification failure surge: triggers CRITICAL on >= 5 signature failures")
        void testEvaluateVerificationFailureSurge() {
            alertService.evaluateVerificationFailureSurge(6);
            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals("PaymentVerificationFailureSpike", alertService.getActiveAlerts().get(0).getAlertName());
            assertEquals(BillingAlertSeverity.CRITICAL, alertService.getActiveAlerts().get(0).getSeverity());

            // Normalization
            alertService.evaluateVerificationFailureSurge(1);
            assertEquals(0, alertService.getActiveAlerts().size());
        }

        @Test
        @DisplayName("Evaluates renewal failure rate: triggers HIGH when failure rate > 30% with >= 5 renewals")
        void testEvaluateRenewalFailureRate() {
            alertService.evaluateRenewalFailureRate(4, 10); // 40% failure rate
            assertEquals(1, alertService.getActiveAlerts().size());
            assertEquals("SubscriptionRenewalFailureSurge", alertService.getActiveAlerts().get(0).getAlertName());
            assertEquals(BillingAlertSeverity.HIGH, alertService.getActiveAlerts().get(0).getSeverity());

            // Normalization
            alertService.evaluateRenewalFailureRate(1, 10); // 10%
            assertEquals(0, alertService.getActiveAlerts().size());
        }
    }

    @Nested
    @DisplayName("Fail-Safe Invariants")
    class FailSafeTests {

        @Test
        @DisplayName("Guarantees fail-safe execution without throwing exceptions on null or invalid parameters")
        void testFailSafeResilience() {
            assertDoesNotThrow(() -> {
                alertService.triggerAlert(null, null, null, null, null, null, null, null);
                alertService.resolveAlert(null, null);
                alertService.evaluatePaymentFailureRate(-1, -1);
                alertService.evaluateWebhookBacklog(-1, -1);
                alertService.evaluateVerificationFailureSurge(-1);
                alertService.evaluateRenewalFailureRate(-1, -1);
            });
        }
    }
}
