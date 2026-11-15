package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryReadinessSummaryDto {
    private String overallReadiness; // READY, DEGRADED, NOT_READY
    private Long totalPolicies;
    private Long activePolicies;
    private Long verifiedRecoveryPointsCount;
    private Double rpoComplianceRate;
    private Double rtoComplianceRate;
    private String lastBackupExecutionTime;
    private String lastVerifiedDrillTime;
    private List<String> activeRecoveryGaps;
    private List<BackupExecutionDto> recentExecutions;
    private List<RecoveryDrillDto> recentDrills;
}

