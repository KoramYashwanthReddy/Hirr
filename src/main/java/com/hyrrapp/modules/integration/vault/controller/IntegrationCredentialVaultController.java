package com.hyrrapp.modules.integration.vault.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.dto.RotateCredentialRequest;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for managing integration credentials in the vault.
 * All responses return ONLY sanitized non-secret metadata.
 * Plaintext secrets and ciphertexts are NEVER exposed.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/instances/{instanceId}/credentials")
@RequiredArgsConstructor
public class IntegrationCredentialVaultController {

    private final IntegrationCredentialVaultService vaultService;

    /**
     * Retrieves sanitized credential metadata for an integration instance.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<CredentialMetadataDto>> getCredentialMetadata(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        CredentialMetadataDto metadata = vaultService.getCredentialMetadata(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success(metadata));
    }

    /**
     * Stores or replaces credentials for an integration instance.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<CredentialMetadataDto>> storeCredential(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId,
            @Valid @RequestBody StoreCredentialRequest request) {
        CredentialMetadataDto metadata = vaultService.storeCredential(principal, instanceId, request);
        return ResponseEntity.ok(ApiResponse.success("Credential securely stored in vault", metadata));
    }

    /**
     * Rotates an existing credential with a replacement payload.
     */
    @PostMapping("/rotate")
    public ResponseEntity<ApiResponse<CredentialMetadataDto>> rotateCredential(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId,
            @Valid @RequestBody RotateCredentialRequest request) {
        CredentialMetadataDto metadata = vaultService.rotateCredential(principal, instanceId, request);
        return ResponseEntity.ok(ApiResponse.success("Credential rotated successfully", metadata));
    }

    /**
     * Revokes an existing credential locally.
     */
    @PostMapping("/revoke")
    public ResponseEntity<ApiResponse<CredentialMetadataDto>> revokeCredential(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : "Manual revocation";
        CredentialMetadataDto metadata = vaultService.revokeCredential(principal, instanceId, reason);
        return ResponseEntity.ok(ApiResponse.success("Credential revoked", metadata));
    }

    /**
     * Purges credentials from the vault for an integration instance.
     */
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> deleteCredential(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        vaultService.deleteCredential(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("Credential purged from vault", null));
    }

    /**
     * Re-encrypts an instance's stored credential under the latest master key version.
     */
    @PostMapping("/re-encrypt")
    public ResponseEntity<ApiResponse<CredentialMetadataDto>> reEncryptCredential(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        CredentialMetadataDto metadata = vaultService.reEncryptCredential(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("Credential re-encrypted with active master key", metadata));
    }
}
