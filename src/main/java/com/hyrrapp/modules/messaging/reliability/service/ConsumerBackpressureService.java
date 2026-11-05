package com.hyrrapp.modules.messaging.reliability.service;

import com.hyrrapp.modules.messaging.reliability.dto.BackpressureStatusDto;

import java.util.Set;

/**
 * Service managing message consumption backpressure, rate-limiting, and consumer pause/resume controls.
 */
public interface ConsumerBackpressureService {

    /**
     * Gets global backpressure status including in-flight message metrics and paused consumer groups.
     */
    BackpressureStatusDto getBackpressureStatus();

    /**
     * Pauses a specific consumer group or topic.
     */
    void pauseConsumer(String consumerGroup, String reason, String actorEmail);

    /**
     * Resumes a previously paused consumer group.
     */
    void resumeConsumer(String consumerGroup, String actorEmail);

    /**
     * Checks if a consumer group is currently paused.
     */
    boolean isConsumerPaused(String consumerGroup);

    /**
     * Increments in-flight processing counter for a consumer.
     */
    void recordMessageInFlight(String consumerGroup);

    /**
     * Decrements in-flight processing counter for a consumer.
     */
    void releaseMessageInFlight(String consumerGroup);

    /**
     * Returns true if consumption should throttle or yield due to system overload or limits.
     */
    boolean shouldApplyBackpressure(String consumerGroup);

    /**
     * Sets dynamic maximum concurrency limit.
     */
    void setMaxConcurrencyLimit(int limit);
}

