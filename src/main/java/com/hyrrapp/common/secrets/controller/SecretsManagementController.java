package com.hyrrapp.common.secrets.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.secrets.dto.*;
import com.hyrrapp.common.secrets.service.SecretsManagementService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/secrets-management")
@RequiredArgsConstructor
public class SecretsManagementController {

    private final SecretsManagementService secretsService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewSecretsDashboard()")
    public ResponseEntity<ApiResponse<SecretsCatalogDto>> getCatalog() {
        SecretsCatalogDto catalog = secretsService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Secrets catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewSecretsDashboard()")
    public ResponseEntity<ApiResponse<SecretsSummaryDto>> getSummary() {
        SecretsSummaryDto summary = secretsService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Secrets hygiene summary retrieved successfully", summary));
    }

    @GetMapping("/secrets")
    @PreAuthorize("@supportSecurityEvaluator.canViewSecretsDashboard()")
    public ResponseEntity<ApiResponse<List<SecretMetadataDto>>> getSecrets() {
        List<SecretMetadataDto> secrets = secretsService.getSecretsMetadata();
        return ResponseEntity.ok(ApiResponse.success("Secrets metadata retrieved successfully", secrets));
    }

    @GetMapping("/secrets/{secretKey}/versions")
    @PreAuthorize("@supportSecurityEvaluator.canViewSecretsDashboard()")
    public ResponseEntity<ApiResponse<List<SecretVersionDto>>> getSecretVersions(@PathVariable String secretKey) {
        List<SecretVersionDto> versions = secretsService.getSecretVersions(secretKey);
        return ResponseEntity.ok(ApiResponse.success("Secret versions retrieved successfully", versions));
    }

    @PostMapping("/rotate")
    @PreAuthorize("@supportSecurityEvaluator.canRotateCredentials()")
    public ResponseEntity<ApiResponse<RotateCredentialResultDto>> rotateCredential(
            @Valid @RequestBody RotateCredentialRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        RotateCredentialResultDto result = secretsService.rotateCredential(request, principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    @PostMapping("/retire")
    @PreAuthorize("@supportSecurityEvaluator.canRotateCredentials()")
    public ResponseEntity<ApiResponse<SecretVersionDto>> retireSecretVersion(
            @Valid @RequestBody RetireSecretVersionRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        SecretVersionDto result = secretsService.retireSecretVersion(request, principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success("Secret version retired successfully", result));
    }

    @PostMapping("/validate-config")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecrets()")
    public ResponseEntity<ApiResponse<ProductionConfigValidationResultDto>> validateConfiguration(
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        ProductionConfigValidationResultDto result = secretsService.validateProductionConfiguration(principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success("Production configuration validation completed", result));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewSecretsDashboard()")
    public ResponseEntity<ApiResponse<List<SecretsAuditDto>>> getAuditLedger() {
        List<SecretsAuditDto> ledger = secretsService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Secrets audit ledger retrieved successfully", ledger));
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xForwarded = request.getHeader("X-Forwarded-For");
        if (xForwarded != null && !xForwarded.isBlank()) {
            return xForwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

