package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsRunbookEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRunbookDto {
    private String runbookId;
    private String title;
    private String category;
    private String severity;
    private Integer currentVersion;
    private String status;
    private String symptoms;
    private String diagnosticSteps;
    private String remediationSteps;
    private String rollbackSteps;
    private String verificationSteps;
    private String escalationCriteria;
    private String ownerRole;
    private String authorEmail;
    private String approvedBy;
    private Instant approvedAt;
    private String relatedAlertRule;
    private String relatedIncidentCategory;
    private Instant lastExercisedAt;
    private Instant createdAt;
    private Instant updatedAt;

    public static OpsRunbookDto fromEntity(OpsRunbookEntity entity) {
        if (entity == null) return null;
        return OpsRunbookDto.builder()
                .runbookId(entity.getRunbookId())
                .title(entity.getTitle())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .currentVersion(entity.getCurrentVersion())
                .status(entity.getStatus())
                .symptoms(entity.getSymptoms())
                .diagnosticSteps(entity.getDiagnosticSteps())
                .remediationSteps(entity.getRemediationSteps())
                .rollbackSteps(entity.getRollbackSteps())
                .verificationSteps(entity.getVerificationSteps())
                .escalationCriteria(entity.getEscalationCriteria())
                .ownerRole(entity.getOwnerRole())
                .authorEmail(entity.getAuthorEmail())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .relatedAlertRule(entity.getRelatedAlertRule())
                .relatedIncidentCategory(entity.getRelatedIncidentCategory())
                .lastExercisedAt(entity.getLastExercisedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
