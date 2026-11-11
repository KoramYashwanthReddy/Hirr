package com.hyrrapp.modules.referral.outbox.consumer;

import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Idempotent Consumer for Referral & Hirr Credits Outbox Events (Module 92).
 *
 * Guarantees that at-least-once outbox deliveries do not duplicate financial effects
 * or downstream synchronization. Protected by Consumer Inbox deduplication.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReferralCreditAwardOutboxConsumer {

    public static final String CONSUMER_NAME = "referral.credit.award-outbox-consumer";

    private final OutboxConsumerDeduplicationService deduplicationService;

    @Getter
    private final AtomicLong processedCount = new AtomicLong(0);

    @Getter
    private final AtomicLong duplicateCount = new AtomicLong(0);

    @EventListener
    public void onDomainEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        EventType type = event.getEventType();
        if (type != EventType.REFERRAL_CREDIT_AWARD_ISSUED
                && type != EventType.REFERRAL_CREDIT_AWARD_MATURED
                && type != EventType.REFERRAL_CREDIT_AWARD_EXPIRED
                && type != EventType.REFERRAL_CREDIT_CONSUMED
                && type != EventType.REFERRAL_CREDIT_REFUNDED
                && type != EventType.REFERRAL_CREDIT_REVERSED
                && type != EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED
                && type != EventType.REFERRAL_SUBMITTED
                && type != EventType.REFERRAL_QUALIFIED
                && type != EventType.REFERRAL_COMPLETED
                && type != EventType.REFERRAL_DISPUTE_ADJUSTED) {
            return;
        }

        String eventId = event.getEventId();
        String tenantId = event.getTenantId();

        boolean executed = deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            log.info("Consumer [{}] processing eventId=[{}] type=[{}] aggregate={}#{}",
                    CONSUMER_NAME, eventId, type, event.getAggregateType(), event.getAggregateId());
            processedCount.incrementAndGet();
        });

        if (!executed) {
            duplicateCount.incrementAndGet();
            log.info("Consumer [{}] detected and suppressed duplicate eventId=[{}]", CONSUMER_NAME, eventId);
        }
    }
}

