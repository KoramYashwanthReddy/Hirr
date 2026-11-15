package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsRiskEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRiskDto {
    private String riskId;
    private String title;
    private String description;
    private String severity;
    private String status;
    private String ownerEmail;
    private Instant targetResolutionDate;
    private String mitigationPlan;
    private Instant createdAt;
    private Instant updatedAt;

    public static OpsRiskDto fromEntity(OpsRiskEntity entity) {
        if (entity == null) return null;
        return OpsRiskDto.builder()
                .riskId(entity.getRiskId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .ownerEmail(entity.getOwnerEmail())
                .targetResolutionDate(entity.getTargetResolutionDate())
                .mitigationPlan(entity.getMitigationPlan())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
