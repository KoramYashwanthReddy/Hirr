package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationDiscrepancyDto {
    private Long id;
    private String discrepancyRef;
    private Long runId;
    private DiscrepancyCategory category;
    private DiscrepancySeverity severity;
    private DiscrepancyStatus status;
    private String entityType;
    private Long entityId;
    private Long billingAccountId;
    private String detectionRule;
    private String evidenceSummary;
    private String evidenceDetailsJson;
    private String recommendedAction;
    private boolean autoRepairEligible;
    private int repairAttempts;
    private LocalDateTime lastRepairAttemptAt;
    private String lastRepairError;
    private LocalDateTime resolvedAt;
    private String resolvedBy;
    private String resolutionNotes;
    private String assignedTo;
    private String fingerprint;
    private int occurrenceCount;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private LocalDateTime slaTargetAt;
    private boolean slaBreached;
    private String priority;
    private LocalDateTime suppressedUntil;
    private String suppressionReason;
    private String suppressedBy;
    private String remediationAction;
    private boolean remediationApprovalRequired;
    private String remediationApprovedBy;
    private LocalDateTime remediationApprovedAt;
    private String remediationDryRunJson;
    private String investigationNotesJson;
    private String currency;
    private java.math.BigDecimal amountDiscrepancy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ReconciliationDiscrepancyDto fromEntity(ReconciliationDiscrepancyEntity entity) {
        if (entity == null) return null;
        return ReconciliationDiscrepancyDto.builder()
                .id(entity.getId())
                .discrepancyRef(entity.getDiscrepancyRef())
                .runId(entity.getRunId())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .billingAccountId(entity.getBillingAccountId())
                .detectionRule(entity.getDetectionRule())
                .evidenceSummary(entity.getEvidenceSummary())
                .evidenceDetailsJson(entity.getEvidenceDetailsJson())
                .recommendedAction(entity.getRecommendedAction())
                .autoRepairEligible(entity.isAutoRepairEligible())
                .repairAttempts(entity.getRepairAttempts())
                .lastRepairAttemptAt(entity.getLastRepairAttemptAt())
                .lastRepairError(entity.getLastRepairError())
                .resolvedAt(entity.getResolvedAt())
                .resolvedBy(entity.getResolvedBy())
                .resolutionNotes(entity.getResolutionNotes())
                .assignedTo(entity.getAssignedTo())
                .fingerprint(entity.getFingerprint())
                .occurrenceCount(entity.getOccurrenceCount())
                .firstSeenAt(entity.getFirstSeenAt())
                .lastSeenAt(entity.getLastSeenAt())
                .slaTargetAt(entity.getSlaTargetAt())
                .slaBreached(entity.isSlaBreached() || (entity.getSlaTargetAt() != null && LocalDateTime.now().isAfter(entity.getSlaTargetAt()) && entity.getStatus() != DiscrepancyStatus.RESOLVED && entity.getStatus() != DiscrepancyStatus.FALSE_POSITIVE && entity.getStatus() != DiscrepancyStatus.SUPPRESSED))
                .priority(entity.getPriority())
                .suppressedUntil(entity.getSuppressedUntil())
                .suppressionReason(entity.getSuppressionReason())
                .suppressedBy(entity.getSuppressedBy())
                .remediationAction(entity.getRemediationAction())
                .remediationApprovalRequired(entity.isRemediationApprovalRequired())
                .remediationApprovedBy(entity.getRemediationApprovedBy())
                .remediationApprovedAt(entity.getRemediationApprovedAt())
                .remediationDryRunJson(entity.getRemediationDryRunJson())
                .investigationNotesJson(entity.getInvestigationNotesJson())
                .currency(entity.getCurrency())
                .amountDiscrepancy(entity.getAmountDiscrepancy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
