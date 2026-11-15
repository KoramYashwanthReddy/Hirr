package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationResultDto {
    private String reconciliationId;
    private String migrationId;
    private int sourceCount;
    private int targetCount;
    private int matchedCount;
    private int discrepancyCount;
    private BigDecimal aggregateSourceTotal;
    private BigDecimal aggregateTargetTotal;
    private String status; // RECONCILED, RECONCILED_WITH_APPROVED_EXCEPTIONS, MISMATCH_FOUND, REQUIRES_REVIEW, INSUFFICIENT_EVIDENCE, BLOCKED
    private String findings;
    private String executedBy;
    private OffsetDateTime executedAt;
    private Boolean isCutoverPermitted;
}

