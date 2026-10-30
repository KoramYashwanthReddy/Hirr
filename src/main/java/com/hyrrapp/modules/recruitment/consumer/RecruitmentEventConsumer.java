package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;

import java.util.Map;

/**
 * Base contract for domain event consumers in the recruitment pipeline (Module 30).
 *
 * Every consumer specifies its unique consumer name (used as the deduplication namespace in
 * the Consumer Inbox) and declares which domain events it handles.
 */
public interface RecruitmentEventConsumer {

    /**
     * Unique consumer name registered in the Consumer Inbox (e.g. 'hyrrapp-recruitment.application-lifecycle-projection').
     */
    String getConsumerName();

    /**
     * Returns true if this consumer is interested in processing the specified domain event type.
     */
    boolean supports(EventType eventType);

    /**
     * Executes domain mutations within an atomic transaction.
     * Guaranteed by the coordinator to be invoked idempotently under Consumer Inbox protection.
     */
    void processEvent(EventEnvelope<Map<String, Object>> envelope);
}

