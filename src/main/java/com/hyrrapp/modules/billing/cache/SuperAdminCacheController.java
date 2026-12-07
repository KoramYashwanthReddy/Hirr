package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/cache")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminCacheController {

    private final SubscriptionCacheService subscriptionCacheService;
    private final CacheInvalidationAuditRepository invalidationAuditRepository;

    @GetMapping("/metrics")
    public ResponseEntity<CacheMetricsDto> getMetrics() {
        return ResponseEntity.ok(subscriptionCacheService.getMetrics());
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCacheStats() {
        CacheMetricsDto metrics = subscriptionCacheService.getMetrics();
        boolean redisAvailable = subscriptionCacheService.isRedisAvailable();
        List<Map<String, Object>> keyPrefixes = new ArrayList<>();
        if (metrics.getCurrentGenerations() != null) {
            for (Map.Entry<String, Long> entry : metrics.getCurrentGenerations().entrySet()) {
                Map<String, Object> prefixEntry = new LinkedHashMap<>();
                prefixEntry.put("prefix", entry.getKey());
                prefixEntry.put("count", entry.getValue());
                keyPrefixes.add(prefixEntry);
            }
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("status", redisAvailable ? "CONNECTED" : "FALLBACK_LOCAL");
        stats.put("usedMemoryBytes", 0L);
        stats.put("totalKeys", (long) keyPrefixes.size());
        stats.put("hitRatio", metrics.getHitRatio());
        stats.put("connectedClients", redisAvailable ? 1 : 0);
        stats.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000L);
        stats.put("keyPrefixes", keyPrefixes);
        return ResponseEntity.ok(ApiResponse.success("Cache cluster statistics retrieved", stats));
    }

    @PostMapping("/clear")
    public ResponseEntity<ApiResponse<Map<String, Object>>> clearPrefix(
            @RequestBody(required = false) Map<String, String> request,
            Authentication authentication
    ) {
        String actor = (authentication != null) ? authentication.getName() : "admin";
        String prefix = request != null ? request.get("prefix") : null;
        if (prefix != null && !prefix.isBlank()) {
            try {
                CacheCategory category = CacheCategory.valueOf(prefix.trim().toUpperCase(Locale.ROOT));
                subscriptionCacheService.invalidateCategory(category, "Manual cache clear by administrator", actor);
            } catch (IllegalArgumentException ex) {
                subscriptionCacheService.invalidateCatalog("Manual cache clear by administrator (" + prefix + ")", actor);
            }
        } else {
            for (CacheCategory category : CacheCategory.values()) {
                subscriptionCacheService.invalidateCategory(category, "Manual full cache clear by administrator", actor);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cleared", true);
        result.put("prefix", prefix);
        result.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(ApiResponse.success("Cache cleared successfully", result));
    }

    @GetMapping("/policies")
    public ResponseEntity<List<CachePolicy>> getPolicies() {
        return ResponseEntity.ok(subscriptionCacheService.getPolicies());
    }

    @PostMapping("/refresh/plans")
    public ResponseEntity<Map<String, Object>> refreshPlanCatalog(Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "admin";
        subscriptionCacheService.invalidateCatalog("Manual refresh by administrator", actor);

        Map<String, Object> response = new HashMap<>();
        response.put("status", "SUCCESS");
        response.put("message", "Published plan catalog cache invalidated and refreshed across all instances");
        response.put("newGeneration", subscriptionCacheService.getGeneration(CacheCategory.PLAN_CATALOG));
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/invalidate/{category}")
    public ResponseEntity<Map<String, Object>> invalidateCategory(
            @PathVariable String category,
            @RequestParam(required = false, defaultValue = "Manual administrative invalidation") String reason,
            Authentication authentication
    ) {
        String actor = (authentication != null) ? authentication.getName() : "admin";
        try {
            CacheCategory cat = CacheCategory.valueOf(category.trim().toUpperCase(Locale.ROOT));
            subscriptionCacheService.invalidateCategory(cat, reason, actor);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "SUCCESS");
            response.put("category", cat.name());
            response.put("newGeneration", subscriptionCacheService.getGeneration(cat));
            response.put("message", "Cache category " + cat.name() + " invalidated successfully");
            response.put("timestamp", LocalDateTime.now());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException ex) {
            Map<String, Object> error = new HashMap<>();
            error.put("status", "ERROR");
            error.put("message", "Invalid cache category: " + category + ". Valid categories: " + Arrays.toString(CacheCategory.values()));
            return ResponseEntity.badRequest().body(error);
        }
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<Map<String, Object>> getDiagnostics() {
        Map<String, Object> diagnostics = new LinkedHashMap<>();
        diagnostics.put("redisOperational", subscriptionCacheService.isRedisAvailable());
        diagnostics.put("metrics", subscriptionCacheService.getMetrics());

        Map<String, Long> generations = new LinkedHashMap<>();
        for (CacheCategory cat : CacheCategory.values()) {
            generations.put(cat.name(), subscriptionCacheService.getGeneration(cat));
        }
        diagnostics.put("generations", generations);

        List<CacheInvalidationAuditEntity> recentAudits = invalidationAuditRepository.findTop20ByOrderByCreatedAtDesc();
        diagnostics.put("recentInvalidations", recentAudits);
        diagnostics.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(diagnostics);
    }

    @PostMapping("/metrics/reset")
    public ResponseEntity<Map<String, Object>> resetMetrics() {
        subscriptionCacheService.resetMetrics();
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SUCCESS");
        response.put("message", "Cache operational metrics reset successfully");
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(response);
    }
}
