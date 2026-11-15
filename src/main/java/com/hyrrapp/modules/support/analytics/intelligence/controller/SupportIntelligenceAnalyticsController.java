package com.hyrrapp.modules.support.analytics.intelligence.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.intelligence.dto.*;
import com.hyrrapp.modules.support.analytics.intelligence.service.SupportIntelligenceAnalyticsService;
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

/**
 * Controller for Module 98 - SLA, Resolution, Escalation & Customer Experience Intelligence.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/analytics")
@RequiredArgsConstructor
public class SupportIntelligenceAnalyticsController {

    private final SupportIntelligenceAnalyticsService intelligenceAnalyticsService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/sla/overview")
    @PreAuthorize("@supportSecurity.canViewSlaAnalytics()")
    public ResponseEntity<SlaIntelligenceOverviewDto> getSlaOverview(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getSlaOverview(filter, authorizedScope));
    }

    @GetMapping("/sla/trends")
    @PreAuthorize("@supportSecurity.canViewSlaAnalytics()")
    public ResponseEntity<SlaTrendsResponse> getSlaTrends(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone,
            @RequestParam(required = false, defaultValue = "DAILY") String interval) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getSlaTrends(filter, interval, authorizedScope));
    }

    @GetMapping("/sla/breakdown")
    @PreAuthorize("@supportSecurity.canViewSlaAnalytics()")
    public ResponseEntity<SlaBreakdownResponse> getSlaBreakdown(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getSlaBreakdown(filter, authorizedScope));
    }

    @GetMapping("/resolution/intelligence")
    @PreAuthorize("@supportSecurity.canViewResolutionIntelligence()")
    public ResponseEntity<ResolutionIntelligenceDto> getResolutionIntelligence(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getResolutionIntelligence(filter, authorizedScope));
    }

    @GetMapping("/escalations")
    @PreAuthorize("@supportSecurity.canViewEscalationAnalytics()")
    public ResponseEntity<EscalationIntelligenceDto> getEscalationIntelligence(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getEscalationIntelligence(filter, authorizedScope));
    }

    @GetMapping("/customer-experience/overview")
    @PreAuthorize("@supportSecurity.canViewCustomerExperienceAnalytics()")
    public ResponseEntity<CustomerExperienceOverviewDto> getCustomerExperienceOverview(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getCustomerExperienceOverview(filter, authorizedScope));
    }

    @GetMapping("/customer-experience/trends")
    @PreAuthorize("@supportSecurity.canViewCustomerExperienceAnalytics()")
    public ResponseEntity<CustomerExperienceTrendsResponse> getCustomerExperienceTrends(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone,
            @RequestParam(required = false, defaultValue = "DAILY") String interval) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getCustomerExperienceTrends(filter, interval, authorizedScope));
    }

    @GetMapping("/experience-resolution")
    @PreAuthorize("@supportSecurity.canViewCrossDomainIntelligence()")
    public ResponseEntity<CrossDomainIntelligenceDto> getCrossDomainAnalysis(
            @RequestParam(required = false) String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String timezone) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        AnalyticsFilterRequest filter = buildFilter(preset, startDate, endDate, companyId, timezone);
        return ResponseEntity.ok(intelligenceAnalyticsService.getCrossDomainAnalysis(filter, authorizedScope));
    }

    @GetMapping("/intelligence/metric-definitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<IntelligenceMetricDefinitionDto>> getMetricDefinitions() {
        return ResponseEntity.ok(intelligenceAnalyticsService.getMetricDefinitions());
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
            throw new AccessDeniedException("Cross-tenant intelligence analytics access denied.");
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

