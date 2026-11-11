package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * High-level progress tracker summary metrics (Module 75 Section 6.1).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralProgressSummaryDto {

    private long totalReferrals;
    private long progressing;
    private long qualifiedOrHired;
    private long rewardsMaturedOrAvailable;
}

