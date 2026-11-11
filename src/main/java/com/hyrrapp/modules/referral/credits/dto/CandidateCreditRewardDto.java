package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Candidate-facing referral reward status DTO for Module 76.
 * Presents safe, enriched reward information without disclosing sensitive fraud or internal signals.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateCreditRewardDto {

    private String creditAwardReference;
    private Long referralSubmissionId;
    private Long campaignId;
    private String campaignName;
    private Long companyId;
    private String companyName;
    private Long jobId;
    private String jobTitle;

    private RewardMilestone qualifyingMilestone;
    private String milestoneLabel;

    private BigDecimal creditQuantity;
    private BigDecimal availableCreditQuantity;

    private CreditRewardLifecycleState lifecycleState;
    private String displayStatusLabel;
    private String statusExplanation;

    private Integer retentionDays;
    private LocalDateTime retentionStartsAt;
    private LocalDateTime retentionEndsAt;
    private LocalDateTime maturedAt;
    private LocalDateTime expirationAt;
    private LocalDateTime createdAt;

    private boolean availableForRedemption;
    private boolean hasReferralProgress;
}

