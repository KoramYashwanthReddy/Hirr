package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.data.domain.Pageable;

import java.util.Map;

/**
 * Authoritative Centralized Job Management Application Service.
 * Consolidates duplicated business logic across Company, Recruiter, Super Admin,
 * and Individual Job Poster workflows.
 */
public interface JobManagementService {

    /**
     * Canonical Job Creation:
     * Validates input, resolves ownership (Company or Individual Poster),
     * enforces subscription/posting quotas via EntitlementService and JobPostingQuota,
     * persists canonical JobPosting, emits transactional outbox event,
     * logs audit, and invalidates cache.
     */
    JobResponse createJob(JobCreateRequest request, String actorUsername, Long authenticatedUserId);

    /**
     * Canonical Job Retrieval:
     * Retrieves canonical job by ID and verifies optional tenant/ownership bounds.
     */
    JobResponse getJobById(Long id, Long tenantCompanyId, String actorUsername);
    JobResponse getJobById(Long id, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    /**
     * Internal Canonical Entity Retrieval (for existing services needing entity instance).
     */
    JobPosting getJobEntityById(Long id, Long tenantCompanyId, String actorUsername);
    JobPosting getJobEntityById(Long id, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    /**
     * Canonical Job Update:
     * Loads job, verifies tenant authorization, checks optimistic lock version,
     * merges updates, validates resulting invariants, persists, emits outbox, audits, and invalidates cache.
     */
    JobResponse updateJob(Long id, JobUpdateRequest request, String actorUsername, Long authenticatedUserId);

    /**
     * Canonical Status & Lifecycle Transition:
     * Validates state machine transition via JobPostingStatus.canTransitionTo(),
     * enforces quota if activating/publishing, manages temporal timestamps,
     * persists, records outbox lifecycle event, audits, and invalidates cache.
     */
    JobResponse updateJobStatus(Long id, String targetStatus, String actorUsername, Long authenticatedUserId);

    /**
     * Extended Canonical Status & Lifecycle Transition with reason, schedule, and version locking.
     */
    JobResponse updateJobStatus(Long id, String targetStatus, String reason, java.time.LocalDateTime scheduledPublishAt, String actorUsername, Long authenticatedUserId, Long version);

    /**
     * Publish requisition immediately.
     */
    JobResponse publishJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId);

    /**
     * Schedule requisition for future publication.
     */
    JobResponse scheduleJob(Long id, java.time.LocalDateTime scheduledPublishAt, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Cancel scheduled publication, reverting to DRAFT.
     */
    JobResponse cancelScheduledJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Submit draft requisition for review and approval (DRAFT -> PENDING_APPROVAL).
     */
    JobResponse submitForApproval(Long id, String notes, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    default JobResponse submitForApproval(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version) {
        return submitForApproval(id, null, actorUsername, authenticatedUserId, tenantCompanyId, version);
    }

    /**
     * Approve pending requisition.
     */
    JobResponse approveJob(Long id, String notes, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Reject pending requisition with reason.
     */
    JobResponse rejectJob(Long id, String reason, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Pause active requisition.
     */
    JobResponse pauseJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId);

    /**
     * Resume paused requisition back to active listing.
     */
    JobResponse resumeJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Close requisition with optional reason.
     */
    JobResponse closeJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId);

    /**
     * Close requisition with reason and optimistic locking.
     */
    JobResponse closeJob(Long id, String reason, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Reopen closed or expired requisition.
     */
    JobResponse reopenJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    /**
     * Expire requisition when listing duration ends.
     */
    JobResponse expireJob(Long id, String systemActor);

    /**
     * Archive requisition.
     */
    JobResponse archiveJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId, Long version);

    default JobResponse archiveJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId) {
        return archiveJob(id, actorUsername, authenticatedUserId, tenantCompanyId, null);
    }

    /**
     * Canonical Job Deletion:
     * Verifies authorization, safeguards application history retention,
     * performs deletion or soft status transition, emits outbox, audits, and invalidates cache.
     */
    void deleteJob(Long id, String actorUsername, Long authenticatedUserId, Long tenantCompanyId);

    /**
     * Search and list jobs across company, user, or platform scopes.
     */
    PageResponse<JobResponse> searchJobs(Long companyId, Long userId, String search, String status,
                                        String department, String location, String employmentType, Pageable pageable);

    /**
     * Search and list jobs across company, recruiter assignment, user, or platform scopes.
     */
    PageResponse<JobResponse> searchJobs(Long companyId, Long assignedRecruiterId, Long userId, String search, String status,
                                        String department, String location, String employmentType, Pageable pageable);

    /**
     * Canonical Draft Creation:
     * Persists an incomplete or work-in-progress requisition in DRAFT status.
     * Does NOT consume posting quota or count towards active jobs.
     */
    JobResponse saveDraft(JobDraftRequest request, String actorUsername, Long authenticatedUserId);

    /**
     * Canonical Draft Update:
     * Updates an existing draft requisition, verifying ownership.
     * Does NOT consume posting quota.
     */
    JobResponse updateDraft(Long id, JobDraftRequest request, String actorUsername, Long authenticatedUserId);

    /**
     * List drafts for the authenticated user or tenant company.
     */
    PageResponse<JobResponse> getDrafts(Long companyId, Long userId, Pageable pageable);

    /**
     * Retrieve the dynamic job creation form metadata configuration.
     */
    JobFormConfigDto getJobFormConfig();

    /**
     * Canonical Job Duplication:
     * Deep-clones an existing job requisition as a new DRAFT.
     * Verifies actor's authorization to read source job and to create a draft.
     * Does NOT consume active posting quota.
     * Resets status to DRAFT, counters to 0, attaches "(Copy)" to title.
     */
    JobResponse duplicateJob(Long id, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    default JobResponse duplicateJob(Long id, Long tenantCompanyId) {
        return duplicateJob(id, tenantCompanyId, null, null);
    }

    default JobResponse duplicateJob(Long id) {
        return duplicateJob(id, null, null, null);
    }

    /**
     * Requisition metrics / stats summary for a company, individual poster, or platform.
     */
    Map<String, Long> getJobStats(Long companyId, Long userId);

    default Map<String, Long> getJobStats(Long companyId) {
        return getJobStats(companyId, null);
    }

    // -------------------------------------------------------------
    // Convenience Default Overloads
    // -------------------------------------------------------------

    default JobResponse saveDraft(JobDraftRequest request) {
        return saveDraft(request, null, null);
    }

    default JobResponse updateDraft(Long id, JobDraftRequest request) {
        return updateDraft(id, request, null, null);
    }

    default JobResponse createJob(JobCreateRequest request) {
        return createJob(request, null, null);
    }

    default JobResponse getJobById(Long id) {
        return getJobById(id, null, null);
    }

    default JobPosting getJobEntityById(Long id) {
        return getJobEntityById(id, null, null);
    }

    default JobResponse updateJob(Long id, JobUpdateRequest request) {
        return updateJob(id, request, null, null);
    }

    default JobResponse updateJobStatus(Long id, String targetStatus) {
        return updateJobStatus(id, targetStatus, null, null);
    }

    /**
     * Retrieve screening questions configured for a specific job requisition.
     */
    java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> getScreeningQuestions(Long jobId, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    /**
     * Author and publish job-specific screening questions.
     * Reuses DynamicJobFormEngine to store immutable versions and update job linking.
     */
    JobResponse updateScreeningQuestions(Long jobId, java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> questions, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    /**
     * Remove / unlink screening questions from a job requisition.
     */
    JobResponse deleteScreeningQuestions(Long jobId, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    /**
     * Retrieve available screening question templates for a company or system defaults.
     */
    java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormDto> getScreeningTemplates(Long tenantCompanyId);

    /**
     * Clone questions from an existing screening template to a job.
     */
    JobResponse applyScreeningTemplate(Long jobId, Long templateId, Long tenantCompanyId, String actorUsername, Long authenticatedUserId);

    default java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> getScreeningQuestions(Long jobId, Long tenantCompanyId) {
        return getScreeningQuestions(jobId, tenantCompanyId, null, null);
    }

    default JobResponse updateScreeningQuestions(Long jobId, java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> questions, Long tenantCompanyId) {
        return updateScreeningQuestions(jobId, questions, tenantCompanyId, null, null);
    }

    default JobResponse deleteScreeningQuestions(Long jobId, Long tenantCompanyId) {
        return deleteScreeningQuestions(jobId, tenantCompanyId, null, null);
    }

    default JobResponse applyScreeningTemplate(Long jobId, Long templateId, Long tenantCompanyId) {
        return applyScreeningTemplate(jobId, templateId, tenantCompanyId, null, null);
    }

    default JobResponse publishJob(Long id, Long tenantCompanyId) {
        return publishJob(id, null, null, tenantCompanyId);
    }

    default void deleteJob(Long id) {
        deleteJob(id, null, null, null);
    }
}

