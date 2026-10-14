package com.hyrrapp.modules.integration.apikey.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.dto.*;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.Set;

public interface PlatformApiKeyService {

    /**
     * Creates a new Platform API Key for an authorized user/company/platform scope.
     */
    CreateApiKeyResponse createApiKey(UserPrincipal principal, CreateApiKeyRequest request);

    /**
     * Lists visible API keys subject to multi-tenant isolation and ownership rules.
     */
    Page<ApiKeyMetadataDto> listApiKeys(
            UserPrincipal principal,
            IntegrationScope scope,
            Long companyId,
            ApiKeyStatus status,
            String search,
            Pageable pageable
    );

    /**
     * Retrieves sanitized metadata for an API key by public identifier or ID.
     */
    ApiKeyMetadataDto getApiKeyMetadata(UserPrincipal principal, Long id);

    /**
     * Updates non-secret metadata (name, description, rate limits, expiry) for an authorized key.
     */
    ApiKeyMetadataDto updateApiKey(UserPrincipal principal, Long id, UpdateApiKeyRequest request);

    /**
     * Rotates an API key: generates a new key and verification hash, marks the old key replaced/revoked,
     * and returns the one-time raw secret for the new key.
     */
    CreateApiKeyResponse rotateApiKey(UserPrincipal principal, Long id, RotateApiKeyRequest request);

    /**
     * Revokes an API key immediately. Revoked keys cannot be used for any operations.
     */
    ApiKeyMetadataDto revokeApiKey(UserPrincipal principal, Long id, RevokeApiKeyRequest request);

    /**
     * Authenticates an incoming raw API key string from the X-API-Key or Authorization header.
     * Verifies key hash, expiration, status, and updates last-used timestamp.
     *
     * @param rawApiKey The complete raw API key string
     * @return PlatformApiKey if valid, active, and not expired
     */
    Optional<PlatformApiKey> authenticateKey(String rawApiKey);

    /**
     * Verifies whether an authenticated API key holds the required permission scope.
     */
    boolean hasPermission(PlatformApiKey apiKey, ApiKeyScopePermission requiredPermission);
}
