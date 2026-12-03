package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.*;
import com.hyrrapp.common.policy.enforcement.entity.DiscrepancyAuditEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementDiscrepancyEntity;
import com.hyrrapp.common.policy.enforcement.parity.EnforcementDiscrepancyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative APIs for Enforcement Discrepancy Registry & Remediation Governance (Part X Section 355).
 */
@RestController
@RequestMapping("/api/v1/iam/enforcement-discrepancies")
@RequiredArgsConstructor
public class EnforcementDiscrepancyController {

    private final EnforcementDiscrepancyService discrepancyService;
    private final EnforcementDtoMapper mapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<DiscrepancyDto>>> list(
            @RequestParam(required = false) String domainId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mapper.authorizeDiagnosticScope(tenantId, principal);
        List<DiscrepancyDto> list = discrepancyService.listDiscrepancies(domainId, tenantId).stream()
                .map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Enforcement discrepancies retrieved", list));
    }

    @GetMapping("/{discrepancyId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<DiscrepancyDto>> get(
            @PathVariable String discrepancyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementDiscrepancyEntity entity = discrepancyService.requireDiscrepancy(discrepancyId);
        mapper.authorizeDiagnosticScope(entity.getCompanyId(), principal);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy details retrieved", mapper.toDto(entity)));
    }

    @GetMapping("/{discrepancyId}/history")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<DiscrepancyAuditEntity>>> history(@PathVariable String discrepancyId) {
        return ResponseEntity.ok(ApiResponse.success("Discrepancy history retrieved",
                discrepancyService.history(discrepancyId)));
    }

    @PostMapping("/{discrepancyId}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DiscrepancyDto>> assign(
            @PathVariable String discrepancyId,
            @Valid @RequestBody AssignDiscrepancyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementDiscrepancyEntity updated = discrepancyService.assignOwner(
                discrepancyId, request.ownerId(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Discrepancy assigned", mapper.toDto(updated)));
    }

    @PostMapping("/{discrepancyId}/status")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DiscrepancyDto>> updateStatus(
            @PathVariable String discrepancyId,
            @Valid @RequestBody UpdateDiscrepancyStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementDiscrepancyEntity updated = discrepancyService.updateRemediation(
                discrepancyId, request.nextState(), request.remediationEvidence(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Discrepancy remediation status updated", mapper.toDto(updated)));
    }

    @PostMapping("/{discrepancyId}/intentional-difference")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<DiscrepancyDto>> approveIntentionalDifference(
            @PathVariable String discrepancyId,
            @Valid @RequestBody IntentionalDifferenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementDiscrepancyEntity updated = discrepancyService.approveIntentionalDifference(
                discrepancyId, request.justification(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Intentional difference approved", mapper.toDto(updated)));
    }
}
