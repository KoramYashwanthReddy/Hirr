package com.hyrrapp.modules.support.delivery;

import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.impl.CommunicationDeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class CommunicationDeliveryServiceTest {

    private CommunicationDeliveryServiceImpl deliveryService;

    @BeforeEach
    void setUp() {
        deliveryService = new CommunicationDeliveryServiceImpl();
        deliveryService.init();
    }

    @Test
    @DisplayName("Should load seeded deliveries and policies from catalog on startup")
    void testCatalogInitialization() {
        CommunicationDeliverySummaryDto summary = deliveryService.getOperationalSummary();
        assertNotNull(summary);
        assertTrue(summary.getTotalDeliveries() >= 5);
        assertTrue(summary.getDeliveredCount() >= 1);
        assertTrue(summary.getDeadLetterCount() >= 1);

        List<RetryPolicyConfigDto> policies = deliveryService.getRetryPolicies();
        assertNotNull(policies);
        assertTrue(policies.size() >= 3);
        assertTrue(policies.stream().anyMatch(p -> "EMAIL".equalsIgnoreCase(p.getChannel())));
    }

    @Test
    @DisplayName("Should register new delivery and prevent duplicate creation via idempotency key")
    void testRegisterDeliveryAndIdempotency() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-TEST-100")
                .channel("EMAIL")
                .ticketReference("TCK-9999")
                .recipient("test.user@example.com")
                .providerIdempotencyKey("IDEMP-KEY-TEST-100")
                .tenantId("global")
                .build();

        CommunicationDeliveryDto created = deliveryService.registerDelivery(req);
        assertNotNull(created);
        assertEquals(DeliveryState.PENDING, created.getStatus());
        assertEquals(0, created.getAttemptCount());
        assertEquals("EMAIL", created.getChannel());

        // Repeated call with same idempotency key
        CommunicationDeliveryDto duplicate = deliveryService.registerDelivery(req);
        assertEquals(created.getId(), duplicate.getId(), "Should return existing delivery record on duplicate idempotency key");
    }

    @Test
    @DisplayName("Should record successful delivery attempt and transition to DELIVERED")
    void testRecordSuccessfulAttempt() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-SUCCESS-1")
                .channel("EMAIL")
                .recipient("candidate@hirrapp.com")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);

        RecordDeliveryAttemptRequest attempt = RecordDeliveryAttemptRequest.builder()
                .deliveryId(delivery.getId())
                .outcomeState(DeliveryState.DELIVERED)
                .providerReference("SES-SUCCESS-9912")
                .providerResponseCode("250 OK")
                .build();

        CommunicationDeliveryDto updated = deliveryService.recordAttempt(attempt);
        assertEquals(DeliveryState.DELIVERED, updated.getStatus());
        assertEquals(1, updated.getAttemptCount());
        assertNotNull(updated.getCompletedAt());
        assertNull(updated.getNextRetryAt());
        assertEquals("SES-SUCCESS-9912", updated.getProviderReference());
        assertEquals(1, updated.getAttempts().size());
    }

    @Test
    @DisplayName("Should schedule retry with exponential backoff on retryable failure")
    void testRetryableFailureScheduling() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-RETRY-1")
                .channel("EMAIL")
                .recipient("throttled@example.com")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);

        RecordDeliveryAttemptRequest attempt = RecordDeliveryAttemptRequest.builder()
                .deliveryId(delivery.getId())
                .outcomeState(DeliveryState.FAILED_RETRYABLE)
                .failureClassification(FailureClassification.PROVIDER_THROTTLED)
                .providerResponseCode("429 Too Many Requests")
                .diagnostics("Downstream SES rate limit exceeded; Bearer token_secret_12345")
                .build();

        CommunicationDeliveryDto updated = deliveryService.recordAttempt(attempt);
        assertEquals(DeliveryState.RETRY_SCHEDULED, updated.getStatus());
        assertEquals(1, updated.getAttemptCount());
        assertNotNull(updated.getNextRetryAt());
        assertTrue(updated.getNextRetryAt().isAfter(updated.getLastAttemptAt()));

        // Check diagnostic sanitization
        assertFalse(updated.getLastErrorMessage().contains("token_secret_12345"), "Sensitive token must be redacted");
        assertTrue(updated.getLastErrorMessage().contains("[REDACTED_SECRET]"));
    }

    @Test
    @DisplayName("Should exhaust retries and transition to DEAD_LETTERED when max attempts exceeded")
    void testMaxAttemptsExhaustion() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-EXHAUST-1")
                .channel("IN_APP")
                .recipient("user@example.com")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);
        int max = delivery.getMaxAttempts();

        for (int i = 1; i <= max; i++) {
            RecordDeliveryAttemptRequest attempt = RecordDeliveryAttemptRequest.builder()
                    .deliveryId(delivery.getId())
                    .outcomeState(DeliveryState.FAILED_RETRYABLE)
                    .failureClassification(FailureClassification.SERVICE_UNAVAILABLE)
                    .providerResponseCode("503")
                    .diagnostics("Gateway Timeout attempt " + i)
                    .build();
            delivery = deliveryService.recordAttempt(attempt);
        }

        assertEquals(DeliveryState.DEAD_LETTERED, delivery.getStatus());
        assertEquals(max, delivery.getAttemptCount());
        assertNull(delivery.getNextRetryAt(), "Dead-lettered deliveries must not have pending retry");
    }

    @Test
    @DisplayName("Should transition directly to FAILED_PERMANENT on non-retryable failure")
    void testPermanentFailureHandling() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-PERM-1")
                .channel("EMAIL")
                .recipient("unknown-user@nonexistent-domain.xyz")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);

        RecordDeliveryAttemptRequest attempt = RecordDeliveryAttemptRequest.builder()
                .deliveryId(delivery.getId())
                .outcomeState(DeliveryState.FAILED_PERMANENT)
                .failureClassification(FailureClassification.INVALID_RECIPIENT)
                .providerResponseCode("550")
                .diagnostics("550 5.1.1 Recipient mailbox not found")
                .build();

        CommunicationDeliveryDto updated = deliveryService.recordAttempt(attempt);
        assertEquals(DeliveryState.FAILED_PERMANENT, updated.getStatus());
        assertNull(updated.getNextRetryAt());
        assertNotNull(updated.getCompletedAt());
    }

    @Test
    @DisplayName("Should reject invalid state transitions")
    void testInvalidStateTransitions() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-TRANS-1")
                .channel("EMAIL")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);

        // Mark as DELIVERED
        deliveryService.recordAttempt(RecordDeliveryAttemptRequest.builder()
                .deliveryId(delivery.getId())
                .outcomeState(DeliveryState.DELIVERED)
                .build());

        // Attempt invalid transition from terminal DELIVERED to FAILED_RETRYABLE
        assertThrows(InvalidDeliveryStateTransitionException.class, () -> {
            deliveryService.recordAttempt(RecordDeliveryAttemptRequest.builder()
                    .deliveryId(delivery.getId())
                    .outcomeState(DeliveryState.FAILED_RETRYABLE)
                    .build());
        });
    }

    @Test
    @DisplayName("Should allow manual retry from DEAD_LETTERED state")
    void testManualRecoveryRetry() {
        // Find existing seed dead-letter delivery
        CommunicationDeliveryDto deadLetter = deliveryService.listDeliveries(null, DeliveryState.DEAD_LETTERED, null, 0, 10)
                .stream().findFirst().orElseThrow();

        CommunicationDeliveryDto recovered = deliveryService.retryDelivery(
                deadLetter.getId(), "Manual operator recovery after upstream resolution", "ADMIN_OPERATOR");

        assertEquals(DeliveryState.RETRY_SCHEDULED, recovered.getStatus());
        assertEquals("ADMIN_OPERATOR", recovered.getRecoveredBy());
        assertTrue(recovered.getRecoveryReason().contains("upstream resolution"));
        assertNotNull(recovered.getNextRetryAt());
    }

    @Test
    @DisplayName("Should cancel eligible pending delivery")
    void testCancelDelivery() {
        CreateCommunicationDeliveryRequest req = CreateCommunicationDeliveryRequest.builder()
                .communicationId("MSG-CANCEL-1")
                .channel("EMAIL")
                .build();
        CommunicationDeliveryDto delivery = deliveryService.registerDelivery(req);

        CommunicationDeliveryDto cancelled = deliveryService.cancelDelivery(
                delivery.getId(), "Customer closed ticket", "SUPPORT_AGENT_1");

        assertEquals(DeliveryState.CANCELLED, cancelled.getStatus());
        assertEquals("SUPPORT_AGENT_1", cancelled.getRecoveredBy());
        assertNotNull(cancelled.getCompletedAt());
    }

    @Test
    @DisplayName("Should validate retry policy configuration")
    void testRetryPolicyValidation() {
        RetryPolicyConfigDto invalidPolicy = RetryPolicyConfigDto.builder()
                .channel("EMAIL")
                .maxAttempts(0) // invalid
                .initialDelayMs(-100) // invalid
                .multiplier(0.5) // invalid
                .maxDelayMs(10)
                .build();

        assertThrows(IllegalArgumentException.class, invalidPolicy::validate);

        RetryPolicyConfigDto validPolicy = RetryPolicyConfigDto.builder()
                .channel("EMAIL")
                .maxAttempts(5)
                .initialDelayMs(1000)
                .multiplier(2.0)
                .maxDelayMs(30000)
                .jitterEnabled(false)
                .build();

        assertDoesNotThrow(validPolicy::validate);
        // Exponential backoff check:
        // Attempt 1: 1000ms
        // Attempt 2: 1000 * 2^1 = 2000ms
        // Attempt 3: 1000 * 2^2 = 4000ms
        assertEquals(1000L, validPolicy.calculateDelayMs(1));
        assertEquals(2000L, validPolicy.calculateDelayMs(2));
        assertEquals(4000L, validPolicy.calculateDelayMs(3));
    }
}

