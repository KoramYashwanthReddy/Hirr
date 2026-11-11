package com.hyrrapp.modules.referral.superadmin.fraud.dto;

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
public class CaseEvidenceDossierDto {

    private String caseReference;
    private Long companyId;
    private String subjectType;
    private String subjectId;
    private String priority;
    private String status;
    private Integer riskScore;
    private String riskCategory;

    private ReferralEvidenceDto referralEvidence;
    private RewardEligibilityEvidenceDto rewardEligibilityEvidence;
    private List<LedgerTransactionEvidenceDto> ledgerTransactions;
    private List<AttributionConflictEvidenceDto> attributionConflicts;
    private List<QuarantineDefectEvidenceDto> quarantineDefects;
    private List<RecoveryCaseEvidenceDto> recoveryCases;
    private List<DetectedRiskSignalDto> detectedRiskSignals;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReferralEvidenceDto {
        private Long referralId;
        private Long companyId;
        private Long campaignId;
        private String campaignCode;
        private Long jobId;
        private String candidateMaskedName; // Anonymized, e.g. "Candidate #101"
        private String submissionStatus;
        private String lifecycleStatus;
        private String eligibilityStatus;
        private LocalDateTime submittedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RewardEligibilityEvidenceDto {
        private Long rewardEligibilityId;
        private String rewardStatus;
        private BigDecimal bountyAmount;
        private String currency;
        private Boolean isHired;
        private Boolean isProbationPassed;
        private Boolean earlyResigned;
        private LocalDateTime hiredAt;
        private LocalDateTime resignationDate;
        private String qualificationNotes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LedgerTransactionEvidenceDto {
        private String transactionReference;
        private String transactionType;
        private BigDecimal creditQuantity;
        private String unit; // "HC"
        private Long accountPositionId;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttributionConflictEvidenceDto {
        private Long conflictId;
        private String classification;
        private String status;
        private Long existingReferrerUserId;
        private Long competingReferrerUserId;
        private Long competingTokenId;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuarantineDefectEvidenceDto {
        private String quarantineUuid;
        private String defectCategory;
        private String defectDescription;
        private String remediationStatus;
        private LocalDateTime quarantinedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryCaseEvidenceDto {
        private String caseReference;
        private String workflowType;
        private String recoveryState;
        private BigDecimal expectedCredits;
        private String failureClassification;
        private String lastFailureCode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DetectedRiskSignalDto {
        private String signalCode;
        private String title;
        private String description;
        private String severity; // LOW, MEDIUM, HIGH, CRITICAL
        private String neutralLabel; // "Needs Review", "Potential Duplicate", etc.
        private String authoritativeSource;
        private String detectedCondition;
    }
}

