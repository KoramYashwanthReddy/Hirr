package com.hyrrapp.modules.messaging.reliability.service;

import com.hyrrapp.modules.messaging.reliability.dto.MessagingReliabilitySummaryDto;

/**
 * Aggregates health, throughput, backpressure, DLQ, and reconciliation metrics
 * for messaging infrastructure.
 */
public interface MessagingReliabilityService {

    /**
     * Gathers a comprehensive operational summary across outbox, DLQ, backpressure, and reconciliation.
     */
    MessagingReliabilitySummaryDto getReliabilitySummary();
}

