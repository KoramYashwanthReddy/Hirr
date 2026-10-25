package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.analytics.*;
import com.hyrrapp.modules.user.service.ProfileAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ProfileAnalyticsController {

    private final ProfileAnalyticsService profileAnalyticsService;

    /**
     * Candidate Profile Health: Private, actionable health evaluation and section breakdown.
     */
    @GetMapping({"/api/v1/profile/analytics/health", "/api/profile/analytics/health"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateProfileHealthDto>> getCandidateProfileHealth(
            @RequestParam(required = false) Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CandidateProfileHealthDto response = profileAnalyticsService.getCandidateProfileHealth(userId, principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate profile health retrieved successfully", response));
    }

    /**
     * Candidate Profile Completeness: Weighted section scores, missing section priorities, and strength tier.
     */
    @GetMapping({"/api/v1/profile/analytics/completeness", "/api/profile/analytics/completeness"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateCompletenessInsightsDto>> getCandidateCompleteness(
            @RequestParam(required = false) Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CandidateCompletenessInsightsDto response = profileAnalyticsService.getCandidateCompleteness(userId, principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate completeness insights retrieved successfully", response));
    }

    /**
     * Profile Optimization Recommendations: Actionable rule-based improvements across sections (Basic & Advanced).
     */
    @GetMapping({"/api/v1/profile/analytics/optimization", "/api/profile/analytics/optimization"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ProfileOptimizationReportDto>> getProfileOptimizationRecommendations(
            @RequestParam(required = false) Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProfileOptimizationReportDto response = profileAnalyticsService.getProfileOptimizationRecommendations(userId, principal);
        return ResponseEntity.ok(ApiResponse.success("Profile optimization recommendations retrieved successfully", response));
    }

    /**
     * Resume & Profile Consistency: Cross-checks uploaded resume document against structured profile records.
     */
    @GetMapping({"/api/v1/profile/analytics/resume-consistency", "/api/profile/analytics/resume-consistency"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeProfileConsistencyDto>> getResumeConsistencyAnalysis(
            @RequestParam(required = false) Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ResumeProfileConsistencyDto response = profileAnalyticsService.getResumeConsistencyAnalysis(userId, principal);
        return ResponseEntity.ok(ApiResponse.success("Resume consistency analysis retrieved successfully", response));
    }

    /**
     * Profile Views Analytics: Who viewed my profile, historical view trends, and recruiter company insights.
     */
    @GetMapping({"/api/v1/profile/analytics/views", "/api/profile/analytics/views"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ProfileViewsAnalyticsDto>> getProfileViewAnalytics(
            @RequestParam(required = false) Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProfileViewsAnalyticsDto response = profileAnalyticsService.getProfileViewAnalytics(userId, principal);
        return ResponseEntity.ok(ApiResponse.success("Profile view analytics retrieved successfully", response));
    }

    /**
     * Profile Historical Trends: Longitudinal completion percentage, health score, and views history.
     */
    @GetMapping({"/api/v1/profile/analytics/history", "/api/profile/analytics/history"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ProfileHistoricalTrendsDto>> getProfileHistoricalTrends(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "30") int days,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProfileHistoricalTrendsDto response = profileAnalyticsService.getProfileHistoricalTrends(userId, principal, days);
        return ResponseEntity.ok(ApiResponse.success("Profile historical trends retrieved successfully", response));
    }

    /**
     * Update Actionable Recommendation Status: Mark a recommendation as ADDRESSED or DISMISSED.
     */
    @PostMapping({"/api/v1/profile/analytics/recommendations/{code}/status", "/api/profile/analytics/recommendations/{code}/status"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> updateRecommendationStatus(
            @PathVariable("code") String code,
            @RequestParam(required = false) Long userId,
            @Valid @RequestBody UpdateRecommendationStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        profileAnalyticsService.updateRecommendationStatus(userId, code, request.getStatus(), principal);
        return ResponseEntity.ok(ApiResponse.success("Recommendation status updated successfully", null));
    }


    /**
     * Recruiter Discovery Insights: Aggregate discoverable talent distribution within company context.
     */
    @GetMapping({"/api/v1/recruiter/analytics/discovery", "/api/recruiter/analytics/discovery"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'HIRING_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruiterDiscoveryAnalyticsDto>> getRecruiterDiscoveryAnalytics(
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String skill,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long effectiveCompanyId = (companyId != null) ? companyId : headerCompanyId;
        RecruiterDiscoveryAnalyticsDto response = profileAnalyticsService.getRecruiterDiscoveryAnalytics(
                effectiveCompanyId, principal, keyword, location, skill);
        return ResponseEntity.ok(ApiResponse.success("Recruiter discovery analytics retrieved successfully", response));
    }

    /**
     * Company Profile Health: Organization profile completeness, branding readiness, and team completion.
     */
    @GetMapping({"/api/v1/company/{companyId}/analytics/profile-health", "/api/company/{companyId}/analytics/profile-health"})
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyProfileHealthDto>> getCompanyProfileHealth(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyProfileHealthDto response = profileAnalyticsService.getCompanyProfileHealth(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Company profile health retrieved successfully", response));
    }

    /**
     * Administrative Profile Health: Platform-wide profile completion and data quality analytics.
     */
    @GetMapping({"/api/v1/admin/analytics/profile-health", "/api/admin/analytics/profile-health"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AdminProfileHealthAnalyticsDto>> getAdminProfileHealth(
            @AuthenticationPrincipal UserPrincipal principal) {
        AdminProfileHealthAnalyticsDto response = profileAnalyticsService.getAdminProfileHealthAnalytics(principal);
        return ResponseEntity.ok(ApiResponse.success("Platform profile health analytics retrieved successfully", response));
    }
}
