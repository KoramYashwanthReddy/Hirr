package com.hyrrapp.modules.support.authorization.controller;

import com.hyrrapp.modules.support.authorization.dto.*;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/authorization")
@RequiredArgsConstructor
public class SupportAuthorizationController {

    private final SupportAuthorizationService authorizationService;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<SupportAuthorizationSummaryDto> getSummary() {
        return ResponseEntity.ok(authorizationService.getSummary());
    }

    @GetMapping("/permissions")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<List<PermissionDto>> getRegisteredPermissions() {
        return ResponseEntity.ok(authorizationService.getRegisteredPermissions());
    }

    @GetMapping("/matrix")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<List<RolePermissionMatrixDto>> getRolePermissionMatrix() {
        return ResponseEntity.ok(authorizationService.getRolePermissionMatrix());
    }

    @GetMapping("/scopes")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<List<ScopeDefinitionDto>> getSupportedScopes() {
        return ResponseEntity.ok(authorizationService.getSupportedScopes());
    }

    @GetMapping("/denials")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<List<AccessDenialLogDto>> getRecentAccessDenials() {
        return ResponseEntity.ok(authorizationService.getRecentAccessDenials());
    }

    @GetMapping("/effective-permissions/{userId}")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<List<String>> getEffectivePermissions(@PathVariable Long userId) {
        return ResponseEntity.ok(authorizationService.getEffectivePermissions(userId));
    }

    @PostMapping("/simulate")
    @PreAuthorize("@supportSecurity.canReadAuthorization()")
    public ResponseEntity<AuthorizationSimulationResult> simulate(
            @Valid @RequestBody AuthorizationSimulationRequest request) {
        return ResponseEntity.ok(authorizationService.simulate(request));
    }

    @PostMapping("/cache/evict")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<Map<String, Object>> evictCache(@RequestParam(required = false) Long userId) {
        authorizationService.invalidateUserCache(userId);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "message", userId != null
                        ? "Evicted decision cache for user " + userId
                        : "Evicted entire authorization decision cache"
        ));
    }
}

