package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.PlatformAsset;
import com.hyrrapp.modules.superadmin.entity.PlatformResetRequest;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Canonical Controller for Module 30: Platform Administration and Governance.
 *
 * Provides centralized administrative control over global platform settings, maintenance mode,
 * operational task execution, asset management, and controlled resets.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/platform", "/api/super-admin/governance"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class CanonicalPlatformGovernanceController {

    private final PlatformGovernanceService governanceService;

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<PlatformSettingsResponse>> getSettings() {
        PlatformSettingsResponse response = governanceService.getPlatformSettings();
        return ResponseEntity.ok(ApiResponse.success("Platform settings retrieved successfully", response));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<PlatformSettingsResponse>> updateSettingsPut(
            @RequestBody UpdatePlatformSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformSettingsResponse response = governanceService.updatePlatformSettings(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Platform settings updated successfully", response));
    }

    @PostMapping("/settings")
    public ResponseEntity<ApiResponse<PlatformSettingsResponse>> updateSettingsPost(
            @RequestBody UpdatePlatformSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformSettingsResponse response = governanceService.updatePlatformSettings(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Platform settings updated successfully", response));
    }

    @GetMapping("/maintenance")
    public ResponseEntity<ApiResponse<PlatformMaintenanceDto>> getMaintenance() {
        PlatformMaintenanceDto response = governanceService.getMaintenanceState();
        return ResponseEntity.ok(ApiResponse.success("Maintenance status retrieved successfully", response));
    }

    @PostMapping("/maintenance/toggle")
    public ResponseEntity<ApiResponse<PlatformMaintenanceDto>> toggleMaintenance(
            @Valid @RequestBody ToggleMaintenanceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformMaintenanceDto response = governanceService.toggleMaintenance(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Maintenance mode state updated successfully", response));
    }

    @PostMapping("/operations/run")
    public ResponseEntity<ApiResponse<PlatformOperationResponseDto>> triggerOperation(
            @Valid @RequestBody TriggerPlatformOperationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformOperationResponseDto response = governanceService.triggerOperation(request, actor);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success("Platform operation initiated successfully", response));
    }

    @GetMapping("/operations")
    public ResponseEntity<ApiResponse<PageResponse<PlatformOperationResponseDto>>> getOperations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<PlatformOperationResponseDto> response = governanceService.getRecentOperations(pageable);
        return ResponseEntity.ok(ApiResponse.success("Platform operations retrieved successfully", response));
    }

    @GetMapping("/operations/{operationRef}")
    public ResponseEntity<ApiResponse<PlatformOperationResponseDto>> getOperationByRef(
            @PathVariable String operationRef) {
        PlatformOperationResponseDto response = governanceService.getOperationByRef(operationRef);
        return ResponseEntity.ok(ApiResponse.success("Platform operation details retrieved successfully", response));
    }

    @PostMapping("/operations/{operationRef}/cancel")
    public ResponseEntity<ApiResponse<PlatformOperationResponseDto>> cancelOperation(
            @PathVariable String operationRef,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformOperationResponseDto response = governanceService.cancelOperation(operationRef, actor);
        return ResponseEntity.ok(ApiResponse.success("Platform operation cancelled successfully", response));
    }

    @GetMapping("/assets")
    public ResponseEntity<ApiResponse<List<PlatformAsset>>> getAssets() {
        List<PlatformAsset> response = governanceService.getAssets();
        return ResponseEntity.ok(ApiResponse.success("Platform assets retrieved successfully", response));
    }

    @PostMapping("/assets")
    public ResponseEntity<ApiResponse<PlatformAsset>> registerAsset(
            @Valid @RequestBody RegisterAssetRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformAsset response = governanceService.registerAsset(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Platform asset registered successfully", response));
    }

    @PostMapping("/reset/request")
    public ResponseEntity<ApiResponse<PlatformResetRequest>> createResetRequest(
            @Valid @RequestBody CreateResetRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformResetRequest response = governanceService.createResetRequest(request, actor);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success("Platform reset request registered for administrative approval", response));
    }

    @GetMapping("/reset/requests")
    public ResponseEntity<ApiResponse<PageResponse<PlatformResetRequest>>> getResetRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<PlatformResetRequest> response = governanceService.getResetRequests(pageable);
        return ResponseEntity.ok(ApiResponse.success("Platform reset requests retrieved successfully", response));
    }
}
