package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryObjectiveDto {
    private String objectiveId;
    private String dataCategory;
    private Integer targetRpoMinutes;
    private Integer targetRtoMinutes;
    private String lastVerifiedRecoveryPoint;
    private Integer lastMeasuredRtoSeconds;
    private String rpoComplianceStatus;
    private String rtoComplianceStatus;
    private String criticality;
    private String description;
    private String updatedAt;
}

