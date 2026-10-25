package com.hyrrapp.common.event;

/**
 * Interface implemented by event consumer beans to subscribe to specific event types and versions.
 */
public interface EventSubscriber {

    /**
     * Checks if this subscriber handles the given event type and contract version.
     */
    boolean supports(String eventType, int version);

    /**
     * Processes the incoming event envelope within a validated tenant and correlation boundary.
     */
    void handle(EventEnvelope<?> envelope) throws Exception;

    /**
     * Human-readable consumer identifier for metrics and dead-letter logs.
     */
    default String getSubscriberName() {
        return getClass().getSimpleName();
    }
}
