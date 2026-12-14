package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.service.FeatureFlagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/features", "/api/system-admin/features", "/api/super-admin/features", "/api/admin/features", "/api/app/admin/features"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureFlagController {

    private final FeatureFlagService featureFlagService;
    private final com.hyrrapp.modules.featureflag.service.FeatureFlagDiscoveryService featureFlagDiscoveryService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<FeatureCatalogDiscoveryResponse>> discoverFeatureCatalog() {
        return ResponseEntity.ok(ApiResponse.success(
                "Implemented feature catalog discovered successfully",
                featureFlagDiscoveryService.discoverCatalog()
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<FeatureFlagResponse>>> getFeatureFlags(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String owner,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        PageResponse<FeatureFlagResponse> response = featureFlagService.getFeatureFlags(
                page, size, search, category, status, enabled, owner, sortBy, sortDirection
        );
        return ResponseEntity.ok(ApiResponse.success("Feature flags retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<FeatureFlagStatsResponse>> getFeatureFlagStats() {
        FeatureFlagStatsResponse stats = featureFlagService.getFeatureFlagStats();
        return ResponseEntity.ok(ApiResponse.success("Feature flag statistics retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> getFeatureFlagById(@PathVariable Long id) {
        FeatureFlagResponse response = featureFlagService.getFeatureFlagById(id);
        return ResponseEntity.ok(ApiResponse.success("Feature flag retrieved successfully", response));
    }

    @GetMapping("/key/{key}")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> getFeatureFlagByKey(@PathVariable String key) {
        FeatureFlagResponse response = featureFlagService.getFeatureFlagByKey(key);
        return ResponseEntity.ok(ApiResponse.success("Feature flag retrieved successfully", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> createFeatureFlag(
            @Valid @RequestBody CreateFeatureFlagRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        FeatureFlagResponse response = featureFlagService.createFeatureFlag(request, actorEmail, actorId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feature flag created successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> updateFeatureFlag(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFeatureFlagRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        FeatureFlagResponse response = featureFlagService.updateFeatureFlag(id, request, actorEmail, actorId);
        return ResponseEntity.ok(ApiResponse.success("Feature flag updated successfully", response));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> updateFeatureFlagStatus(
            @PathVariable Long id,
            @RequestBody UpdateFeatureFlagStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        FeatureFlagResponse response = featureFlagService.updateFeatureFlagStatus(id, request, actorEmail, actorId);
        return ResponseEntity.ok(ApiResponse.success("Feature flag status updated successfully", response));
    }

    @PutMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> toggleFeatureFlag(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        String requestedStatus = null;
        if (body != null && body.containsKey("status")) {
            requestedStatus = String.valueOf(body.get("status"));
        }

        FeatureFlagResponse response = featureFlagService.toggleFeatureFlag(id, requestedStatus, actorEmail, actorId);
        return ResponseEntity.ok(ApiResponse.success("Feature flag toggled successfully", response));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<FeatureFlagResponse>> archiveFeatureFlag(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        String reason = (body != null) ? body.get("reason") : null;
        FeatureFlagResponse response = featureFlagService.archiveFeatureFlag(id, reason, actorEmail, actorId);
        return ResponseEntity.ok(ApiResponse.success("Feature flag archived successfully", response));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<FeatureFlagHistoryResponse>>> getFeatureFlagHistory(@PathVariable Long id) {
        List<FeatureFlagHistoryResponse> history = featureFlagService.getFeatureFlagHistory(id);
        return ResponseEntity.ok(ApiResponse.success("Feature flag history retrieved successfully", history));
    }
}
