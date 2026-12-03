package com.hyrrapp.modules.cache.distributed.controller;

import com.hyrrapp.modules.cache.distributed.dto.*;
import com.hyrrapp.modules.cache.distributed.service.CrossServiceCacheInvalidationService;
import com.hyrrapp.modules.cache.distributed.service.DistributedCacheManagerService;
import com.hyrrapp.modules.cache.distributed.service.DistributedCachePolicyService;
import com.hyrrapp.modules.cache.distributed.service.RedisOutagePolicyCoordinator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/cache/distributed", "/api/super-admin/cache/distributed"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminDistributedCacheController {

    private final DistributedCacheManagerService cacheManagerService;
    private final DistributedCachePolicyService policyService;
    private final CrossServiceCacheInvalidationService invalidationService;
    private final RedisOutagePolicyCoordinator outagePolicyCoordinator;

    @GetMapping("/metrics")
    public ResponseEntity<DistributedCacheMetricsDto> getMetrics() {
        return ResponseEntity.ok(cacheManagerService.getDistributedCacheMetrics());
    }

    @GetMapping("/policies")
    public ResponseEntity<List<DistributedCachePolicyDto>> getPolicies() {
        return ResponseEntity.ok(policyService.getAllPolicies());
    }

    @PostMapping("/evict")
    public ResponseEntity<Map<String, Object>> evictTargeted(
            @Valid @RequestBody TargetedEvictionRequest request,
            Authentication authentication
    ) {
        String actor = (authentication != null) ? authentication.getName() : "super-admin";
        request.setActorEmail(actor);

        boolean success = cacheManagerService.evictTargeted(request);

        Map<String, Object> response = new HashMap<>();
        response.put("status", success ? "SUCCESS" : "ERROR");
        response.put("namespace", request.getNamespace());
        response.put("dryRun", request.isDryRun());
        response.put("reason", request.getReason());
        response.put("actor", actor);
        response.put("message", success ? "Targeted eviction executed successfully" : "Targeted eviction failed");

        return ResponseEntity.ok(response);
    }

    @GetMapping("/invalidations/failures")
    public ResponseEntity<List<CacheInvalidationEventDto>> getFailedInvalidations() {
        return ResponseEntity.ok(invalidationService.getFailedInvalidations());
    }

    @GetMapping("/invalidations/recent")
    public ResponseEntity<List<CacheInvalidationEventDto>> getRecentInvalidations() {
        return ResponseEntity.ok(invalidationService.getRecentInvalidations());
    }

    @PostMapping("/invalidations/{id}/retry")
    public ResponseEntity<CacheInvalidationEventDto> retryInvalidation(@PathVariable Long id) {
        return ResponseEntity.ok(invalidationService.retryInvalidation(id));
    }

    @PostMapping("/invalidations/retry-all")
    public ResponseEntity<Map<String, Object>> retryAllFailed(@RequestParam(defaultValue = "3") int maxRetries) {
        int retried = invalidationService.retryAllFailed(maxRetries);
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "SUCCESS");
        resp.put("retriedCount", retried);
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/policies/{namespace}/status")
    public ResponseEntity<DistributedCachePolicyDto> updatePolicyStatus(
            @PathVariable String namespace,
            @RequestParam String status
    ) {
        return ResponseEntity.ok(policyService.setPolicyStatus(namespace, status));
    }

    @GetMapping("/outage-policies")
    public ResponseEntity<Map<String, String>> getOutagePolicies() {
        return ResponseEntity.ok(outagePolicyCoordinator.getOutagePoliciesSummary());
    }
}

