package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogStatsResponse {
    private long totalEvents;
    private long successCount;
    private long failureCount;
    private long criticalCount;
    private Map<String, Long> eventsByAction;
    private Map<String, Long> eventsBySeverity;
    private boolean integrityChainValid;
    private long verifiedChainLength;
}
