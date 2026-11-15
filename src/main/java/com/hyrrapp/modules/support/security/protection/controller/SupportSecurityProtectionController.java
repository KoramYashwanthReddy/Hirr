package com.hyrrapp.modules.support.security.protection.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.service.SupportEncryptionService;
import com.hyrrapp.modules.support.security.protection.service.SupportJwtKeyRegistry;
import com.hyrrapp.modules.support.security.protection.service.SupportSecretManagementService;
import com.hyrrapp.modules.support.security.protection.service.SupportServiceIdentityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Production REST API Controller for Module 104:
 * Secrets Management, Encryption, API Protection & Service Identity Security.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/security-protection")
@RequiredArgsConstructor
public class SupportSecurityProtectionController {

    private final SupportSecretManagementService secretManagementService;
    private final SupportEncryptionService encryptionService;
    private final SupportServiceIdentityService serviceIdentityService;
    private final SupportJwtKeyRegistry jwtKeyRegistry;

    @GetMapping("/catalog")
    public ResponseEntity<SecurityProtectionCatalogDto> getCatalog() {
        return ResponseEntity.ok(secretManagementService.getCatalog());
    }

    @GetMapping("/secrets/health")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<SecretHealthStatusDto> getSecretHealth() {
        return ResponseEntity.ok(secretManagementService.evaluateSecretHealth());
    }

    @GetMapping("/encryption/keys")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<List<EncryptionKeyMetadataDto>> listEncryptionKeys() {
        return ResponseEntity.ok(encryptionService.listEncryptionKeys());
    }

    @GetMapping("/encryption/keys/active")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<EncryptionKeyMetadataDto> getActiveKey() {
        return ResponseEntity.ok(encryptionService.getActiveKeyMetadata());
    }

    @PostMapping("/encryption/keys/rotate")
    @PreAuthorize("@supportSecurity.canManageEncryptionKeys()")
    public ResponseEntity<KeyRotationStatusDto> rotateEncryptionKey(
            @Valid @RequestBody KeyRotationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(secretManagementService.initiateKeyRotation(request, principal));
    }

    @GetMapping("/encryption/keys/rotation/{rotationId}")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<KeyRotationStatusDto> getRotationStatus(@PathVariable String rotationId) {
        return ResponseEntity.ok(secretManagementService.getRotationStatus(rotationId));
    }

    @GetMapping("/encryption/keys/rotations")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<List<KeyRotationStatusDto>> getRecentRotations() {
        return ResponseEntity.ok(secretManagementService.getRecentRotations());
    }

    @PostMapping("/encryption/encrypt")
    @PreAuthorize("@supportSecurity.canManageEncryptionKeys()")
    public ResponseEntity<EncryptionResultDto> encrypt(@Valid @RequestBody EncryptionRequest request) {
        return ResponseEntity.ok(encryptionService.encrypt(request));
    }

    @PostMapping("/encryption/decrypt")
    @PreAuthorize("@supportSecurity.canManageEncryptionKeys()")
    public ResponseEntity<DecryptionResultDto> decrypt(@Valid @RequestBody DecryptionRequest request) {
        return ResponseEntity.ok(encryptionService.decrypt(request));
    }

    @GetMapping("/service-identities")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<List<ServiceIdentityDto>> listServiceIdentities(
            @RequestParam(required = false) Long companyId) {
        return ResponseEntity.ok(serviceIdentityService.listServiceIdentities(companyId));
    }

    @GetMapping("/service-identities/{serviceCode}")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<ServiceIdentityDto> getServiceIdentity(@PathVariable String serviceCode) {
        return ResponseEntity.ok(serviceIdentityService.getServiceIdentity(serviceCode));
    }

    @PostMapping("/service-identities")
    @PreAuthorize("@supportSecurity.canManageServiceIdentities()")
    public ResponseEntity<ServiceKeyIssuedResponse> createServiceIdentity(
            @Valid @RequestBody CreateServiceIdentityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ServiceKeyIssuedResponse response = serviceIdentityService.createServiceIdentity(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/service-identities/{serviceCode}/rotate")
    @PreAuthorize("@supportSecurity.canManageServiceIdentities()")
    public ResponseEntity<ServiceKeyIssuedResponse> rotateServiceKey(
            @PathVariable String serviceCode,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(serviceIdentityService.rotateServiceKey(serviceCode, principal));
    }

    @PostMapping("/service-identities/{serviceCode}/revoke")
    @PreAuthorize("@supportSecurity.canManageServiceIdentities()")
    public ResponseEntity<Map<String, String>> revokeServiceIdentity(
            @PathVariable String serviceCode,
            @RequestParam(required = false, defaultValue = "Revoked by administrator") String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        serviceIdentityService.revokeServiceIdentity(serviceCode, reason, principal);
        return ResponseEntity.ok(Map.of("message", "Service identity revoked successfully", "serviceCode", serviceCode));
    }

    @PostMapping("/webhooks/verify")
    @PreAuthorize("@supportSecurity.canVerifyWebhooks()")
    public ResponseEntity<WebhookVerificationResultDto> verifyWebhookSignature(
            @Valid @RequestBody WebhookVerificationRequest request) {
        return ResponseEntity.ok(secretManagementService.verifyWebhookSignature(request));
    }

    @GetMapping("/jwt/key-status")
    @PreAuthorize("@supportSecurity.canViewSecurityProtection()")
    public ResponseEntity<Map<String, Object>> getJwtKeyStatus() {
        return ResponseEntity.ok(Map.of(
                "activeKeyId", jwtKeyRegistry.getActiveKeyId(),
                "keys", jwtKeyRegistry.getKeyStatusSummary()
        ));
    }
}

