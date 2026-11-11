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
public class ReferralCreditAwardDto {

    private Long id;
    private String creditAwardReference;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long referralSubmissionId;
    private Long referrerUserId;
    private Long candidateUserId;
    private Long accountPositionId;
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
    private Integer retentionDays;
    private LocalDateTime retentionStartsAt;
    private LocalDateTime retentionEndsAt;
    private LocalDateTime maturedAt;
    private LocalDateTime expirationAt;
    private LocalDateTime cancelledOrReversedAt;
    private CreditReversalDisposition reversalDisposition;
    private CreditReversalReasonType reversalReasonType;
    private String reversalReasonNotes;
    private boolean fraudInvestigationOpen;
    private boolean fraudConfirmed;
    private Long policyId;
    private String policyReference;
    private Integer policyVersion;
    private Long monetaryAllocationId;
    private Long monetaryPayableId;
    private String monetaryCorrelationRef;
    private String sourceEventId;
    private String idempotencyKey;
    private String latestTransactionReference;
    private String ledgerTransactionReference;
    private String recipientWalletReference;
    private CreditAwardEligibilityStatus eligibilityStatus;
    private CreditRewardApprovalStatus approvalStatus;
    private Long approvedByUserId;
    private LocalDateTime approvedAt;
    private String rejectionReason;
    private LocalDateTime eligibilityEvaluatedAt;
    private CreditAwardIssuanceStatus issuanceStatus;
    private LocalDateTime issuedAt;
    private boolean idempotentReplay;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

