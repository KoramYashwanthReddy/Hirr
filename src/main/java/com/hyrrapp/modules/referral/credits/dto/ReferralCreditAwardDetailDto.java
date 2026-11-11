package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralCreditAwardDetailDto {

    private Long id;
    private String creditAwardReference;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long referralSubmissionId;
    private Long referrerUserId;
    private Long candidateUserId;
    private Long accountPositionId;
    private String recipientWalletReference;
    private HirrCreditAccountType accountType;
    private HirrCreditSourceType sourceType;
    private String sourceEligibilityType;
    private Long sourceEligibilityId;
    private RewardMilestone qualifyingMilestone;
    private RewardUnitType rewardUnitType;
    private BigDecimal creditQuantity;
    private BigDecimal availableCreditQuantity;
    private BigDecimal redeemedCreditQuantity;
    private BigDecimal reversedCreditQuantity;
    private BigDecimal expiredCreditQuantity;
    private BigDecimal unrecoveredCreditQuantity;
    private CreditRewardLifecycleState lifecycleState;
    private CreditAwardEligibilityStatus eligibilityStatus;
    private CreditRewardApprovalStatus approvalStatus;
    private CreditAwardIssuanceStatus issuanceStatus;
    private Long approvedByUserId;
    private LocalDateTime approvedAt;
    private String rejectionReason;
    private String ledgerTransactionReference;
    private Integer retentionDays;
    private LocalDateTime retentionStartsAt;
    private LocalDateTime retentionEndsAt;
    private LocalDateTime maturedAt;
    private LocalDateTime expirationAt;
    private LocalDateTime cancelledOrReversedAt;
    private boolean fraudInvestigationOpen;
    private boolean fraudConfirmed;
    private Long policyId;
    private String policyReference;
    private Integer policyVersion;
    private String sourceEventId;
    private String idempotencyKey;
    private boolean idempotentReplay;
    private LocalDateTime eligibilityEvaluatedAt;
    private LocalDateTime issuedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

