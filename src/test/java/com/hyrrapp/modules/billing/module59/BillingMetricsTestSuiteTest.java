package com.hyrrapp.modules.billing.module59;

import com.hyrrapp.modules.billing.observability.metrics.BillingOperationalMetrics;
import com.hyrrapp.modules.billing.observability.metrics.BillingOperationalSummaryDto;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 59 — Test Suite 1: Billing Operational Metrics & Cardinality Verification
 */
@DisplayName("Module 59 — Billing Operational Metrics & Cardinality Verification")
class BillingMetricsTestSuiteTest {

    private MeterRegistry meterRegistry;
    private BillingOperationalMetrics metrics;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metrics = new BillingOperationalMetrics(meterRegistry);
    }

    @Nested
    @DisplayName("Payment Metrics Instrumentation")
    class PaymentMetricsTests {

        @Test
        @DisplayName("Records payment attempts and successes with bounded tags and duration")
        void testPaymentSuccessRecording() {
            metrics.recordPaymentAttempt("RAZORPAY", "NEW_SUBSCRIPTION");
            metrics.recordPaymentSuccess("RAZORPAY", "NEW_SUBSCRIPTION", Duration.ofMillis(250));

            Counter attemptCounter = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_ATTEMPTS)
                    .tag("provider", "RAZORPAY")
                    .tag("operation_type", "NEW_SUBSCRIPTION")
                    .counter();
            assertNotNull(attemptCounter, "Tagged attempt counter must exist");
            assertEquals(1.0, attemptCounter.count());

            Counter successCounter = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_SUCCESSES)
                    .tag("provider", "RAZORPAY")
                    .tag("operation_type", "NEW_SUBSCRIPTION")
                    .counter();
            assertNotNull(successCounter, "Tagged success counter must exist");
            assertEquals(1.0, successCounter.count());

            Timer timer = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_DURATION).timer();
            assertNotNull(timer, "Payment timer must be registered");
            assertEquals(1, timer.count());
            assertTrue(timer.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS) >= 240);
        }

        @Test
        @DisplayName("Records payment failure and distinguishes cryptographic verification failure")
        void testPaymentFailuresAndVerificationDistinction() {
            metrics.recordPaymentFailure("RAZORPAY", "CARD_DECLINED");
            metrics.recordPaymentVerificationFailure("RAZORPAY", "SIGNATURE_INVALID");
            metrics.recordPaymentUnknownOutcome("RAZORPAY");

            Counter failureCounter = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_FAILURES)
                    .tag("failure_category", "CARD_DECLINED")
                    .counter();
            assertNotNull(failureCounter);
            assertEquals(1.0, failureCounter.count());

            Counter verifCounter = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_VERIFICATION_FAILURES)
                    .tag("reason", "SIGNATURE_INVALID")
                    .counter();
            assertNotNull(verifCounter);
            assertEquals(1.0, verifCounter.count());

            Counter unknownCounter = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_UNKNOWN_OUTCOMES).counter();
            assertNotNull(unknownCounter);
            assertEquals(1.0, unknownCounter.count());
        }

        @Test
        @DisplayName("Guarantees low cardinality by sanitizing unexpected tags to UNKNOWN")
        void testLowCardinalityEnforcement() {
            // Unbounded or rogue inputs (e.g., client email or SQL error passed as tag)
            metrics.recordPaymentAttempt("UNKNOWN_GATEWAY_123", "ARBITRARY_ACTION_XYZ");
            metrics.recordPaymentFailure("RAZORPAY", "SOME_UNPARSED_DATABASE_EXCEPTION_MESSAGE_LEAK");

            Counter sanitizedAttempt = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_ATTEMPTS)
                    .tag("provider", "UNKNOWN")
                    .tag("operation_type", "UNKNOWN")
                    .counter();
            assertNotNull(sanitizedAttempt, "Unknown tag values must be mapped to bounded 'UNKNOWN'");
            assertEquals(1.0, sanitizedAttempt.count());

            Counter sanitizedFailure = meterRegistry.find(BillingOperationalMetrics.METRIC_PAYMENT_FAILURES)
                    .tag("failure_category", "UNKNOWN")
                    .counter();
            assertNotNull(sanitizedFailure);
            assertEquals(1.0, sanitizedFailure.count());
        }
    }

    @Nested
    @DisplayName("Webhook & Lifecycle Metrics")
    class WebhookAndLifecycleMetricsTests {

        @Test
        @DisplayName("Records webhook receipt, duplicate detection, processing duration, and retries")
        void testWebhookMetricsLifecycle() {
            metrics.recordWebhookReceived("RAZORPAY", "payment.captured");
            metrics.recordWebhookProcessed("RAZORPAY", "payment.captured", Duration.ofMillis(45));
            metrics.recordWebhookDuplicate("RAZORPAY");
            metrics.recordWebhookRetry("RAZORPAY");
            metrics.recordWebhookSignatureFailure("RAZORPAY");

            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_RECEIVED).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_PROCESSED).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_DUPLICATES).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_RETRIES).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_SIGNATURE_FAILURES).counter().count());

            Timer timer = meterRegistry.find(BillingOperationalMetrics.METRIC_WEBHOOK_DURATION).timer();
            assertNotNull(timer);
            assertEquals(1, timer.count());
        }

        @Test
        @DisplayName("Records subscription activations, cancellations, and renewals")
        void testSubscriptionLifecycleMetrics() {
            metrics.recordSubscriptionActivation("COMPANY");
            metrics.recordSubscriptionActivationFailure("UNVERIFIED_PAYMENT");
            metrics.recordSubscriptionRenewal("COMPLETED");
            metrics.recordSubscriptionCancellation("END_OF_PERIOD");
            metrics.recordSubscriptionExpiration("NATURAL");
            metrics.recordProrationDuration(Duration.ofMillis(12));

            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_SUB_ACTIVATIONS).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_SUB_ACTIVATION_FAILURES).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_SUB_RENEWALS).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_SUB_CANCELLATIONS).counter().count());
            assertEquals(1.0, meterRegistry.find(BillingOperationalMetrics.METRIC_SUB_EXPIRATIONS).counter().count());

            Timer prorationTimer = meterRegistry.find(BillingOperationalMetrics.METRIC_PRORATION_DURATION).timer();
            assertNotNull(prorationTimer);
            assertEquals(1, prorationTimer.count());
        }
    }

    @Nested
    @DisplayName("Gauges & Telemetry Summary Extraction")
    class GaugesAndSummaryTests {

        @Test
        @DisplayName("Updates gauges and computes accurate operational telemetry summary")
        void testOperationalSummaryGeneration() {
            metrics.recordPaymentAttempt("RAZORPAY", "NEW_SUBSCRIPTION");
            metrics.recordPaymentSuccess("RAZORPAY", "NEW_SUBSCRIPTION", Duration.ofMillis(150));
            metrics.recordPaymentAttempt("RAZORPAY", "NEW_SUBSCRIPTION");
            metrics.recordPaymentFailure("RAZORPAY", "CARD_DECLINED");

            metrics.updatePendingWebhooksCount(25);
            metrics.updateOverdueRenewalsCount(3);
            metrics.updateDeadLetterCount(0);
            metrics.updateCircuitBreakerState(false);
            metrics.updateRedisFallbackState(false);

            BillingOperationalSummaryDto summary = metrics.getOperationalSummary();

            assertNotNull(summary);
            assertEquals("HEALTHY", summary.getSystemStatus());
            assertEquals(2, summary.getPaymentAttempts());
            assertEquals(1, summary.getPaymentSuccesses());
            assertEquals(1, summary.getPaymentFailures());
            assertEquals(50.0, summary.getPaymentSuccessRate());
            assertEquals(25, summary.getPendingWebhooksCount());
            assertEquals(3, summary.getOverdueRenewalsCount());
            assertFalse(summary.isRedisFallbackActive());
            assertTrue(summary.getPaymentsByProvider().containsKey("RAZORPAY"));
            assertTrue(summary.getFailuresByCategory().containsKey("CARD_DECLINED"));
        }

        @Test
        @DisplayName("Transitions telemetry system status to DEGRADED when backlog thresholds are breached")
        void testSystemStatusTransitionsToDegradedOnBacklog() {
            metrics.updatePendingWebhooksCount(600); // threshold > 500

            BillingOperationalSummaryDto summary = metrics.getOperationalSummary();
            assertEquals("DEGRADED", summary.getSystemStatus(),
                    "Backlog above 500 must transition summary system status to DEGRADED");
        }
    }
}
