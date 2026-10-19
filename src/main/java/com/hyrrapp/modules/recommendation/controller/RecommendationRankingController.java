package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.*;
import com.hyrrapp.modules.recommendation.service.UnifiedRecommendationRankingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller for Module 21: Unified Recommendation Ranking & Scoring Engine.
 * Exposes evaluation, strategy inspection, and ranking configuration management endpoints.
 */
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.auth.entity.Role;
import org.springframework.security.access.AccessDeniedException;

@RestController
@RequestMapping("/api/v1/recommendations/ranking")
@RequiredArgsConstructor
@Slf4j
public class RecommendationRankingController {

    private final UnifiedRecommendationRankingService rankingService;
    private final RecommendationSecurityValidator securityValidator;

    /**
     * Evaluates, normalizes, and deterministically ranks candidate recommendation items.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<PageResponse<RankedResult<Object>>>> evaluateAndRank(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RankingEvaluationRequest request,
            @RequestParam(required = false) Long companyId
    ) {
        RankingContext context = RankingContext.builder()
                .principal(principal)
                .companyId(companyId)
                .sortBy(request.getSortBy())
                .sortDirection(request.getSortDirection())
                .build();

        PageResponse<RankedResult<Object>> result = rankingService.rank(
                request.getItems(),
                context,
                request.getPage(),
                request.getSize()
        );

        return ResponseEntity.ok(ApiResponse.success("Recommendations ranked successfully", result));
    }

    /**
     * Retrieves current effective ranking weights, thresholds, and strategy configuration.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<RankingConfigDto>> getRankingConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        }
        RankingConfigDto config = rankingService.getRankingConfig(companyId);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    /**
     * Updates tenant-specific or global ranking weights and parameters.
     * Restricted strictly to administrative roles.
     */
    @PutMapping("/config")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RankingConfigDto>> updateRankingConfig(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RankingConfigDto request
    ) {
        RankingConfigDto updated = rankingService.updateRankingConfig(principal, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Ranking configuration updated successfully", updated));
    }

    /**
     * Lists all available ranking strategies and supported semantics.
     */
    @GetMapping("/strategies")
    public ResponseEntity<ApiResponse<List<RankingStrategyInfoDto>>> getAvailableStrategies() {
        List<RankingStrategyInfoDto> strategies = rankingService.getAvailableStrategies();
        return ResponseEntity.ok(ApiResponse.success(strategies));
    }

    /**
     * Evicts cached ranking configurations and results.
     */
    @PostMapping("/cache/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> clearRankingCache(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        } else if (principal == null || (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only platform administrators can clear global ranking cache");
        }
        rankingService.invalidateRankingCache(companyId);
        return ResponseEntity.ok(ApiResponse.success("Ranking cache evicted successfully", null));
    }
}
