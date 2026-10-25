package com.hyrrapp.common.event;

import java.util.List;
import java.util.Optional;

/**
 * Registry interface for quarantined (Dead-Letter) events that failed processing after max retries.
 */
public interface EventQuarantineRegistry {

    void recordQuarantine(EventEnvelope<?> envelope, String consumerName, String failureReason, Throwable cause, int attempts);

    List<QuarantinedEventRecord> getQuarantinedEvents();

    long getQuarantineCount();

    Optional<QuarantinedEventRecord> findById(String eventId);

    void clear();
}
