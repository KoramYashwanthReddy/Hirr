package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

/**
 * Authoritative Application Service for Module 35:
 * Job Audit History, Operational Logging & Observability.
 *
 * Records structured, tamper-evident audit records for all job lifecycle,
 * configuration, authorization, and quota operations, while enforcing
 * strict tenant isolation and sensitive data redaction.
 */
public interface JobAuditService {

    /**
     * Records audit entry when a new job requisition is created.
     */
    void recordJobCreated(JobPosting job, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job draft is created or updated.
     */
    void recordJobDraftSaved(JobPosting job, String actorUsername, Long authenticatedUserId, boolean isNewDraft);

    /**
     * Records audit entry with safe before-and-after change diffs when job fields are updated.
     */
    void recordJobUpdated(JobPosting oldJob, JobPosting updatedJob, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry for state transitions across the job lifecycle state machine.
     */
    void recordJobStatusTransition(Long jobId, JobPostingStatus previousStatus, JobPostingStatus targetStatus,
                                   String reason, LocalDateTime scheduledPublishAt, Long companyId,
                                   String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job is published immediately.
     */
    void recordJobPublished(JobPosting job, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when publication is scheduled for a future timestamp.
     */
    void recordJobScheduled(JobPosting job, LocalDateTime scheduledPublishAt, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job is closed or paused.
     */
    void recordJobClosed(JobPosting job, String closeReason, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job expires automatically via lifecycle scheduler.
     */
    void recordJobExpired(JobPosting job);

    /**
     * Records audit entry when a job is reopened.
     */
    void recordJobReopened(JobPosting job, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job is archived.
     */
    void recordJobArchived(JobPosting job, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job is deleted or removed from active use.
     */
    void recordJobDeleted(Long jobId, String jobTitle, Long companyId, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a job requisition is duplicated.
     */
    void recordJobDuplicated(Long originalJobId, JobPosting duplicatedJob, String actorUsername, Long authenticatedUserId);

    /**
     * Records audit entry when a posting quota credit is consumed.
     */
    void recordQuotaConsumed(Long companyId, Long userId, Long jobId, String planName, long remaining);

    /**
     * Records audit entry when a posting quota consumption is reversed or refunded.
     */
    void recordQuotaReversed(Long companyId, Long userId, Long jobId, String planName, String reason);

    /**
     * Records security denial or out-of-scope unauthorized access attempt.
     */
    void recordSecurityDenial(Long jobId, Long companyId, String action, String reason, String actorUsername, Long authenticatedUserId);

    /**
     * Retrieves paginated audit history for a job with strict tenant isolation and role authorization.
     */
    PageResponse<AuditLogResponse> getJobAuditLogs(Long jobId, Long tenantCompanyId, String actorUsername,
                                                   Long authenticatedUserId, Pageable pageable);
}
