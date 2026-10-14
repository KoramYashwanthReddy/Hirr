package com.hyrrapp.modules.integration.vault.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.dto.RotateCredentialRequest;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;

import java.util.Map;

/**
 * Enterprise Secure Credential Vault Service.
 * Manages authenticated storage, retrieval, rotation, revocation, and purging of integration secrets.
 */
public interface IntegrationCredentialVaultService {

    /**
     * Stores or replaces credentials for an integration instance.
     * Enforces principal authorization, AES-256-GCM encryption at rest, and audit logging.
     */
    CredentialMetadataDto storeCredential(UserPrincipal principal, Long instanceId, StoreCredentialRequest request);

    /**
     * Retrieves decrypted credentials strictly for authorized backend operations.
     * REST controllers must NEVER expose this map to clients.
     */
    Map<String, String> getDecryptedCredentials(UserPrincipal principal, Long instanceId);

    /**
     * Internal backend method to retrieve decrypted credentials for trusted system/adapter execution.
     * Validates tenant isolation against the integration instance.
     */
    Map<String, String> getInternalDecryptedCredentials(Long instanceId);

    /**
     * Retrieves sanitized non-secret metadata for an instance's credential.
     */
    CredentialMetadataDto getCredentialMetadata(UserPrincipal principal, Long instanceId);

    /**
     * Rotates credentials with a replacement secret and marks rotation timestamps.
     */
    CredentialMetadataDto rotateCredential(UserPrincipal principal, Long instanceId, RotateCredentialRequest request);

    /**
     * Marks a credential as revoked, preventing subsequent use.
     */
    CredentialMetadataDto revokeCredential(UserPrincipal principal, Long instanceId, String reason);

    /**
     * Permanently deletes credential material for an integration instance.
     */
    void deleteCredential(UserPrincipal principal, Long instanceId);

    /**
     * Re-encrypts credentials for an instance under the latest active master key version.
     */
    CredentialMetadataDto reEncryptCredential(UserPrincipal principal, Long instanceId);
}
