package com.hyrrapp.modules.recruitment.consistency.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Health and operational status of distributed workflows across recruitment boundaries (Module 31).
 */
@Data
@Builder
public class DistributedWorkflowHealthDto {
    private String status;
    private long activeSagasCount;
    private long stalledSagasCount;
    private long reconciliationRequiredCount;
    private long quarantinedInboxCount;
    private long manualInterventionCount;
    private LocalDateTime lastReconciliationSweep;
    private Map<String, Long> metricsBreakdown;
    private LocalDateTime timestamp;
}

