package com.hyrrapp.modules.integration.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionPreviewResponse {
    private String policyCategory;
    private int retentionDays;
    private LocalDateTime cutoffDate;
    private long eligibleRecordCount;
    private long legalHoldPreservedCount;
    private LocalDateTime earliestEligibleTimestamp;
    private LocalDateTime latestEligibleTimestamp;
}
