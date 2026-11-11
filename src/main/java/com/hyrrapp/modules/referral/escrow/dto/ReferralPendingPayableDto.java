package com.hyrrapp.modules.referral.escrow.dto;

import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralPendingPayableDto {

    private Long id;
    private String payableReference;
    private Long allocationId;
    private Long companyId;
    private Long campaignId;
    private Long beneficiaryUserId;
    private Long referralSubmissionId;
    private String rewardObligationReference;
    private BigDecimal grossAmount;
    private BigDecimal taxWithheldAmount;
    private BigDecimal netPayableAmount;
    private String currency;
    private PendingPayableStatus status;
    private Integer retentionDays;
    private LocalDateTime maturationDueDate;
    private Long ledgerJournalId;
    private String ledgerJournalNumber;
    private LocalDateTime createdAt;
}

