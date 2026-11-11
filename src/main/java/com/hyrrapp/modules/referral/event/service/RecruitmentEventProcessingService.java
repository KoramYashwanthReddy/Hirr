package com.hyrrapp.modules.referral.event.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.event.dto.*;
import com.hyrrapp.modules.referral.event.model.EventFailureClassification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface RecruitmentEventProcessingService {

    /**
     * Retrieves aggregated operational and delivery health metrics.
     */
    RecruitmentEventMetricsDto getMetrics(UserPrincipal principal);

    /**
     * Retrieves paginated event processing failures / dead-letter records.
     */
    Page<RecruitmentEventFailureDto> getFailures(Boolean resolved, Pageable pageable, UserPrincipal principal);

    /**
     * Retrieves diagnostic details of a specific failure record.
     */
    RecruitmentEventFailureDto getFailureById(Long failureId, UserPrincipal principal);

    /**
     * Authorizes and executes a manual retry for a quarantined failure record.
     */
    RetryEventResponseDto retryFailure(Long failureId, RetryEventRequest request, UserPrincipal principal);

    /**
     * Triggers an on-demand batch dispatch of pending recruitment outbox events.
     */
    ManualDispatchResponseDto dispatchPendingEvents(int batchSize, UserPrincipal principal);

    /**
     * Records an event failure into the recruitment_event_failures table.
     */
    void recordFailure(String eventId,
                       String eventType,
                       String aggregateType,
                       Long aggregateId,
                       String tenantId,
                       EventFailureClassification classification,
                       Throwable error,
                       int attemptCount,
                       String payloadSnapshot,
                       String correlationId);
}

