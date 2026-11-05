package com.hyrrapp.search.cache;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Platform Administration Controller for HUSP Search Cache Management (Module 43).
 *
 * <p>Protected by Spring Security: requires {@code ROLE_ADMIN}, {@code ROLE_SUPERADMIN}, or {@code ROLE_SUPER_ADMIN}.
 * Provides endpoints for inspecting cache hit/miss/eviction metrics, checking multi-tier health,
 * and performing targeted domain/tenant evictions or emergency global cache purges.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/cache")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchCacheAdminController {

    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final SearchCacheProperties cacheProperties;

    /**
     * Inspect cache performance metrics, hit/miss rates, tier breakdown, and operational status.
     */
    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMetrics(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("enabled", cacheProperties.isEnabled());
        response.put("redisEnabled", cacheProperties.isRedisEnabled());
        response.put("defaultTtlSeconds", cacheProperties.getDefaultTtlSeconds());
        response.put("facetsTtlSeconds", cacheProperties.getFacetsTtlSeconds());
        response.put("maxL1Entries", cacheProperties.getMaxL1Entries());

        if (cacheService != null) {
            SearchCacheMetrics metrics = cacheService.getMetrics();
            Map<String, Object> metricsMap = new LinkedHashMap<>();
            metricsMap.put("hits", metrics.getHits());
            metricsMap.put("misses", metrics.getMisses());
            metricsMap.put("puts", metrics.getPuts());
            metricsMap.put("evictions", metrics.getEvictions());
            metricsMap.put("l1Hits", metrics.getL1Hits());
            metricsMap.put("l2Hits", metrics.getL2Hits());
            metricsMap.put("fallbacks", metrics.getFallbacks());
            metricsMap.put("serializationErrors", metrics.getSerializationErrors());
            metricsMap.put("hitRate", metrics.getHitRate());

            response.put("metrics", metricsMap);
            response.put("l1EstimatedSize", cacheService.getL1Size());
            response.put("operational", true);
        } else {
            response.put("operational", false);
            response.put("reason", "SearchCacheService not configured or active");
        }

        return ResponseEntity.ok(ApiResponse.success("Search cache metrics retrieved successfully", response));
    }

    /**
     * Evict cached queries and facets for a specific domain and optional tenant.
     */
    @PostMapping("/evict")
    public ResponseEntity<ApiResponse<Map<String, Object>>> evictDomain(
            @RequestParam("domain") String domain,
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        log.info("Admin cache eviction requested by actor={} for domain={}, tenantId={}", actor, domain, tenantId);

        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("domain", domain);
        result.put("tenantId", tenantId);

        if (cacheService != null) {
            cacheService.evictByDomain(domain, tenantId);
            result.put("status", "EVICTED");
        } else {
            result.put("status", "SKIPPED_NO_CACHE_SERVICE");
        }

        return ResponseEntity.ok(ApiResponse.success("Domain cache evicted successfully", result));
    }

    /**
     * Emergency purge of all cached searches, facets, and typeahead queries across L1 and L2 tiers.
     */
    @PostMapping("/clear")
    public ResponseEntity<ApiResponse<Map<String, Object>>> clearAll(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        log.warn("Global search cache purge initiated by actor={}", actor);

        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        Map<String, Object> result = new LinkedHashMap<>();

        if (cacheService != null) {
            cacheService.clearAll();
            result.put("status", "CLEARED");
            result.put("clearedAtEpochMs", System.currentTimeMillis());
        } else {
            result.put("status", "SKIPPED_NO_CACHE_SERVICE");
        }

        return ResponseEntity.ok(ApiResponse.success("Search cache cleared successfully across all tiers", result));
    }
}

