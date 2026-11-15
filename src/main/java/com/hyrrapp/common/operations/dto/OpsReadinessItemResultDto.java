package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsReadinessItemResultEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsReadinessItemResultDto {
    private String resultId;
    private String assessmentId;
    private String itemId;
    private String outcome;
    private String evidenceReference;
    private String evidenceHash;
    private String verifiedBy;
    private Instant verifiedAt;
    private String notes;
    private String justification;
    private Instant createdAt;

    public static OpsReadinessItemResultDto fromEntity(OpsReadinessItemResultEntity entity) {
        if (entity == null) return null;
        return OpsReadinessItemResultDto.builder()
                .resultId(entity.getResultId())
                .assessmentId(entity.getAssessment() != null ? entity.getAssessment().getAssessmentId() : null)
                .itemId(entity.getItemId())
                .outcome(entity.getOutcome())
                .evidenceReference(entity.getEvidenceReference())
                .evidenceHash(entity.getEvidenceHash())
                .verifiedBy(entity.getVerifiedBy())
                .verifiedAt(entity.getVerifiedAt())
                .notes(entity.getNotes())
                .justification(entity.getJustification())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

