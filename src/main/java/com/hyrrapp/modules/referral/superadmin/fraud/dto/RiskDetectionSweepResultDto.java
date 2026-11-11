package com.hyrrapp.modules.referral.superadmin.fraud.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskDetectionSweepResultDto {
    private long scannedReferralsCount;
    private long flaggedAnomaliesCount;
    private long newCasesCreatedCount;
    private long existingCasesSkippedCount;
    private String summary;
    private Map<String, Long> detectedSignalsSummary;
}

