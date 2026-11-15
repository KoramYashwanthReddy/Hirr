package com.hyrrapp.modules.support.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityPostureSummaryDto {

    private double securityScore;
    private String postureStatus; // HARDENED, ACCEPTABLE, DEGRADED
    private long totalFindingsCount;
    private long remediatedFindingsCount;
    private long verifiedFindingsCount;
    private long criticalAlertsCount;
    private long highAlertsCount;
    private long mediumAlertsCount;
    private long totalAuditViolationsBlocked;

    private boolean activeTenancyEnforcement;
    private boolean antiIdorProtection;
    private boolean formulaInjectionNeutralization;
    private boolean auditorZeroMutationGuard;

    private Map<String, Long> eventsByType;
    private Instant evaluatedAt;
}

