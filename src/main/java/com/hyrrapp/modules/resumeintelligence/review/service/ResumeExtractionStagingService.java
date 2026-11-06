package com.hyrrapp.modules.resumeintelligence.review.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;

import java.util.List;

public interface ResumeExtractionStagingService {

    /**
     * Creates a new extraction staging record from extraction results or retrieves the existing one.
     */
    ResumeStagingProfileDto createOrGetStaging(UserPrincipal principal, Long documentId);

    /**
     * Retrieves staging details by staging ID with security authorization.
     */
    ResumeStagingProfileDto getStagingById(UserPrincipal principal, Long stagingId);

    /**
     * Retrieves staging details by resume version ID.
     */
    ResumeStagingProfileDto getStagingByVersionId(UserPrincipal principal, Long resumeVersionId);

    /**
     * Retrieves the latest staging record for a candidate document.
     */
    ResumeStagingProfileDto getLatestStagingForDocument(UserPrincipal principal, Long documentId);

    /**
     * Lists all staging records for the authenticated candidate.
     */
    List<ResumeStagingProfileDto> listMyStagings(UserPrincipal principal);

    /**
     * Transitions staging workflow state from PENDING_REVIEW to IN_REVIEW.
     */
    ResumeStagingProfileDto startReview(UserPrincipal principal, Long stagingId);

    /**
     * Saves candidate draft corrections with optimistic concurrency control.
     */
    ResumeStagingProfileDto saveDraft(UserPrincipal principal, Long stagingId, SaveReviewDraftRequest request);

    /**
     * Submits reviewed resume information for final approval.
     */
    ResumeStagingProfileDto submitReview(UserPrincipal principal, Long stagingId, SubmitReviewRequest request);

    /**
     * Approves reviewed information and atomically publishes approved fields to the candidate profile.
     */
    ResumeStagingProfileDto approveReview(UserPrincipal principal, Long stagingId, ApproveReviewRequest request);

    /**
     * Requests changes on a submitted review.
     */
    ResumeStagingProfileDto requestChanges(UserPrincipal principal, Long stagingId, RequestChangesRequest request);

    /**
     * Retrieves the complete immutable audit trail of review events for a staging record.
     */
    List<ReviewAuditEventDto> getReviewHistory(UserPrincipal principal, Long stagingId);
}

