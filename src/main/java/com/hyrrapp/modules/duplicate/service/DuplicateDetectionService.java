package com.hyrrapp.modules.duplicate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.dto.*;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DuplicateDetectionService {

    /**
     * Evaluates a candidate against eligible existing candidate records.
     */
    DuplicateDetectionSummaryDto evaluateCandidateDuplicates(
            UserPrincipal principal, Long candidateId, Long companyId, String correlationId);

    /**
     * Retrieves paginated historical duplicate cases for a candidate.
     */
    Page<DuplicateDetectionCaseDto> getCandidateDuplicateResults(
            UserPrincipal principal, Long candidateId, Pageable pageable);

    /**
     * Evaluates whether an application request represents a concurrent or duplicate submission.
     */
    DuplicateDetectionSummaryDto evaluateApplicationDuplicates(
            UserPrincipal principal, ApplicationDuplicateCheckRequest request);

    /**
     * Evaluates a resume document for exact fingerprint collision or content similarity.
     */
    DuplicateDetectionSummaryDto evaluateResumeDuplicates(
            UserPrincipal principal, Long resumeId, Long companyId, String correlationId);

    /**
     * Retrieves detailed information and evidence for an individual duplicate finding.
     */
    DuplicateFindingDto getDuplicateFindingDetails(UserPrincipal principal, Long findingId);

    /**
     * Retrieves aggregated duplicate detection overview and cases for a company.
     */
    CompanyDuplicateOverviewDto getCompanyDuplicateOverview(
            UserPrincipal principal, Long companyId, DuplicateReviewStatus status, DuplicateMatchCategory category, Pageable pageable);

    /**
     * Evaluates duplicate candidate, application, and resume signals for a referral submission.
     */
    DuplicateDetectionSummaryDto evaluateReferralDuplicateSignals(Long referralId, Long companyId);
}

