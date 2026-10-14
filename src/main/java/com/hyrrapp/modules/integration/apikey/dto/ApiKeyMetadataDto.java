package com.hyrrapp.modules.integration.apikey.dto;

import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Sanitized public metadata representing an API Key.
 * NEVER includes raw API secrets, ciphertexts, or verification hashes.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiKeyMetadataDto {

    private Long id;
    private String keyIdentifier;
    private String name;
    private String description;
    private IntegrationScope ownershipScope;
    private Long companyId;
    private Long ownerUserId;
    private String keyPrefix;
    private Set<ApiKeyScopePermission> scopes;
    private ApiKeyStatus status;
    private String environment;
    private Integer rateLimitPerMinute;
    private LocalDateTime lastUsedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private Long revokedByUserId;
    private String revocationReason;
    private Long rotatedFromKeyId;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
