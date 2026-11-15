package com.hyrrapp.modules.support.admin.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.admin.dto.*;
import com.hyrrapp.modules.support.admin.service.SupportAdminConfigurationService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/config")
@RequiredArgsConstructor
public class SupportAdminConfigurationController {

    private final SupportAdminConfigurationService adminConfigurationService;
    private final SupportSecurityEvaluator securityEvaluator;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupportAdmin()")
    public ResponseEntity<SupportAdminOverviewDto> getOverview(Authentication authentication) {
        Long userId = extractUserId(authentication);
        String role = extractRole(authentication);
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.getOverview(userId, role, callerScope));
    }

    @GetMapping("/domains")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupportAdmin()")
    public ResponseEntity<List<ConfigurationDomainMetadataDto>> listDomains(Authentication authentication) {
        Long userId = extractUserId(authentication);
        String role = extractRole(authentication);
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.listDomains(userId, role, callerScope));
    }

    @GetMapping("/domains/{domainCode}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupportAdmin()")
    public ResponseEntity<ConfigurationDomainMetadataDto> getDomain(
            @PathVariable SupportConfigurationDomain domainCode,
            Authentication authentication) {
        Long userId = extractUserId(authentication);
        String role = extractRole(authentication);
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.getDomainMetadata(domainCode, userId, role, callerScope));
    }

    @PostMapping("/validate")
    @PreAuthorize("@supportSecurityEvaluator.canValidateSupportConfig()")
    public ResponseEntity<SupportConfigValidationResultDto> validateConfig(
            @Valid @RequestBody SupportConfigValidationRequest request,
            Authentication authentication) {
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "ADMIN";
        String role = extractRole(authentication);
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.validateConfiguration(request, userId, userName, role, callerScope));
    }

    @PostMapping("/operations")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteSupportAdminOperation(#request.domain.name())")
    public ResponseEntity<CentralizedConfigOperationResultDto> executeOperation(
            @Valid @RequestBody CentralizedConfigOperationRequest request,
            Authentication authentication) {
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "ADMIN";
        String role = extractRole(authentication);
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.executeOperation(request, userId, userName, role, callerScope));
    }

    @GetMapping("/audit")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupportAdmin()")
    public ResponseEntity<List<SupportAdminAuditLogDto>> getAuditLogs(
            @RequestParam(required = false) SupportConfigurationDomain domain,
            @RequestParam(required = false) String scopeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(adminConfigurationService.getAuditLogs(domain, scopeId, page, size, callerScope));
    }

    private String resolveCallerScope(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            if (securityEvaluator != null) {
                return securityEvaluator.resolveUserCompanyScope(p.getId());
            }
        }
        return "GLOBAL";
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p.getId();
        }
        return 1L;
    }

    private String extractRole(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()) {
            return authentication.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_SUPPORT_ADMIN";
    }
}

