package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReconciliationRunDto {

    private Long id;
    private String runReference;
    private String triggerMode;
    private String scopeType;
    private Long companyId;
    private String companyName;
    private int walletsScanned;
    private int inconsistenciesDetected;
    private String executionStatus;
    private Long initiatedByUserId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

