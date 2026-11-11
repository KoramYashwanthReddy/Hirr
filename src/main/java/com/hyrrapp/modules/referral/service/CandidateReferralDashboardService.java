package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.CandidateReferralDashboardDto;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

/**
 * Service providing the candidate referral center data and personalized dashboard aggregation (Module 73).
 */
public interface CandidateReferralDashboardService {

    /**
     * Retrieves the personalized referral dashboard for the authenticated candidate user.
     *
     * @param fromDate Optional start boundary for activity/metrics filtering.
     * @param toDate Optional end boundary for activity/metrics filtering.
     * @param authentication Authenticated security context.
     * @return Aggregated CandidateReferralDashboardDto with real metrics, activity, campaigns, and credit status.
     */
    CandidateReferralDashboardDto getCandidateReferralDashboard(
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Authentication authentication
    );
}

