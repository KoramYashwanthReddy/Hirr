package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.service.EnvironmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/environments", "/api/system-admin/environments", "/api/super-admin/environments"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminEnvironmentController {

    private final EnvironmentService environmentService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EnvironmentResponse>>> getEnvironments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        EnvironmentStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = EnvironmentStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        Sort.Direction direction = "DESC".equalsIgnoreCase(sortDirection) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<EnvironmentResponse> pageResult = environmentService.getEnvironments(statusEnum, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Environments retrieved successfully", PageResponse.of(pageResult, r -> r)));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<List<EnvironmentResponse>>> getAllActiveEnvironments() {
        List<EnvironmentResponse> environments = environmentService.getAllActiveEnvironments();
        return ResponseEntity.ok(ApiResponse.success("Active environments retrieved successfully", environments));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<EnvironmentStatsResponse>> getStats() {
        EnvironmentStatsResponse stats = environmentService.getStats();
        return ResponseEntity.ok(ApiResponse.success("Environment statistics retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EnvironmentResponse>> getEnvironmentById(@PathVariable Long id) {
        EnvironmentResponse response = environmentService.getEnvironmentById(id);
        return ResponseEntity.ok(ApiResponse.success("Environment retrieved successfully", response));
    }

    @GetMapping("/key/{key}")
    public ResponseEntity<ApiResponse<EnvironmentResponse>> getEnvironmentByKey(@PathVariable String key) {
        EnvironmentResponse response = environmentService.getEnvironmentByKey(key);
        return ResponseEntity.ok(ApiResponse.success("Environment retrieved successfully", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EnvironmentResponse>> createEnvironment(
            @Valid @RequestBody CreateEnvironmentRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        EnvironmentResponse response = environmentService.createEnvironment(request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Environment created successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EnvironmentResponse>> updateEnvironment(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEnvironmentRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        EnvironmentResponse response = environmentService.updateEnvironment(id, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Environment updated successfully", response));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<EnvironmentResponse>> updateEnvironmentStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        String statusStr = body.get("status");
        if (statusStr == null || statusStr.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Status is required"));
        }

        EnvironmentStatus newStatus = EnvironmentStatus.valueOf(statusStr.trim().toUpperCase());
        EnvironmentResponse response = environmentService.updateEnvironmentStatus(id, newStatus, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Environment status updated successfully", response));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<EnvironmentResponse>> archiveEnvironment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        EnvironmentResponse response = environmentService.archiveEnvironment(id, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Environment archived successfully", response));
    }

    @GetMapping("/{id}/features")
    public ResponseEntity<ApiResponse<PageResponse<FeatureEnvironmentConfigResponse>>> getFeatureConfigsForEnvironment(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        Pageable pageable = PageRequest.of(page, size);
        Page<FeatureEnvironmentConfigResponse> pageResult = environmentService.getFeatureConfigsForEnvironment(id, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Feature configurations retrieved successfully", PageResponse.of(pageResult, r -> r)));
    }

    @GetMapping("/{id}/features/{featureId}")
    public ResponseEntity<ApiResponse<FeatureEnvironmentConfigResponse>> getFeatureConfigForEnvironment(
            @PathVariable Long id,
            @PathVariable Long featureId
    ) {
        FeatureEnvironmentConfigResponse response = environmentService.getFeatureConfigForEnvironment(id, featureId);
        return ResponseEntity.ok(ApiResponse.success("Feature configuration retrieved successfully", response));
    }

    @PatchMapping("/{id}/features/{featureId}")
    public ResponseEntity<ApiResponse<FeatureEnvironmentConfigResponse>> updateFeatureEnvironmentConfig(
            @PathVariable Long id,
            @PathVariable Long featureId,
            @Valid @RequestBody UpdateFeatureEnvironmentConfigRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin
    ) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        Long actorId = currentSuperAdmin != null ? currentSuperAdmin.getId() : null;

        FeatureEnvironmentConfigResponse response = environmentService.updateFeatureEnvironmentConfig(
                id, featureId, request, actorId, actorEmail
        );
        return ResponseEntity.ok(ApiResponse.success("Feature environment configuration updated successfully", response));
    }
}
