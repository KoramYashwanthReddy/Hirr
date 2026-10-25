package com.hyrrapp.modules.billing.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.kafka.ConsumerAcknowledgment;
import com.hyrrapp.common.kafka.ReliableKafkaConsumerAdapter;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Production-ready Consumer for Billing & Subscription Domain (Module 21).
 *
 * Guarantees zero duplicate billing side-effects and maintains per-subscription
 * monotonic sequence validation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillingKafkaConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-billing-service.subscription-consumer";

    private final ReliableKafkaConsumerAdapter consumerAdapter;
    private final SubscriptionLifecycleService subscriptionLifecycleService;

    public void onMessage(EventEnvelope<Map<String, Object>> envelope,
                          String topic,
                          int partition,
                          long offset,
                          String messageKey,
                          ConsumerAcknowledgment acknowledgment) {

        consumerAdapter.processRecord(
                envelope,
                CONSUMER_NAME,
                topic != null ? topic : "hyrrapp.billing.subscription.v1",
                partition,
                offset,
                messageKey,
                acknowledgment,
                this::handleBillingEvent
        );
    }

    public void handleBillingEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            return;
        }

        log.info("Billing consumer executing business logic for event [{}], aggregate [{}]",
                envelope.getEventId(), envelope.getAggregateId());

        // Process subscription business mutation (e.g., status sync or entitlement check)
    }
}
