package com.hyrrapp.modules.referral.compensation.dto;

import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationDecisionResultDto {

    private String compensationReference;

    private Long companyId;

    private Long campaignId;

    private Long referralSubmissionId;

    private Long beneficiaryUserId;

    private Long earlyTerminationId;

    private Long allocationId;

    private Long payableId;

    private CompensationImpactDecisionOutcome decisionOutcome;

    private TerminationCompensationStatus status;

    private Long originalJournalId;

    private String originalJournalNumber;

    private Long compensatingJournalId;

    private String compensatingJournalNumber;

    private BigDecimal grossAmount;

    private BigDecimal netPayableAmount;

    private BigDecimal taxWithheldAmount;

    private BigDecimal platformCommissionAmount;

    private String currency;

    private Boolean budgetRestored;

    private BigDecimal restoredBudgetAmount;

    private String creditAwardReference;

    private String creditReversalTransactionReference;

    private BigDecimal creditReversedQuantity;

    private String creditReversalDisposition;

    private String decisionExplanation;

    private LocalDateTime processedAt;
}

