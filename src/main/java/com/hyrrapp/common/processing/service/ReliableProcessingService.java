package com.hyrrapp.common.processing.service;

import com.hyrrapp.common.processing.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface ReliableProcessingService {

    ProcessingCatalogDto getCatalog();

    ProcessingSummaryDto getSummary(UserPrincipal principal);

    List<ProcessingBackgroundJobDto> listJobs(String status, Long tenantId, UserPrincipal principal);

    ProcessingBackgroundJobDto getJob(String jobId, UserPrincipal principal);

    ProcessingBackgroundJobDto enqueueJob(EnqueueJobRequest request, UserPrincipal principal);

    ProcessingBackgroundJobDto claimNextJob(ClaimJobRequest request, UserPrincipal principal);

    ProcessingBackgroundJobDto completeJob(String jobId, CompleteJobRequest request, UserPrincipal principal);

    ProcessingBackgroundJobDto failJob(String jobId, FailJobRequest request, UserPrincipal principal);

    ProcessingBackgroundJobDto cancelJob(String jobId, String reason, UserPrincipal principal);

    List<ProcessingJobAttemptDto> getJobAttempts(String jobId, UserPrincipal principal);

    ProcessingOutboxEventDto publishOutboxEvent(PublishOutboxEventRequest request, UserPrincipal principal);

    List<ProcessingOutboxEventDto> listOutboxEvents(String status, UserPrincipal principal);

    boolean recordEventProcessed(String consumerId, String eventId, String handlerName, Long tenantId, String responsePayload);

    boolean isEventAlreadyProcessed(String consumerId, String eventId, String handlerName);

    boolean acquireScheduleLock(AcquireScheduleLockRequest request, UserPrincipal principal);

    void releaseScheduleLock(String lockKey, String workerId, boolean success, UserPrincipal principal);

    List<ProcessingScheduledLockDto> listScheduledLocks(UserPrincipal principal);

    List<ProcessingDeadLetterDto> listDeadLetters(String replayStatus, UserPrincipal principal);

    ProcessingDeadLetterDto replayDeadLetter(String dlqId, ReplayDeadLetterRequest request, UserPrincipal principal);

    List<ProcessingAuditLedgerDto> getAuditLedger(String entityId, UserPrincipal principal);
}

