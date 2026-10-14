package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/company/feature-analytics")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CompanyFeatureAnalyticsController {

    private final FeatureAnalyticsService analyticsService;
    private final CompanyMemberRepository companyMemberRepository;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<FeatureAnalyticsSummaryResponse>> getCompanySummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long companyId = resolveAuthenticatedCompanyId(currentUser);
        FeatureAnalyticsSummaryResponse summary = analyticsService.getSummary(start, end, environmentKey, companyId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @GetMapping("/timeseries")
    public ResponseEntity<ApiResponse<List<EvaluationTimeSeriesPointResponse>>> getCompanyTimeSeries(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(defaultValue = "AUTO") String granularity,
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String environmentKey,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long companyId = resolveAuthenticatedCompanyId(currentUser);
        List<EvaluationTimeSeriesPointResponse> points = analyticsService.getTimeSeries(start, end, granularity, featureKey, environmentKey, companyId);
        return ResponseEntity.ok(ApiResponse.success(points));
    }

    @GetMapping("/top-features")
    public ResponseEntity<ApiResponse<List<TopFeatureMetricResponse>>> getCompanyTopFeatures(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long companyId = resolveAuthenticatedCompanyId(currentUser);
        List<TopFeatureMetricResponse> top = analyticsService.getTopFeatures(start, end, environmentKey, companyId, limit);
        return ResponseEntity.ok(ApiResponse.success(top));
    }

    private Long resolveAuthenticatedCompanyId(UserPrincipal currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new UnauthorizedException("Authentication required to access company feature analytics");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId());
        if (memberships.isEmpty() || memberships.get(0).getCompany() == null) {
            throw new UnauthorizedException("User is not associated with an authorized company");
        }

        return memberships.get(0).getCompany().getId();
    }
}
