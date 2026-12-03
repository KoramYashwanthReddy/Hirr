package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.*;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative APIs for Domain Authorization Adapter Registry & Lifecycle (Part X Section 350).
 */
@RestController
@RequestMapping("/api/v1/iam/domain-adapters")
@RequiredArgsConstructor
public class DomainAdapterController {

    private final DomainAdapterRegistryService adapterRegistry;
    private final EnforcementDtoMapper mapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<DomainAdapterDto>>> list() {
        List<DomainAdapterDto> list = adapterRegistry.listAdapters().stream().map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Domain adapters retrieved", list));
    }

    @GetMapping("/{adapterId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DomainAdapterDto>> get(@PathVariable String adapterId) {
        return ResponseEntity.ok(ApiResponse.success("Domain adapter retrieved",
                mapper.toDto(adapterRegistry.getAdapter(adapterId))));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DomainAdapterDto>> register(
            @Valid @RequestBody RegisterAdapterRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        DomainAdapterEntity created = adapterRegistry.registerApprovedAdapterConfiguration(
                request.adapterId(), request.domainId(), request.owningModule(), request.owningService(),
                request.adapterVersion(), request.supportedResources(), request.supportedActions(),
                request.supportedPermissions(), request.requiredContext(), request.supportedObligations(),
                request.supportedModes(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Approved domain adapter configuration registered", mapper.toDto(created)));
    }

    @PostMapping("/{adapterId}/validate-compatibility")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DomainAdapterDto>> validateCompatibility(
            @PathVariable String adapterId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Adapter compatibility validated",
                mapper.toDto(adapterRegistry.validateCompatibility(adapterId, principal.getUsername()))));
    }

    @PostMapping("/{adapterId}/lifecycle")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DomainAdapterDto>> transitionLifecycle(
            @PathVariable String adapterId,
            @Valid @RequestBody TransitionAdapterLifecycleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Adapter lifecycle updated",
                mapper.toDto(adapterRegistry.transitionLifecycle(adapterId, request.targetState(), principal.getUsername()))));
    }

    @PostMapping("/{adapterId}/suspend")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DomainAdapterDto>> suspend(
            @PathVariable String adapterId,
            @Valid @RequestBody SuspendAdapterRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Domain adapter suspended",
                mapper.toDto(adapterRegistry.suspendAdapter(adapterId, request.reason(), principal.getUsername()))));
    }
}
