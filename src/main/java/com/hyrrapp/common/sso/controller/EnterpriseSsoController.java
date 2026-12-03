package com.hyrrapp.common.sso.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.sso.dto.*;
import com.hyrrapp.common.sso.service.EnterpriseSsoService;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class EnterpriseSsoController {

    private final EnterpriseSsoService ssoService;

    // Support / Platform SRE endpoints
    @GetMapping({"/api/v1/support/sso/catalog", "/api/v1/company/{companyId}/sso/catalog"})
    public ResponseEntity<ApiResponse<SsoCatalogDto>> getCatalog(@PathVariable(value = "companyId", required = false) Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO catalog retrieved successfully", ssoService.getCatalog()));
    }

    @GetMapping({"/api/v1/support/sso/summary", "/api/v1/company/{companyId}/sso/summary"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR')")
    public ResponseEntity<ApiResponse<SsoSummaryDto>> getSummary(@PathVariable(value = "companyId", required = false) Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO summary metrics retrieved successfully", ssoService.getSummary(companyId)));
    }

    @GetMapping({"/api/v1/support/sso/audit-ledger", "/api/v1/company/{companyId}/sso/audit-ledger"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<SsoAuditLedgerDto>>> getAuditLedger(@PathVariable(value = "companyId", required = false) Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("SSO audit ledger events retrieved successfully", ssoService.getAuditLedger(companyId)));
    }

    // Company Configuration Management
    @GetMapping("/api/v1/company/{companyId}/sso/config")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoConfigurationDto>> getConfig(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("SSO configuration retrieved successfully", ssoService.getConfigByCompany(companyId)));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/config")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoConfigurationDto>> createConfig(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody CreateSsoConfigRequest request,
            Authentication authentication) {
        request.setCompanyId(companyId);
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoConfigurationDto dto = ssoService.createConfig(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO configuration created successfully", dto));
    }

    @PutMapping("/api/v1/company/{companyId}/sso/config/{configId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoConfigurationDto>> updateConfig(
            @PathVariable("companyId") Long companyId,
            @PathVariable("configId") String configId,
            @Valid @RequestBody UpdateSsoConfigRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoConfigurationDto dto = ssoService.updateConfig(configId, request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO configuration updated successfully", dto));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/config/{configId}/validate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoValidationResultDto>> validateConfig(
            @PathVariable("companyId") Long companyId,
            @PathVariable("configId") String configId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoValidationResultDto dto = ssoService.validateConfig(configId, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SSO configuration validation completed", dto));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/config/{configId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoConfigurationDto>> activateConfig(
            @PathVariable("companyId") Long companyId,
            @PathVariable("configId") String configId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoConfigurationDto dto = ssoService.activateConfig(configId, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO configuration activated successfully", dto));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/config/{configId}/enforce")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoConfigurationDto>> updateEnforcement(
            @PathVariable("companyId") Long companyId,
            @PathVariable("configId") String configId,
            @RequestParam("mode") String mode,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoConfigurationDto dto = ssoService.updateEnforcement(configId, mode, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SSO enforcement policy updated successfully", dto));
    }

    // Public Authentication Handshake Endpoints
    @GetMapping("/api/v1/sso/initiate")
    public ResponseEntity<ApiResponse<SsoInitiateResponse>> initiateSso(
            @RequestParam("domain") String domain,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "redirectUri", required = false) String redirectUri) {
        SsoInitiateResponse response = ssoService.initiateSso(domain, companyId, redirectUri);
        return ResponseEntity.ok(ApiResponse.success("OIDC authorization transaction initiated", response));
    }

    @PostMapping("/api/v1/sso/callback")
    public ResponseEntity<ApiResponse<AuthResponse>> processCallback(
            @Valid @RequestBody SsoCallbackRequest request,
            HttpServletRequest servletRequest) {
        String ip = servletRequest.getRemoteAddr();
        AuthResponse response = ssoService.processCallback(request, ip, servletRequest);
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO authentication successful", response));
    }

    // Federated Identities Management
    @GetMapping("/api/v1/company/{companyId}/sso/identities")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR')")
    public ResponseEntity<ApiResponse<List<SsoFederatedIdentityDto>>> listIdentities(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Federated identities retrieved successfully", ssoService.listFederatedIdentities(companyId)));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/identities/{identityId}/unlink")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<String>> unlinkIdentity(
            @PathVariable("companyId") Long companyId,
            @PathVariable("identityId") String identityId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        ssoService.unlinkFederatedIdentity(identityId, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Federated identity unlinked successfully", identityId));
    }

    // Group-to-Role Mappings
    @GetMapping("/api/v1/company/{companyId}/sso/role-mappings")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR')")
    public ResponseEntity<ApiResponse<List<SsoRoleMappingDto>>> listRoleMappings(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("SSO role mappings retrieved successfully", ssoService.listRoleMappings(companyId)));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/role-mappings")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<SsoRoleMappingDto>> createRoleMapping(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody CreateRoleMappingRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        SsoRoleMappingDto dto = ssoService.createRoleMapping(companyId, request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Group-to-role mapping created successfully", dto));
    }

    @DeleteMapping("/api/v1/company/{companyId}/sso/role-mappings/{mappingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<String>> deleteRoleMapping(
            @PathVariable("companyId") Long companyId,
            @PathVariable("mappingId") String mappingId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        ssoService.deleteRoleMapping(mappingId, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Group-to-role mapping removed successfully", mappingId));
    }

    // SCIM 2.0 Enterprise Bearer Credentials Management
    @GetMapping("/api/v1/company/{companyId}/sso/scim-credentials")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR')")
    public ResponseEntity<ApiResponse<List<SsoScimCredentialDto>>> listScimCredentials(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("SCIM credentials retrieved successfully", ssoService.listScimCredentials(companyId)));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/scim-credentials")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<GeneratedScimCredentialResponse>> generateScimCredential(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody GenerateScimCredentialRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        GeneratedScimCredentialResponse response = ssoService.generateScimCredential(companyId, request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Enterprise SCIM credential generated successfully", response));
    }

    @PostMapping("/api/v1/company/{companyId}/sso/scim-credentials/{credentialId}/revoke")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<ApiResponse<String>> revokeScimCredential(
            @PathVariable("companyId") Long companyId,
            @PathVariable("credentialId") String credentialId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sso-admin";
        String actorRole = extractPrimaryRole(authentication);
        ssoService.revokeScimCredential(credentialId, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SCIM credential revoked successfully", credentialId));
    }

    private String extractPrimaryRole(Authentication auth) {
        if (auth == null || auth.getAuthorities() == null || auth.getAuthorities().isEmpty()) {
            return "ROLE_SUPPORT_AGENT";
        }
        List<String> managementRolePriority = List.of(
                "ROLE_SUPER_ADMIN",
                "ROLE_SYSTEM_ADMIN",
                "ROLE_ADMIN",
                "ROLE_COMPANY_OWNER",
                "ROLE_COMPANY_ADMIN",
                "ROLE_SUPPORT_ADMIN"
        );
        for (String role : managementRolePriority) {
            if (auth.getAuthorities().stream().anyMatch(authority -> role.equals(authority.getAuthority()))) {
                return role;
            }
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .findFirst()
                .orElse("ROLE_SUPPORT_AGENT");
    }
}

