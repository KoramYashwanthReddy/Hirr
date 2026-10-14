package com.hyrrapp.modules.integration.vault.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.vault.model.CredentialStatus;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Public, sanitized non-secret metadata describing an integration's credential state.
 * Raw secrets and ciphertexts are NEVER exposed in this DTO.
 */
@Getter
@Builder
public class CredentialMetadataDto {

    private final Long credentialId;
    private final Long instanceId;
    private final String providerId;
    private final IntegrationScope scope;
    private final Long companyId;
    private final Long userId;
    private final CredentialType credentialType;
    private final CredentialStatus status;
    private final boolean present;
    private final boolean expired;
    private final LocalDateTime expiresAt;
    private final LocalDateTime lastRotatedAt;
    private final LocalDateTime lastValidatedAt;
    private final String keyVersion;
    private final String createdBy;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
}
