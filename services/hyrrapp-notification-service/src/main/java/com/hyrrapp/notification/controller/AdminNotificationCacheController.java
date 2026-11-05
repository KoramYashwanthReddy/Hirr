package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.redis.NotificationCacheService;
import com.hyrrapp.notification.redis.NotificationDistributedLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Module 37: Admin Controller for Redis Cache, Invalidation & Distributed Lock Operations.
 * Provides operators with cache telemetry, on-demand invalidation, and lock inspection.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/observability/cache", "/api/v1/admin/observability/cache"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
public class AdminNotificationCacheController {

    private final NotificationCacheService cacheService;
    private final NotificationDistributedLockService lockService;

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCacheStats() {
        Map<String, Object> stats = cacheService.getCacheStats();
        return ResponseEntity.ok(ApiResponse.success("Cache statistics retrieved", stats));
    }

    @PostMapping("/evict")
    public ResponseEntity<ApiResponse<Map<String, Object>>> evictCache(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "ALL") String target) {

        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("tenantId", tenantId);
        result.put("target", target);

        if (userId != null) {
            switch (target.toUpperCase()) {
                case "PREFERENCES" -> cacheService.evictPreferences(userId, tenantId);
                case "UNREAD" -> cacheService.evictUnreadCount(userId, tenantId);
                default -> cacheService.evictAllForUser(userId, tenantId);
            }
            result.put("evicted", true);
            log.info("Admin evicted cache [target={}, userId={}, tenantId={}]", target, userId, tenantId);
        } else {
            result.put("evicted", false);
            result.put("message", "userId parameter is required for cache eviction");
        }

        return ResponseEntity.ok(ApiResponse.success("Cache eviction completed", result));
    }

    @GetMapping("/lock-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLockStatus(
            @RequestParam String domain,
            @RequestParam String resourceId) {

        boolean isHeld = lockService.isLockHeld(domain, resourceId);
        Map<String, Object> status = new HashMap<>();
        status.put("domain", domain);
        status.put("resourceId", resourceId);
        status.put("isHeld", isHeld);

        return ResponseEntity.ok(ApiResponse.success("Distributed lock status evaluated", status));
    }
}

