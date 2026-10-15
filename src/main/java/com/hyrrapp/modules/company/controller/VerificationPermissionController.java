package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.UserEffectivePermissionsDto;
import com.hyrrapp.modules.company.dto.VerificationPermissionMatrixDto;
import com.hyrrapp.modules.company.entity.VerificationAuditEvent;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/company-verification/permissions", "/api/company-verification/permissions"})
@RequiredArgsConstructor
public class VerificationPermissionController {

    private final VerificationSecurityService securityService;
    private final VerificationAuditEventRepository auditEventRepository;

    /**
     * Retrieves the authoritative effective verification permissions for the authenticated caller.
     * Consumed by frontend guards to render only authorized controls.
     */
    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<UserEffectivePermissionsDto>> getEffectivePermissions(
            @RequestParam(required = false) Long companyId) {
        UserEffectivePermissionsDto dto = securityService.getUserEffectivePermissionsDto(companyId);
        return ResponseEntity.ok(ApiResponse.success("Effective verification permissions retrieved successfully", dto));
    }

    /**
     * Retrieves the canonical verification permission matrix and default mappings.
     */
    @GetMapping("/matrix")
    public ResponseEntity<ApiResponse<VerificationPermissionMatrixDto>> getPermissionMatrix() {
        VerificationPermissionMatrixDto dto = securityService.getPermissionMatrixDto();
        return ResponseEntity.ok(ApiResponse.success("Verification permission matrix retrieved successfully", dto));
    }

    /**
     * Retrieves security and access audit events for compliance review.
     */
    @GetMapping("/security-events")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.security_events.read')")
    public ResponseEntity<ApiResponse<PageResponse<VerificationAuditEvent>>> getSecurityEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, size), Sort.by("createdAt").descending());
        Page<VerificationAuditEvent> events = auditEventRepository.findByStage("SECURITY", pageable);
        return ResponseEntity.ok(ApiResponse.success("Verification security events retrieved successfully", PageResponse.of(events, e -> e)));
    }
}
