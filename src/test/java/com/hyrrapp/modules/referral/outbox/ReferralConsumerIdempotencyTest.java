package com.hyrrapp.modules.referral.outbox;

import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.referral.outbox.consumer.ReferralCreditAwardOutboxConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 92: Referral Consumer Idempotency & Deduplication Tests")
class ReferralConsumerIdempotencyTest {

    @Mock
    private OutboxConsumerDeduplicationService deduplicationService;

    private ReferralCreditAwardOutboxConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ReferralCreditAwardOutboxConsumer(deduplicationService);
    }

    @Test
    @DisplayName("Null event or null event type is ignored safely")
    void testNullEventIgnored() {
        consumer.onDomainEvent(null);

        DomainEvent eventWithNullType = DomainEvent.builder().build();
        consumer.onDomainEvent(eventWithNullType);

        assertThat(consumer.getProcessedCount().get()).isZero();
        assertThat(consumer.getDuplicateCount().get()).isZero();
        verifyNoInteractions(deduplicationService);
    }

    @Test
    @DisplayName("Unrelated event types are filtered out without deduplication lookup")
    void testUnrelatedEventTypeIgnored() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-unrelated-001")
                .eventType(EventType.USER_REGISTERED)
                .tenantId("10")
                .build();

        consumer.onDomainEvent(event);

        assertThat(consumer.getProcessedCount().get()).isZero();
        assertThat(consumer.getDuplicateCount().get()).isZero();
        verifyNoInteractions(deduplicationService);
    }

    @Test
    @DisplayName("First delivery executes action and increments processedCount")
    void testFirstDeliveryProcessed() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-award-001")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(500L)
                .tenantId("10")
                .payload(Map.of("amount", 250))
                .build();

        when(deduplicationService.executeIfNew(eq("evt-award-001"), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("10"), any()))
                .thenAnswer(invocation -> {
                    Runnable action = invocation.getArgument(3);
                    action.run();
                    return true;
                });

        consumer.onDomainEvent(event);

        assertThat(consumer.getProcessedCount().get()).isEqualTo(1);
        assertThat(consumer.getDuplicateCount().get()).isZero();
        verify(deduplicationService).executeIfNew(eq("evt-award-001"), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("10"), any());
    }

    @Test
    @DisplayName("Duplicate delivery is suppressed and increments duplicateCount")
    void testDuplicateDeliverySuppressed() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-award-001")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(500L)
                .tenantId("10")
                .payload(Map.of("amount", 250))
                .build();

        // First execution succeeds
        when(deduplicationService.executeIfNew(eq("evt-award-001"), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("10"), any()))
                .thenAnswer(invocation -> {
                    Runnable action = invocation.getArgument(3);
                    action.run();
                    return true;
                });

        consumer.onDomainEvent(event);

        assertThat(consumer.getProcessedCount().get()).isEqualTo(1);
        assertThat(consumer.getDuplicateCount().get()).isZero();

        // Second delivery arrives (duplicate)
        when(deduplicationService.executeIfNew(eq("evt-award-001"), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("10"), any()))
                .thenReturn(false);

        consumer.onDomainEvent(event);

        assertThat(consumer.getProcessedCount().get()).isEqualTo(1);
        assertThat(consumer.getDuplicateCount().get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Multiple distinct referral events are handled independently")
    void testMultipleDistinctReferralEvents() {
        EventType[] supportedTypes = {
                EventType.REFERRAL_SUBMITTED,
                EventType.REFERRAL_QUALIFIED,
                EventType.REFERRAL_COMPLETED,
                EventType.REFERRAL_CREDIT_AWARD_MATURED,
                EventType.REFERRAL_CREDIT_AWARD_EXPIRED,
                EventType.REFERRAL_CREDIT_CONSUMED,
                EventType.REFERRAL_CREDIT_REFUNDED,
                EventType.REFERRAL_CREDIT_REVERSED,
                EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
                EventType.REFERRAL_DISPUTE_ADJUSTED
        };

        for (int i = 0; i < supportedTypes.length; i++) {
            String eventId = "evt-multi-" + i;
            DomainEvent event = DomainEvent.builder()
                    .eventId(eventId)
                    .eventType(supportedTypes[i])
                    .aggregateType("REFERRAL_AGGREGATE")
                    .aggregateId((long) (1000 + i))
                    .tenantId("company-1")
                    .build();

            when(deduplicationService.executeIfNew(eq(eventId), eq(ReferralCreditAwardOutboxConsumer.CONSUMER_NAME), eq("company-1"), any()))
                    .thenAnswer(invocation -> {
                        Runnable action = invocation.getArgument(3);
                        action.run();
                        return true;
                    });

            consumer.onDomainEvent(event);
        }

        assertThat(consumer.getProcessedCount().get()).isEqualTo(supportedTypes.length);
        assertThat(consumer.getDuplicateCount().get()).isZero();
    }
}

