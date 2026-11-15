package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractDashboardSummaryDto {
    private long totalApiContracts;
    private long activeApiContracts;
    private long totalEventContracts;
    private long activeEventContracts;
    private long totalVerifications;
    private long passedVerifications;
    private long breakingChangesDetected;
    private long activeBaselines;
    private double verificationPassRatePercent;
}

