package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Safe, privacy-preserving recent referral activity item for the candidate referrer (Module 73 Section 8).
 * Masks candidate PII and hides confidential recruiter notes or internal fraud signals.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralActivityItemDto {
    private Long submissionId;
    private String safeDisplayLabel; // e.g. "Candidate: A*** S***" or job context
    private Long jobId;
    private String jobTitle;
    private Long companyId;
    private String companyName;
    private Long campaignId;
    private String campaignName;

    private ReferralStatus submissionStatus;
    private String userFacingStatusLabel;
    private ReferralEligibilityStatus eligibilityStatus;

    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;

    private String rewardStatus; // "PENDING_MATURATION", "AVAILABLE", "QUALIFICATION_PENDING", "NONE"
    private BigDecimal estimatedRewardCredits;
}

