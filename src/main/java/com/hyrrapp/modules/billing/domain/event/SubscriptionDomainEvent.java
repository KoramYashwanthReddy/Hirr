package com.hyrrapp.modules.billing.domain.event;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Base abstract class for domain events published by the Subscription platform.
 */
public abstract class SubscriptionDomainEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String eventId;
    private final LocalDateTime occurredAt;
    private final String aggregateType;
    private final String aggregateId;

    protected SubscriptionDomainEvent(String aggregateType, String aggregateId) {
        this.eventId = UUID.randomUUID().toString();
        this.occurredAt = LocalDateTime.now();
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
    }

    public String getEventId() {
        return eventId;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public String getAggregateId() {
        return aggregateId;
    }
}
