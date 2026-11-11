package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.CandidateReferralProgressItemDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralProgressSummaryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service contract for candidate referral progress tracking and lifecycle visualization (Module 75).
 */
public interface CandidateReferralProgressService {

    /**
     * Retrieves high-level progress tracker summary metrics for the authenticated candidate.
     */
    CandidateReferralProgressSummaryDto getProgressSummary(Authentication authentication);

    /**
     * Retrieves paginated referral progress items with optional stage filtering.
     */
    Page<CandidateReferralProgressItemDto> getReferralProgressList(
            Authentication authentication,
            String stageFilter,
            Pageable pageable
    );

    /**
     * Retrieves the detailed progression telemetry and chronological milestone timeline for a single referral.
     * Enforces strict candidate ownership: candidate can only view referrals they submitted.
     */
    CandidateReferralProgressItemDto getReferralProgressDetail(
            Authentication authentication,
            Long submissionId
    );
}

