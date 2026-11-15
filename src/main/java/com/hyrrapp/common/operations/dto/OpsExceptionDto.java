package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsExceptionEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsExceptionDto {
    private String exceptionId;
    private String assessmentId;
    private String itemId;
    private String reason;
    private String compensatingControls;
    private String residualRisk;
    private String approvedBy;
    private String status;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant updatedAt;

    public static OpsExceptionDto fromEntity(OpsExceptionEntity entity) {
        if (entity == null) return null;
        return OpsExceptionDto.builder()
                .exceptionId(entity.getExceptionId())
                .assessmentId(entity.getAssessmentId())
                .itemId(entity.getItemId())
                .reason(entity.getReason())
                .compensatingControls(entity.getCompensatingControls())
                .residualRisk(entity.getResidualRisk())
                .approvedBy(entity.getApprovedBy())
                .status(entity.getStatus())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
