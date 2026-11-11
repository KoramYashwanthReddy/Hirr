package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.credits.dto.CreditReconciliationFindingDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditLedgerTransactionDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditWalletSummaryDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputeEvidenceDossierDto {

    private String disputeReference;
    private Long referralSubmissionId;
    private String candidateFullName;
    private String candidateEmail;
    private Long jobId;
    private String jobTitle;
    private Long campaignId;
    private String campaignTitle;
    private String referralLifecycleStatus;
    private String referralEligibilityStatus;
    private LocalDateTime referralSubmittedAt;

    private Long creditAwardId;
    private String creditAwardReference;
    private String awardLifecycleState;
    private BigDecimal awardCreditQuantity;
    private String awardQualifyingMilestone;
    private Integer awardPolicyVersion;

    private HirrCreditWalletSummaryDto targetWalletSummary;

    private List<HirrCreditLedgerTransactionDto> relatedLedgerTransactions;

    private List<CreditReconciliationFindingDto> reconciliationFindings;

    private List<DisputeMessageDto> timelineMessages;

    private List<DisputeAuditDto> auditHistory;
}

