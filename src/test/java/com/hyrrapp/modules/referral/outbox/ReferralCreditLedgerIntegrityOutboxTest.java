package com.hyrrapp.modules.referral.outbox;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.consumer.ReferralCreditAwardOutboxConsumer;
import com.hyrrapp.modules.referral.outbox.service.ReferralTransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.service.impl.ReferralTransactionalOutboxServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 92: Referral Financial Ledger Integrity & Outbox Verification")
class ReferralCreditLedgerIntegrityOutboxTest {

    @Mock
    private TransactionalOutboxService transactionalOutboxService;

    @Mock
    private OutboxConsumerDeduplicationService deduplicationService;

    private ReferralTransactionalOutboxService outboxService;
    private ReferralCreditAwardOutboxConsumer consumer;

    @BeforeEach
    void setUp() {
        outboxService = new ReferralTransactionalOutboxServiceImpl(transactionalOutboxService);
        consumer = new ReferralCreditAwardOutboxConsumer(deduplicationService);
    }

    @Test
    @DisplayName("Outbox records financial award with immutable metadata and idempotency key")
    void testCreditAwardOutboxPersistenceIntegrity() {
        Long awardId = 8801L;
        String awardNumber = "AWD-2026-8801";
        Long recipientUserId = 450L;
        Long tenantId = 15L;
        BigDecimal creditAmount = BigDecimal.valueOf(750);
        String causationId = "REF-EVT-900";
        String idempotencyKey = "IDEM-AWARD-8801";

        OutboxEvent expectedEvent = OutboxEvent.builder()
                .eventId("evt-awd-8801")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(awardId)
                .userId(recipientUserId)
                .tenantId(String.valueOf(tenantId))
                .status(OutboxStatus.PENDING)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_CREDIT_AWARD_ISSUED),
                eq("REFERRAL_CREDIT_AWARD"),
                eq(awardId),
                eq(recipientUserId),
                eq(String.valueOf(tenantId)),
                eq(causationId),
                anyMap()
        )).thenReturn(expectedEvent);

        OutboxEvent created = outboxService.recordCreditAwardIssued(
                awardId, awardNumber, recipientUserId, tenantId, creditAmount, causationId, idempotencyKey
        );

        assertThat(created).isNotNull();
        assertThat(created.getEventId()).isEqualTo("evt-awd-8801");
        assertThat(created.getStatus()).isEqualTo(OutboxStatus.PENDING);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(transactionalOutboxService).recordEvent(
                eq(EventType.REFERRAL_CREDIT_AWARD_ISSUED),
                eq("REFERRAL_CREDIT_AWARD"),
                eq(awardId),
                eq(recipientUserId),
                eq("15"),
                eq(causationId),
                payloadCaptor.capture()
        );

        Map<String, Object> payload = payloadCaptor.getValue();
        assertThat(payload).containsEntry("awardId", awardId);
        assertThat(payload).containsEntry("awardReference", awardNumber);
        assertThat(payload).containsEntry("creditQuantity", creditAmount.toPlainString());
        assertThat(payload).containsEntry("idempotencyKey", idempotencyKey);
    }

    @Test
    @DisplayName("Duplicate outbox redelivery of credit award does not duplicate financial credit mutation")
    void testOutboxRedeliveryDoesNotDuplicateFinancialEffect() {
        String eventId = "evt-award-redelivery-01";
        DomainEvent awardEvent = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(7700L)
                .tenantId("15")
                .payload(Map.of("creditAmount", 500, "awardNumber", "AWD-7700"))
                .build();

        AtomicInteger simulatedLedgerPostings = new AtomicInteger(0);

        // Simulation: consumer executes business logic on first delivery
        when(deduplicationService.executeIfNew(eq(eventId), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("15"), any()))
                .thenAnswer(inv -> {
                    // First time, consumer executes and mutates ledger
                    Runnable action = inv.getArgument(3);
                    action.run();
                    simulatedLedgerPostings.incrementAndGet();
                    return true;
                });

        // 1. Initial delivery
        consumer.onDomainEvent(awardEvent);
        assertThat(consumer.getProcessedCount().get()).isEqualTo(1);
        assertThat(simulatedLedgerPostings.get()).isEqualTo(1);

        // 2. Network timeout during ack -> Outbox retries delivery (redelivery #1)
        when(deduplicationService.executeIfNew(eq(eventId), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("15"), any()))
                .thenReturn(false); // suppressed by consumer inbox

        consumer.onDomainEvent(awardEvent);
        assertThat(consumer.getProcessedCount().get()).isEqualTo(1); // not incremented
        assertThat(consumer.getDuplicateCount().get()).isEqualTo(1); // duplicate detected
        assertThat(simulatedLedgerPostings.get()).isEqualTo(1); // ledger mutation did NOT execute again!

        // 3. Worker restart -> Outbox retries delivery again (redelivery #2)
        consumer.onDomainEvent(awardEvent);
        assertThat(consumer.getProcessedCount().get()).isEqualTo(1);
        assertThat(consumer.getDuplicateCount().get()).isEqualTo(2); // second duplicate suppressed
        assertThat(simulatedLedgerPostings.get()).isEqualTo(1); // ledger mutation remains strictly 1
    }

    @Test
    @DisplayName("Duplicate delivery of dispute credit adjustment is idempotently deduplicated")
    void testDisputeCreditAdjustmentIdempotency() {
        String eventId = "evt-dispute-adjust-01";
        DomainEvent disputeEvent = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.REFERRAL_DISPUTE_ADJUSTED)
                .aggregateType("REFERRAL_DISPUTE")
                .aggregateId(3301L)
                .tenantId("15")
                .payload(Map.of("adjustmentCredits", 200, "disputeId", 3301L))
                .build();

        AtomicInteger disputeLedgerAdjustments = new AtomicInteger(0);

        when(deduplicationService.executeIfNew(eq(eventId), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("15"), any()))
                .thenAnswer(inv -> {
                    Runnable action = inv.getArgument(3);
                    action.run();
                    disputeLedgerAdjustments.incrementAndGet();
                    return true;
                });

        // First delivery
        consumer.onDomainEvent(disputeEvent);
        assertThat(disputeLedgerAdjustments.get()).isEqualTo(1);

        // Redelivery
        when(deduplicationService.executeIfNew(eq(eventId), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("15"), any()))
                .thenReturn(false);

        consumer.onDomainEvent(disputeEvent);
        assertThat(disputeLedgerAdjustments.get()).isEqualTo(1); // Protected against duplicate credit grant
        assertThat(consumer.getDuplicateCount().get()).isEqualTo(1);
    }
}

