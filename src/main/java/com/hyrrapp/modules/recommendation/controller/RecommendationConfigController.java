package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationConfigResponse;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationFeatureFlagDto;
import com.hyrrapp.modules.recommendation.dto.config.UpdateRecommendationConfigRequest;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API endpoints managing recommendation engine configuration and feature flags.
 */
@RestController
@RequestMapping("/api/v1/recommendations/config")
@RequiredArgsConstructor
@Slf4j
public class RecommendationConfigController {

    private final RecommendationConfigService configService;

    /**
     * Retrieves effective recommendation configuration.
     * Optional companyId query parameter resolves tenant-specific settings.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<RecommendationConfigResponse>> getEffectiveConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId) {

        RecommendationConfigResponse response = configService.getEffectiveConfig(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Effective recommendation configuration retrieved", response));
    }

    /**
     * Updates global recommendation settings.
     * Restricted to platform administrators (ADMIN / SUPER_ADMIN).
     */
    @PutMapping("/global")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationConfigResponse>> updateGlobalConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateRecommendationConfigRequest request) {

        RecommendationConfigResponse response = configService.updateGlobalConfig(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Global recommendation configuration updated successfully", response));
    }

    /**
     * Retrieves tenant-specific recommendation configuration.
     */
    @GetMapping("/tenant/{companyId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationConfigResponse>> getTenantConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long companyId) {

        RecommendationConfigResponse response = configService.getEffectiveConfig(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Tenant recommendation configuration retrieved", response));
    }

    /**
     * Updates company-specific tenant recommendation settings.
     * Restricted to SUPER_ADMIN, COMPANY_ADMIN, or COMPANY_OWNER.
     */
    @PutMapping("/tenant/{companyId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<RecommendationConfigResponse>> updateTenantConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateRecommendationConfigRequest request) {

        RecommendationConfigResponse response = configService.updateTenantConfig(principal, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Tenant recommendation configuration updated successfully", response));
    }

    /**
     * Lists all recommendation feature flags and their runtime states.
     */
    @GetMapping("/feature-flags")
    public ResponseEntity<ApiResponse<List<RecommendationFeatureFlagDto>>> getFeatureFlags(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId) {

        List<RecommendationFeatureFlagDto> flags = configService.getAvailableFeatureFlags(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Recommendation feature flags retrieved", flags));
    }
}
