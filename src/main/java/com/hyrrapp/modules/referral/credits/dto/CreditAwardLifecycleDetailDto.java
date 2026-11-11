package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Detailed timeline and status DTO for a credit award's maturation and expiration lifecycle.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditAwardLifecycleDetailDto {

    private String creditAwardReference;
    private Long companyId;
    private Long referrerUserId;
    private Long candidateUserId;
    private Long referralSubmissionId;
    private RewardMilestone qualifyingMilestone;
    private HirrCreditAccountType accountType;
    private String recipientWalletReference;

    private BigDecimal creditQuantity;
    private BigDecimal availableCreditQuantity;
    private BigDecimal redeemedCreditQuantity;
    private BigDecimal expiredCreditQuantity;

    private CreditRewardLifecycleState lifecycleState;
    private CreditRewardApprovalStatus approvalStatus;

    private Integer retentionDays;
    private LocalDateTime retentionStartsAt;
    private LocalDateTime retentionEndsAt;
    private boolean retentionPeriodSatisfied;

    private LocalDateTime maturedAt;
    private LocalDateTime maturationProcessedAt;
    private String maturationTxReference;

    private LocalDateTime expirationAt;
    private LocalDateTime expirationProcessedAt;
    private String expirationTxReference;
    private boolean expirationPeriodReached;

    private boolean fraudInvestigationOpen;
    private boolean fraudConfirmed;
    private String lifecycleFailureReason;
    private Integer lifecycleAttemptCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

