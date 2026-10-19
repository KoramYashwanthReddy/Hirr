package com.hyrrapp.modules.recommendation.cache.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.cache.dto.RecommendationCacheMetricsDto;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionResult;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheKeyBuilder;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API Operations Controller for Module 28: Redis Recommendation Caching, TTL & Cache Invalidation.
 * Provides cache performance metrics, targeted eviction controls, and key validation diagnostics.
 */
@RestController
@RequestMapping("/api/v1/recommendations/cache")
@RequiredArgsConstructor
@Slf4j
public class RecommendationCacheOperationsController {

    private final RecommendationCacheService cacheService;
    private final RecommendationCacheKeyBuilder keyBuilder;

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RecommendationCacheMetricsDto>> getCacheMetrics() {
        RecommendationCacheMetricsDto metrics = cacheService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Recommendation cache metrics retrieved successfully", metrics));
    }

    @PostMapping("/metrics/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<String>> resetCacheMetrics() {
        cacheService.resetMetrics();
        return ResponseEntity.ok(ApiResponse.success("Recommendation cache metrics reset successfully", "OK"));
    }

    @PostMapping("/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TargetedCacheEvictionResult>> clearTargetedCache(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) TargetedCacheEvictionRequest request
    ) {
        if (request == null) {
            request = new TargetedCacheEvictionRequest();
        }

        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        // Non-superadmins are strictly restricted to their own user scope or tenant scope
        if (!isSuperAdmin) {
            if (request.getUserId() != null && !request.getUserId().equals(principal.getId())) {
                request.setUserId(principal.getId());
            }
        }

        // Prevent accidental global cache wiping: require at least one target scope
        if (request.getUserId() == null && request.getCompanyId() == null &&
                (request.getKeyPrefix() == null || request.getKeyPrefix().isBlank()) &&
                (request.getCategory() == null || "ALL".equalsIgnoreCase(request.getCategory()))) {

            // Default safe fallback: scoped to caller
            request.setUserId(principal.getId());
        }

        TargetedCacheEvictionResult result = cacheService.evictTargeted(request);
        return ResponseEntity.ok(ApiResponse.success("Targeted cache eviction completed", result));
    }

    @GetMapping("/validate-key")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateKey(@RequestParam String key) {
        try {
            boolean valid = keyBuilder.validateKey(key);
            return ResponseEntity.ok(ApiResponse.success("Key validation succeeded", Map.of(
                    "key", key,
                    "valid", valid
            )));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Key validation failed: " + ex.getMessage()));
        }
    }
}
