package com.hyrrapp.modules.referral.escrow.dto;

import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.RewardType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardEscrowAllocationDto {

    private Long id;
    private String allocationReference;
    private Long companyId;
    private Long campaignId;
    private Long referralSubmissionId;
    private Long rewardEligibilityId;
    private RewardType rewardType;
    private Long beneficiaryUserId;
    private Long reservationId;
    private String reservationReference;
    private String rewardObligationReference;
    private BigDecimal grossAmount;
    private BigDecimal platformFeeAmount;
    private BigDecimal withholdingTaxAmount;
    private BigDecimal netPayableAmount;
    private String currency;
    private EscrowAllocationStatus status;
    private Integer bountyRuleVersion;
    private Integer taxPolicyVersion;
    private String taxClassificationReference;
    private Long ledgerJournalId;
    private String ledgerJournalNumber;
    private String idempotencyKey;
    private String sourceEventId;
    private String correlationId;
    private String allocationReason;
    private LocalDateTime allocatedAt;
    private LocalDateTime createdAt;
    private ReferralPendingPayableDto pendingPayable;
}

