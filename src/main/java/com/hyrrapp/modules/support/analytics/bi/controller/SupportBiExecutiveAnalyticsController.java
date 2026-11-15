package com.hyrrapp.modules.support.analytics.bi.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.bi.dto.*;
import com.hyrrapp.modules.support.analytics.bi.service.SupportBiExecutiveAnalyticsService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/analytics/bi")
@RequiredArgsConstructor
public class SupportBiExecutiveAnalyticsController {

    private final SupportBiExecutiveAnalyticsService biAnalyticsService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/catalog")
    public ResponseEntity<Map<String, Object>> getCatalog() {
        return ResponseEntity.ok(biAnalyticsService.getCatalog());
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canAccessSupportBiDashboard(#dashboardRole, #companyId)")
    public ResponseEntity<RoleSpecificDashboardDto> getDashboard(
            @RequestParam(required = false, defaultValue = "COMPANY_OWNER_ADMIN") String dashboardRole,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String preset,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false, defaultValue = "UTC") String timezone,
            @RequestParam(required = false, defaultValue = "DAY") String interval,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String queueId,
            @RequestParam(required = false) Long agentId,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false, defaultValue = "true") boolean comparePreviousPeriod) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedCompanyScope(principal, companyId);

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole(dashboardRole)
                .preset(preset)
                .startDate(startDate)
                .endDate(endDate)
                .timezone(timezone)
                .interval(interval)
                .companyId(companyId)
                .departmentId(departmentId)
                .queueId(queueId)
                .agentId(agentId)
                .priority(priority)
                .category(category)
                .status(status)
                .channel(channel)
                .comparePreviousPeriod(comparePreviousPeriod)
                .build();

        return ResponseEntity.ok(biAnalyticsService.getDashboard(filter, principal, authorizedScope));
    }

    @GetMapping("/sla-and-response")
    @PreAuthorize("@supportSecurity.canAccessSupportBiDashboard(#dashboardRole, #companyId)")
    public ResponseEntity<BiSlaAndResponseAnalyticsDto> getSlaAndResponseAnalytics(
            @RequestParam(required = false, defaultValue = "COMPANY_OWNER_ADMIN") String dashboardRole,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String preset,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false, defaultValue = "UTC") String timezone,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String queueId) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedCompanyScope(principal, companyId);

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole(dashboardRole)
                .preset(preset)
                .startDate(startDate)
                .endDate(endDate)
                .timezone(timezone)
                .companyId(companyId)
                .priority(priority)
                .category(category)
                .queueId(queueId)
                .build();

        return ResponseEntity.ok(biAnalyticsService.getSlaAndResponseAnalytics(filter, principal, authorizedScope));
    }

    @GetMapping("/backlog-aging")
    @PreAuthorize("@supportSecurity.canAccessSupportBiDashboard(#dashboardRole, #companyId)")
    public ResponseEntity<BiBacklogAgingDto> getBacklogAgingAnalytics(
            @RequestParam(required = false, defaultValue = "TEAM_LEAD_MANAGER") String dashboardRole,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String queueId) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedCompanyScope(principal, companyId);

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole(dashboardRole)
                .companyId(companyId)
                .priority(priority)
                .category(category)
                .queueId(queueId)
                .build();

        return ResponseEntity.ok(biAnalyticsService.getBacklogAgingAnalytics(filter, principal, authorizedScope));
    }

    @GetMapping("/cross-module-effectiveness")
    @PreAuthorize("@supportSecurity.canAccessSupportBiDashboard(#dashboardRole, #companyId)")
    public ResponseEntity<CrossModuleEffectivenessDto> getCrossModuleEffectiveness(
            @RequestParam(required = false, defaultValue = "COMPANY_OWNER_ADMIN") String dashboardRole,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String preset,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false, defaultValue = "UTC") String timezone,
            @RequestParam(required = false) String companyId) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedCompanyScope(principal, companyId);

        BiAnalyticsFilterRequest filter = BiAnalyticsFilterRequest.builder()
                .dashboardRole(dashboardRole)
                .preset(preset)
                .startDate(startDate)
                .endDate(endDate)
                .timezone(timezone)
                .companyId(companyId)
                .build();

        return ResponseEntity.ok(biAnalyticsService.getCrossModuleEffectiveness(filter, principal, authorizedScope));
    }

    @PostMapping("/exports")
    @PreAuthorize("@supportSecurity.canExportSupportBiAnalytics(#request?.filter?.companyId)")
    public ResponseEntity<BiExportRequestDto.BiExportResponseDto> exportAnalyticsReport(
            @RequestBody BiExportRequestDto request) {

        UserPrincipal principal = resolvePrincipal();
        String reqCompany = request != null && request.getFilter() != null ? request.getFilter().getCompanyId() : null;
        String authorizedScope = resolveAuthorizedCompanyScope(principal, reqCompany);

        return ResponseEntity.ok(biAnalyticsService.exportAnalyticsReport(request, principal, authorizedScope));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurity.canViewSupportBiAuditLedger(#companyId)")
    public ResponseEntity<List<Map<String, Object>>> getAuditLedger(
            @RequestParam(required = false) String companyId) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedCompanyScope(principal, companyId);

        return ResponseEntity.ok(biAnalyticsService.getAuditLedger(principal, authorizedScope));
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }

    private String resolveAuthorizedCompanyScope(UserPrincipal principal, String requestedCompanyId) {
        if (supportSecurity.canViewGlobalSupportAnalytics()) {
            return "GLOBAL";
        }
        if (principal == null) {
            return null;
        }
        String scope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (scope != null && !scope.isBlank()) {
            return scope;
        }
        return requestedCompanyId;
    }
}

