package com.hyrrapp.modules.billing.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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
