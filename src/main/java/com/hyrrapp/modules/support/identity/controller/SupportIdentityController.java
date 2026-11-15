package com.hyrrapp.modules.support.identity.controller;

import com.hyrrapp.modules.support.identity.dto.*;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/identity")
@RequiredArgsConstructor
public class SupportIdentityController {

    private final SupportIdentityService supportIdentityService;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadIdentity()")
    public ResponseEntity<SupportIdentitySummaryDto> getSummary() {
        return ResponseEntity.ok(supportIdentityService.getSummary());
    }

    @GetMapping("/roles")
    @PreAuthorize("@supportSecurity.canReadIdentity()")
    public ResponseEntity<List<SupportRoleCatalogDto>> getRolesCatalog() {
        return ResponseEntity.ok(supportIdentityService.getRolesCatalog());
    }

    @GetMapping("/assignments")
    @PreAuthorize("@supportSecurity.canReadIdentity()")
    public ResponseEntity<List<SupportRoleAssignmentDto>> getAssignments(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String scopeType) {
        return ResponseEntity.ok(supportIdentityService.getAssignments(status, role, scopeType));
    }

    @GetMapping("/assignments/{assignmentId}")
    @PreAuthorize("@supportSecurity.canReadIdentity()")
    public ResponseEntity<SupportRoleAssignmentDto> getAssignmentById(@PathVariable String assignmentId) {
        return supportIdentityService.getAssignmentById(assignmentId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/assignments")
    @PreAuthorize("@supportSecurity.canManageIdentity()")
    public ResponseEntity<SupportRoleAssignmentDto> createAssignment(
            @Valid @RequestBody CreateSupportAssignmentRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "ADMIN_OPERATOR";
        return ResponseEntity.ok(supportIdentityService.createAssignment(request, actor));
    }

    @PutMapping("/assignments/{assignmentId}/status")
    @PreAuthorize("@supportSecurity.canManageIdentity()")
    public ResponseEntity<SupportRoleAssignmentDto> updateAssignmentStatus(
            @PathVariable String assignmentId,
            @Valid @RequestBody UpdateSupportAssignmentStatusRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "ADMIN_OPERATOR";
        return supportIdentityService.updateAssignmentStatus(assignmentId, request, actor)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/assignments/{assignmentId}/audit")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<List<SupportRoleAuditLogDto>> getAuditHistory(@PathVariable String assignmentId) {
        return ResponseEntity.ok(supportIdentityService.getAuditHistory(assignmentId));
    }
}

