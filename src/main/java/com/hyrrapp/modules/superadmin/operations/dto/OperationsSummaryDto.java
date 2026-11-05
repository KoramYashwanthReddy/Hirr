package com.hyrrapp.modules.superadmin.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationsSummaryDto {
    private String systemStatus; // HEALTHY, DEGRADED, CRITICAL
    private long totalIncidentsCount;
    private long openIncidentsCount;
    private long criticalIncidentsCount;
    private long pendingConfigurationApprovals;
    private long recentAuditEventsCount;
    private boolean globalKillSwitchActive;
    private boolean maintenanceModeActive;
    private LocalDateTime timestamp;
}

