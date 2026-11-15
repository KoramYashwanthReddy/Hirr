package com.hyrrapp.modules.support.analytics.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.*;
import com.hyrrapp.modules.support.analytics.service.SupportAnalyticsService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
public class SupportAnalyticsController {

    private final SupportAnalyticsService analyticsService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<OperationalOverviewDto> getOperationalOverview(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, status, priority, category, channel, companyId, timezone, null, null, null);
        return ResponseEntity.ok(analyticsService.getOperationalOverview(filter, authorizedScope));
    }

    @GetMapping("/ticket-trends")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<TicketVolumeTrendDto> getTicketTrends(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false, defaultValue = "DAILY") String interval,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, status, priority, category, channel, companyId, timezone, interval, null, null);
        return ResponseEntity.ok(analyticsService.getTicketVolumeTrends(filter, interval, authorizedScope));
    }

    @GetMapping("/backlog")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<BacklogAnalyticsDto> getBacklogAnalytics(
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(null, null, null, null, priority, category, channel, companyId, null, null, null, null);
        return ResponseEntity.ok(analyticsService.getBacklogAnalytics(filter, authorizedScope));
    }

    @GetMapping("/resolution")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<ResolutionAnalyticsDto> getResolutionAnalytics(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, null, priority, category, channel, companyId, timezone, null, null, null);
        return ResponseEntity.ok(analyticsService.getResolutionAnalytics(filter, authorizedScope));
    }

    @GetMapping("/distributions")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<DistributionBreakdownDto> getDistributions(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, null, null, null, null, companyId, timezone, null, null, null);
        return ResponseEntity.ok(analyticsService.getDistributions(filter, authorizedScope));
    }

    @GetMapping("/reports/tickets")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<TicketReportPageResponse> getDetailedTicketReport(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, status, priority, category, channel, companyId, timezone, null, page, size);
        return ResponseEntity.ok(analyticsService.getDetailedTicketReport(filter, authorizedScope));
    }

    @GetMapping("/metric-definitions")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or isAuthenticated()")
    public ResponseEntity<List<MetricDefinitionDto>> getMetricDefinitions() {
        return ResponseEntity.ok(analyticsService.getMetricDefinitions());
    }

    @GetMapping("/metadata")
    @PreAuthorize("@supportSecurity.canViewGlobalSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<AnalyticsMetadataDto> getReportingMetadata(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, null, null, null, null, companyId, timezone, null, null, null);
        return ResponseEntity.ok(analyticsService.getReportingMetadata(filter, authorizedScope));
    }

    @GetMapping("/export/csv")
    @PreAuthorize("@supportSecurity.canExportSupportAnalytics() or (@supportSecurity.canViewCompanySupportAnalytics(#companyId))")
    public ResponseEntity<byte[]> exportOperationalReportCsv(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone,
            HttpServletRequest request) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        UserPrincipal principal = resolvePrincipal();
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorEmail = principal != null ? principal.getEmail() : "system@hyrrapp.com";
        String clientIp = request != null ? request.getRemoteAddr() : "127.0.0.1";

        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, status, priority, category, channel, companyId, timezone, null, null, null);
        byte[] csvBytes = analyticsService.exportOperationalReportCsv(filter, authorizedScope, actorId, actorEmail, clientIp);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"support-analytics-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    // =========================================================================
    // Private Security & Filter Builders
    // =========================================================================

    private String resolveAuthorizedScope(String requestedCompanyId) {
        if (supportSecurity.canViewGlobalSupportAnalytics()) {
            return "GLOBAL";
        }
        UserPrincipal principal = resolvePrincipal();
        if (principal == null) {
            throw new AccessDeniedException("Authentication required for support analytics.");
        }
        String userScope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (userScope == null || userScope.isBlank()) {
            throw new AccessDeniedException("No authorized company scope found for user.");
        }
        if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(userScope)) {
            throw new AccessDeniedException("Cross-tenant analytics access denied.");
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

    private AnalyticsFilterRequest buildFilter(
            String preset, Instant startDate, Instant endDate,
            String status, String priority, String category, String channel,
            String companyId, String timezone, String interval,
            Integer page, Integer size) {

        return AnalyticsFilterRequest.builder()
                .preset(preset != null ? preset : "LAST_30_DAYS")
                .startDate(startDate)
                .endDate(endDate)
                .status(status)
                .priority(priority)
                .category(category)
                .channel(channel)
                .companyId(companyId)
                .timezone(timezone != null ? timezone : "UTC")
                .interval(interval != null ? interval : "DAILY")
                .page(page != null ? page : 0)
                .size(size != null ? size : 20)
                .build();
    }
}

