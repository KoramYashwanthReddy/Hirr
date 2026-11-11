package com.hyrrapp.modules.resumeintelligence.orchestration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingAttemptDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;

import java.util.List;

public interface ResumeProcessingJobService {

    /**
     * Creates a new asynchronous resume processing job or returns the active existing job for the document.
     */
    ResumeProcessingJobDto createOrGetJob(UserPrincipal principal, Long documentId, String workflowType);

    /**
     * Creates or returns an asynchronous resume processing job backed by a pre-validated Hirr Credits
     * reservation or add-on entitlement without consuming monthly subscription quota.
     */
    default ResumeProcessingJobDto createCreditBackedJob(
            UserPrincipal principal,
            Long documentId,
            String workflowType,
            String jobKey,
            String creditOperationReference,
            String billingMode,
            String creditReservationReference
    ) {
        return createOrGetJob(principal, documentId, workflowType);
    }

    /**
     * Retrieves job details by job ID with security authorization.
     */
    ResumeProcessingJobDto getJobById(UserPrincipal principal, Long jobId);

    /**
     * Retrieves job details by job key with security authorization.
     */
    ResumeProcessingJobDto getJobByKey(UserPrincipal principal, String jobKey);

    /**
     * Retrieves the latest processing job for a candidate document.
     */
    ResumeProcessingJobDto getLatestJobForDocument(UserPrincipal principal, Long documentId);

    /**
     * Retrieves all stages for a processing job.
     */
    List<ResumeProcessingStageDto> getStagesForJob(UserPrincipal principal, Long jobId);

    /**
     * Retrieves all execution attempts for a processing job.
     */
    List<ResumeProcessingAttemptDto> getAttemptsForJob(UserPrincipal principal, Long jobId);

    /**
     * Retries a failed or cancelled processing job from its uncompleted stages.
     */
    ResumeProcessingJobDto retryJob(UserPrincipal principal, Long jobId);

    /**
     * Cancels an active or queued processing job cooperatively.
     */
    ResumeProcessingJobDto cancelJob(UserPrincipal principal, Long jobId);
}

