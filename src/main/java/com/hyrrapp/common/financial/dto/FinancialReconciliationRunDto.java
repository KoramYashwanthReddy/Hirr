package com.hyrrapp.common.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReconciliationRunDto {
    private Long id;
    private String runReference;
    private String provider;
    private Instant periodStart;
    private Instant periodEnd;
    private Integer totalScanned;
    private Integer matchedCount;
    private Integer discrepancyCount;
    private String status;
    private String triggeredBy;
    private Instant createdAt;
    private Instant completedAt;
}

