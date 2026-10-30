package com.hyrrapp.modules.recruitment.consistency.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Summary telemetry returned from a distributed reconciliation sweep (Module 31).
 */
@Data
@Builder
public class ReconciliationSummaryDto {
    private Long companyId;
    private long totalChecked;
    private long consistentCount;
    private long discrepanciesDetected;
    private long reconciledCount;
    private long failedCount;
    private long manualInterventionCount;
    private List<ReconciliationDiscrepancyDto> discrepancies;
    private LocalDateTime timestamp;
}

