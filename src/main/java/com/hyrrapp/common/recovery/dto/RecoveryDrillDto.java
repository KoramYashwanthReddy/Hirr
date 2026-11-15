package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryDrillDto {
    private String drillId;
    private String planId;
    private String drillType;
    private String status;
    private String startedAt;
    private String completedAt;
    private Integer measuredDurationSeconds;
    private String selectedRecoveryPoint;
    private Boolean rpoMet;
    private Boolean rtoMet;
    private Boolean schemaVerified;
    private Boolean dataIntegrityVerified;
    private String operator;
    private String approver;
    private String diagnosticLog;
}

