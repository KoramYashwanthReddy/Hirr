package com.hyrrapp.modules.support.analytics.forecasting.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.forecasting.dto.*;
import com.hyrrapp.modules.support.analytics.forecasting.service.SupportDemandForecastingService;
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
 * Controller for Module 99 - Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/analytics")
@RequiredArgsConstructor
public class SupportDemandForecastingController {

    private final SupportDemandForecastingService forecastingService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/forecast/demand")
    @PreAuthorize("@supportSecurity.canViewDemandForecast()")
    public ResponseEntity<DemandForecastResponse> getDemandForecast(
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false, defaultValue = "14") int horizonDays,
            @RequestParam(required = false, defaultValue = "DAILY") String interval,
            @RequestParam(required = false, defaultValue = "OVERALL") String dimension,
            @RequestParam(required = false, defaultValue = "MOVING_AVERAGE") String method,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "7") int windowDays) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        DemandForecastRequest request = DemandForecastRequest.builder()
                .startDate(startDate)
                .endDate(endDate)
                .horizonDays(horizonDays)
                .interval(interval)
                .dimension(dimension)
                .method(method)
                .companyId(companyId)
                .windowDays(windowDays)
                .build();
        return ResponseEntity.ok(forecastingService.generateDemandForecast(request, authorizedScope));
    }

    @GetMapping("/forecast/evaluation")
    @PreAuthorize("@supportSecurity.canViewDemandForecast()")
    public ResponseEntity<ForecastEvaluationResponse> evaluateForecast(
            @RequestParam(required = false, defaultValue = "MOVING_AVERAGE") String method,
            @RequestParam(required = false, defaultValue = "7") int horizonDays,
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(forecastingService.evaluateForecast(method, horizonDays, companyId, authorizedScope));
    }

    @GetMapping("/capacity/overview")
    @PreAuthorize("@supportSecurity.canViewCapacityAnalytics()")
    public ResponseEntity<CapacityOverviewResponse> getCapacityOverview(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "14") int horizonDays) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(forecastingService.getCapacityOverview(companyId, horizonDays, authorizedScope));
    }

    @PostMapping("/capacity/scenarios")
    @PreAuthorize("@supportSecurity.canRunCapacityScenarios()")
    public ResponseEntity<CapacityScenarioResponse> simulateCapacityScenario(
            @RequestBody CapacityScenarioRequest request) {

        String authorizedScope = resolveAuthorizedScope(request != null ? request.getCompanyId() : null);
        return ResponseEntity.ok(forecastingService.simulateCapacityScenario(request, authorizedScope));
    }

    @GetMapping("/capacity/imbalance")
    @PreAuthorize("@supportSecurity.canViewCapacityAnalytics()")
    public ResponseEntity<WorkloadImbalanceDto> getWorkloadImbalance(
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(forecastingService.getWorkloadImbalance(companyId, authorizedScope));
    }

    @GetMapping("/recurring-issues")
    @PreAuthorize("@supportSecurity.canViewRecurringProblemAnalytics()")
    public ResponseEntity<RecurringProblemAnalyticsDto> getRecurringIssues(
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(forecastingService.getRecurringProblemAnalytics(companyId, authorizedScope));
    }

    @GetMapping("/recurring-issues/candidates")
    @PreAuthorize("@supportSecurity.canViewRecurringProblemAnalytics()")
    public ResponseEntity<RecurringProblemAnalyticsDto> getCandidateIssueGroups(
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(forecastingService.getRecurringProblemAnalytics(companyId, authorizedScope));
    }

    @PostMapping("/recurring-issues/candidates/review")
    @PreAuthorize("@supportSecurity.canReviewCandidateProblems()")
    public ResponseEntity<CandidateGroupReviewResponse> reviewCandidateGroup(
            @RequestBody CandidateGroupReviewRequest request) {

        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedScope(request != null ? request.getCompanyId() : null);
        return ResponseEntity.ok(forecastingService.reviewCandidateGroup(request, principal, authorizedScope));
    }

    @GetMapping("/forecast/metric-definitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ForecastingMetricDefinitionDto>> getMetricDefinitions() {
        return ResponseEntity.ok(forecastingService.getMetricDefinitions());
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
            throw new AccessDeniedException("Cross-tenant forecasting and capacity analytics access denied.");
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
}

