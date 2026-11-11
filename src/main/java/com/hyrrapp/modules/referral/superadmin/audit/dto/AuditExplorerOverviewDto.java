package com.hyrrapp.modules.referral.superadmin.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * High-level audit metrics and system integrity overview (Module 88).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditExplorerOverviewDto {

    private Long totalEventsInScope;
    private Long totalPrivilegedActions;
    private Long totalSecurityDeniedEvents;
    private Long totalFinancialEvents;
    private Long totalDisputeEvents;
    private Long totalDistinctActors;
    private LocalDateTime latestEventTimestamp;
    private Map<String, Long> categoryCounts;
    private Map<String, Long> outcomeCounts;
    private List<String> integrityGuarantees;
    private LocalDateTime evaluatedAt;
}

