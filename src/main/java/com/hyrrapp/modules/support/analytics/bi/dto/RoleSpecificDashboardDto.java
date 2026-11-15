package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleSpecificDashboardDto {

    private String dashboardRole; // AGENT, TEAM_LEAD_MANAGER, COMPANY_OWNER_ADMIN, PLATFORM_ADMIN
    private String roleDisplayName;
    private String effectiveCompanyScope;
    private Long agentScopeUserId;

    private Instant timeWindowStart;
    private Instant timeWindowEnd;
    private Instant previousWindowStart;
    private Instant previousWindowEnd;
    private String timezone;

    private String cacheKey;
    private boolean cacheHit;
    private Instant generatedAt;

    private List<BiKpiValueDto> kpis;
    private BiSlaAndResponseAnalyticsDto slaAndResponse;
    private BiBacklogAgingDto backlogAging;
    private CrossModuleEffectivenessDto crossModuleEffectiveness;

    private List<Map<String, Object>> volumeTrendSeries;
    private List<Map<String, Object>> queueAndDepartmentBreakdown;
    private List<Map<String, Object>> agentWorkloadBreakdown;
    private List<Map<String, Object>> tenantAggregateBenchmarks; // Only populated for PLATFORM_ADMIN
    private Map<String, Object> dataQualitySummary;
}

