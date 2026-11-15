package com.hyrrapp.modules.support.analytics.performance.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.performance.dto.*;
import com.hyrrapp.modules.support.analytics.performance.service.SupportPerformanceAnalyticsService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/analytics")
@RequiredArgsConstructor
public class SupportPerformanceAnalyticsController {

    private final SupportPerformanceAnalyticsService performanceAnalyticsService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/agents/performance")
    @PreAuthorize("@supportSecurity.canViewAgentPerformance()")
    public ResponseEntity<List<AgentPerformanceDto>> getAgentPerformance(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getAgentPerformance(filter, search, authorizedScope));
    }

    @GetMapping("/agents/{agentId}")
    @PreAuthorize("@supportSecurity.canViewAgentPerformance()")
    public ResponseEntity<AgentDetailPerformanceDto> getAgentDetail(
            @PathVariable Long agentId,
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getAgentDetail(agentId, filter, authorizedScope));
    }

    @GetMapping("/teams/performance")
    @PreAuthorize("@supportSecurity.canViewTeamPerformance()")
    public ResponseEntity<List<TeamPerformanceDto>> getTeamPerformance(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getTeamPerformance(filter, authorizedScope));
    }

    @GetMapping("/teams/{teamId}")
    @PreAuthorize("@supportSecurity.canViewTeamPerformance()")
    public ResponseEntity<TeamDetailPerformanceDto> getTeamDetail(
            @PathVariable String teamId,
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getTeamDetail(teamId, filter, authorizedScope));
    }

    @GetMapping("/queues/performance")
    @PreAuthorize("@supportSecurity.canViewQueuePerformance()")
    public ResponseEntity<List<QueuePerformanceDto>> getQueuePerformance(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getQueuePerformance(filter, authorizedScope));
    }

    @GetMapping("/queues/{queueId}")
    @PreAuthorize("@supportSecurity.canViewQueuePerformance()")
    public ResponseEntity<QueueDetailPerformanceDto> getQueueDetail(
            @PathVariable String queueId,
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getQueueDetail(queueId, filter, authorizedScope));
    }

    @GetMapping("/departments/performance")
    @PreAuthorize("@supportSecurity.canViewDepartmentPerformance()")
    public ResponseEntity<List<DepartmentPerformanceDto>> getDepartmentPerformance(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getDepartmentPerformance(filter, authorizedScope));
    }

    @GetMapping("/departments/{departmentId}")
    @PreAuthorize("@supportSecurity.canViewDepartmentPerformance()")
    public ResponseEntity<DepartmentDetailPerformanceDto> getDepartmentDetail(
            @PathVariable String departmentId,
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(performanceAnalyticsService.getDepartmentDetail(departmentId, filter, authorizedScope));
    }

    @GetMapping("/performance/comparison")
    @PreAuthorize("@supportSecurity.canViewPerformanceComparison()")
    public ResponseEntity<PerformanceComparisonResponse> comparePerformance(
            @RequestParam(defaultValue = "AGENT") String entityType,
            @RequestParam(required = false) List<String> entityIds,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        PerformanceComparisonRequest request = PerformanceComparisonRequest.builder()
                .entityType(entityType)
                .entityIds(entityIds)
                .preset(preset)
                .startDate(startDate)
                .endDate(endDate)
                .companyId(companyId)
                .timezone(timezone)
                .build();
        return ResponseEntity.ok(performanceAnalyticsService.comparePerformance(request, authorizedScope));
    }

    @GetMapping("/performance/metric-definitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<PerformanceMetricDefinitionDto>> getPerformanceMetricDefinitions() {
        return ResponseEntity.ok(performanceAnalyticsService.getPerformanceMetricDefinitions());
    }

    // =========================================================================
    // Private Helpers
    // =========================================================================

    private String resolveAuthorizedScope(String requestedCompanyId) {
        if (supportSecurity.canViewGlobalSupportAnalytics()) {
            return "GLOBAL";
        }
        UserPrincipal principal = resolvePrincipal();
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        String userScope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (userScope == null || userScope.isBlank()) {
            throw new AccessDeniedException("No company scope assigned.");
        }
        if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(userScope)) {
            throw new AccessDeniedException("Cross-tenant performance analytics access denied.");
        }
        return userScope;
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }

    private AnalyticsFilterRequest buildFilter(String preset, Instant startDate, Instant endDate, String companyId, String timezone) {
        return AnalyticsFilterRequest.builder()
                .preset(preset != null ? preset : "LAST_30_DAYS")
                .startDate(startDate)
                .endDate(endDate)
                .companyId(companyId)
                .timezone(timezone != null ? timezone : "UTC")
                .interval("DAILY")
                .build();
    }
}

