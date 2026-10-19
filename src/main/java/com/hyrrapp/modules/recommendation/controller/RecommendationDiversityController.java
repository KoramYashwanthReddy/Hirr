package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityConfigDto;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityFilterRequest;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityFilterResponse;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.service.RecommendationDiversityFreshnessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST API Controller for Module 22: Recommendation Diversity, Freshness & Duplicate Suppression Engine.
 * Provides endpoints for filtering, deduplication, diversity configuration, and cache eviction.
 */
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.auth.entity.Role;
import org.springframework.security.access.AccessDeniedException;

@RestController
@RequestMapping("/api/v1/recommendations/diversity")
@RequiredArgsConstructor
@Slf4j
public class RecommendationDiversityController {

    private final RecommendationDiversityFreshnessService diversityFreshnessService;
    private final RecommendationSecurityValidator securityValidator;

    /**
     * Filters, deduplicates, freshness-adjusts, ranks, and diversifies recommendation candidate items.
     */
    @PostMapping("/filter")
    public ResponseEntity<ApiResponse<DiversityFilterResponse<Object>>> filterAndRank(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody DiversityFilterRequest request,
            @RequestParam(required = false) Long companyId
    ) {
        Long resolvedCompanyId = (companyId != null) ? companyId : request.getCompanyId();

        RankingContext context = RankingContext.builder()
                .principal(principal)
                .companyId(resolvedCompanyId)
                .build();

        DiversityFilterResponse<Object> response = diversityFreshnessService.filterAndRank(
                request.getItems(),
                context,
                request.getOverrideConfig(),
                request.getPage(),
                request.getSize()
        );

        return ResponseEntity.ok(ApiResponse.success("Candidates processed and diversified successfully", response));
    }

    /**
     * Retrieves current effective diversity and freshness configuration.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<DiversityConfigDto>> getDiversityConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        }
        DiversityConfigDto config = diversityFreshnessService.getDiversityConfig(companyId);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    /**
     * Updates tenant-specific or global diversity and freshness thresholds.
     */
    @PutMapping("/config")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<DiversityConfigDto>> updateDiversityConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody DiversityConfigDto request
    ) {
        DiversityConfigDto updated = diversityFreshnessService.updateDiversityConfig(principal, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Diversity configuration updated successfully", updated));
    }

    /**
     * Evicts cached diversity and freshness configurations and evaluations.
     */
    @PostMapping("/cache/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> clearDiversityCache(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        } else if (principal == null || (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only platform administrators can clear global diversity cache");
        }
        diversityFreshnessService.invalidateDiversityCache(companyId);
        return ResponseEntity.ok(ApiResponse.success("Diversity cache evicted successfully", null));
    }
}
