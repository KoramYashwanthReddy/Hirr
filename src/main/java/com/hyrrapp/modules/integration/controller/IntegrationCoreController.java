package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.service.IntegrationProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/integrations")
@RequiredArgsConstructor
public class IntegrationCoreController {

    private final IntegrationProviderService providerService;
    private final IntegrationInstanceService instanceService;
    private final com.hyrrapp.modules.integration.service.IntegrationOwnershipService ownershipService;

    // ==========================================
    // 1. PROVIDER DEFINITION CATALOG ENDPOINTS
    // ==========================================

    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<List<IntegrationProviderDto>>> listProviders(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) IntegrationCategory category,
            @RequestParam(required = false) IntegrationScope scope) {

        validatePrincipal(principal);
        List<IntegrationProviderDto> providers = providerService.listProviders(principal, category, scope);
        return ResponseEntity.ok(ApiResponse.success("Integration providers retrieved successfully", providers));
    }

    @GetMapping("/providers/{providerId}")
    public ResponseEntity<ApiResponse<IntegrationProviderDto>> getProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerId) {

        validatePrincipal(principal);
        IntegrationProviderDto provider = providerService.getProviderByProviderId(providerId);
        return ResponseEntity.ok(ApiResponse.success("Integration provider retrieved successfully", provider));
    }

    // ==========================================
    // 2. INTEGRATION INSTANCE ENDPOINTS
    // ==========================================

    @GetMapping("/instances")
    public ResponseEntity<ApiResponse<List<IntegrationInstanceDto>>> listInstances(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) IntegrationScope scope,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String providerId,
            @RequestParam(required = false) IntegrationLifecycleState status) {

        validatePrincipal(principal);
        List<IntegrationInstanceDto> instances = instanceService.listInstances(principal, scope, companyId, providerId, status);
        return ResponseEntity.ok(ApiResponse.success("Integration instances retrieved successfully", instances));
    }

    @GetMapping("/instances/{id}")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> getInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        IntegrationInstanceDto instance = instanceService.getInstanceById(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration instance retrieved successfully", instance));
    }

    @PostMapping("/instances")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> createInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateIntegrationInstanceRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto created = instanceService.createInstance(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Integration instance registered successfully", created));
    }

    @PutMapping("/instances/{id}")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> updateInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateIntegrationInstanceRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.updateInstance(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration instance updated successfully", updated));
    }

    @PatchMapping("/instances/{id}")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> patchInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateIntegrationInstanceRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.updateInstance(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration instance settings updated successfully", updated));
    }

    @PostMapping("/instances/{id}/status")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> changeStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ChangeInstanceStatusRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.changeStatus(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration instance status transitioned successfully", updated));
    }

    @PostMapping("/instances/{id}/validate")
    public ResponseEntity<ApiResponse<IntegrationValidationResultDto>> validateConnection(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        IntegrationValidationResultDto result = instanceService.validateConnection(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration connection validated", result));
    }

    @PostMapping("/instances/{id}/disconnect")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> disconnectInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DisconnectIntegrationRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.disconnectInstance(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration disconnected successfully", updated));
    }

    @PostMapping("/instances/{id}/enable")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> enableInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.enableInstance(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration enabled successfully", updated));
    }

    @PostMapping("/instances/{id}/disable")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> disableInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.disableInstance(principal, id, reason);
        return ResponseEntity.ok(ApiResponse.success("Integration disabled successfully", updated));
    }

    @PostMapping("/instances/{id}/decommission")
    public ResponseEntity<ApiResponse<IntegrationInstanceDto>> decommissionInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody DecommissionIntegrationRequest request) {

        validatePrincipal(principal);
        IntegrationInstanceDto updated = instanceService.decommissionInstance(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration decommissioned successfully", updated));
    }

    @DeleteMapping("/instances/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteInstance(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        instanceService.deleteInstance(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration instance deleted successfully", null));
    }

    @GetMapping("/instances/{id}/activity")
    public ResponseEntity<ApiResponse<List<IntegrationActivityLogDto>>> getInstanceActivity(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        List<IntegrationActivityLogDto> activityLogs = instanceService.getInstanceActivity(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration instance activity logs retrieved successfully", activityLogs));
    }

    // ==========================================
    // 3. OWNERSHIP & TENANT BOUNDARY ENDPOINTS
    // ==========================================

    @GetMapping("/instances/{id}/ownership")
    public ResponseEntity<ApiResponse<IntegrationOwnershipDto>> getOwnershipMetadata(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        IntegrationOwnershipDto ownership = ownershipService.getOwnershipMetadata(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration ownership metadata retrieved successfully", ownership));
    }

    @PostMapping("/instances/{id}/transfer-ownership")
    public ResponseEntity<ApiResponse<IntegrationOwnershipDto>> transferOwnership(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody TransferOwnershipRequest request) {

        validatePrincipal(principal);
        IntegrationOwnershipDto updated = ownershipService.transferOwnership(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Integration ownership transferred successfully", updated));
    }

    @PostMapping("/instances/{id}/verify-ownership")
    public ResponseEntity<ApiResponse<IntegrationOwnershipDto>> verifyOwnership(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        validatePrincipal(principal);
        IntegrationOwnershipDto verified = ownershipService.verifyOwnershipIntegrity(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Integration ownership integrity verified successfully", verified));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Full authentication is required to access integration platform core resources");
        }
    }
}
