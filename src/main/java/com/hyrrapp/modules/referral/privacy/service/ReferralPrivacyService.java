package com.hyrrapp.modules.referral.privacy.service;

import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface ReferralPrivacyService {

    /**
     * Submits a candidate privacy request (erasure, export, or restriction)
     * enforcing tenant boundaries and checking for active legal holds.
     */
    ReferralPrivacyRequestDto submitPrivacyRequest(SubmitReferralPrivacyRequest request, Authentication authentication);

    /**
     * Lists privacy requests submitted by the authenticated candidate.
     */
    Page<ReferralPrivacyRequestDto> getCandidatePrivacyRequests(Long candidateUserId, Authentication authentication, Pageable pageable);

    /**
     * SuperAdmin / Compliance Officer executes or resumes an erasure request.
     */
    ReferralPrivacyRequestDto executePrivacyRequest(Long requestId, Authentication authentication);

    /**
     * Evaluates or applies data retention policies across referral submissions, verification evidence,
     * and delivery logs. Supports dry-run analysis.
     */
    RetentionSweepResultDto executeRetentionSweep(boolean dryRun, int batchSize, String initiator);

    /**
     * Checks if a target candidate, submission, or company is protected by an active legal hold.
     */
    boolean isTargetUnderLegalHold(ReferralLegalHoldScope scope, Long targetId);

    /**
     * Places a formal legal hold preventing erasure or retention expiration of target records.
     */
    ReferralLegalHoldDto applyLegalHold(ApplyLegalHoldRequest request, Long adminUserId, String adminEmail);

    /**
     * Releases an active legal hold with mandatory justification.
     */
    ReferralLegalHoldDto releaseLegalHold(Long holdId, ReleaseLegalHoldRequest request, Long adminUserId);

    /**
     * Retrieves all configured referral retention policies.
     */
    List<ReferralRetentionPolicyDto> getRetentionPolicies();

    /**
     * Updates an existing retention policy's days, action, or status.
     */
    ReferralRetentionPolicyDto updateRetentionPolicy(Long policyId, UpdateReferralRetentionPolicyRequest request);

    /**
     * SuperAdmin lists all privacy requests across tenants.
     */
    Page<ReferralPrivacyRequestDto> getAllPrivacyRequests(Pageable pageable);

    /**
     * Returns the authoritative data sensitivity and privacy classification inventory.
     */
    List<ReferralDataClassificationDto> getClassificationCatalog();
}

