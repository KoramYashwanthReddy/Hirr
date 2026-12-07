package com.hyrrapp.modules.integration.apikey.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.crypto.ApiKeyGenerator;
import com.hyrrapp.modules.integration.apikey.dto.*;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.apikey.repository.PlatformApiKeyRepository;
import com.hyrrapp.modules.integration.apikey.service.PlatformApiKeyService;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformApiKeyServiceImpl implements PlatformApiKeyService {

    private final PlatformApiKeyRepository apiKeyRepository;
    private final ApiKeyGenerator apiKeyGenerator;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationActivityLogRepository activityLogRepository;

    @Override
    @Transactional
    public CreateApiKeyResponse createApiKey(UserPrincipal principal, CreateApiKeyRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to create API keys");
        }

        IntegrationScope scope = request.getOwnershipScope();
        Long companyId = request.getCompanyId();

        // 1. Authorize scope management
        validateOwnershipAuthority(principal, scope, companyId);

        // 2. Validate permission scopes: Non-platform users cannot grant PLATFORM_ADMIN
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        Set<ApiKeyScopePermission> requestedScopes = request.getScopes();
        if (requestedScopes != null) {
            for (ApiKeyScopePermission perm : requestedScopes) {
                if (perm.isPlatformRestricted() && !isPlatformAdmin) {
                    throw new AccessDeniedException("Cannot grant platform-restricted scope: " + perm.name());
                }
            }
        }

        // 3. Generate high-entropy API key
        String env = request.getEnvironment() != null ? request.getEnvironment() : "live";
        ApiKeyGenerator.GeneratedApiKey generated = apiKeyGenerator.generateKey(env);

        // 4. Build and save entity
        PlatformApiKey entity = PlatformApiKey.builder()
                .keyIdentifier(generated.keyIdentifier())
                .name(request.getName().trim())
                .description(request.getDescription())
                .ownershipScope(scope)
                .companyId(scope == IntegrationScope.COMPANY ? companyId : null)
                .ownerUserId(principal.getId())
                .keyPrefix(generated.keyPrefix())
                .keyHash(generated.keyHash())
                .status(ApiKeyStatus.ACTIVE)
                .environment(env)
                .rateLimitPerMinute(request.getRateLimitPerMinute())
                .expiresAt(request.getExpiresAt())
                .createdBy(principal.getUsername())
                .build();

        entity.setScopePermissions(requestedScopes);
        PlatformApiKey saved = apiKeyRepository.save(entity);

        // 5. Audit Log (Never log raw key or hash)
        recordAuditLog(
                saved.getId(),
                "API_KEY",
                IntegrationActivityType.INSTANCE_CREATED,
                principal,
                scope,
                "API key created: " + saved.getName() + " [id=" + saved.getKeyIdentifier() + "]"
        );

        log.info("Platform API key created: identifier={} scope={} owner={}",
                saved.getKeyIdentifier(), scope, principal.getUsername());

        return CreateApiKeyResponse.builder()
                .metadata(mapToMetadataDto(saved))
                .rawApiKey(generated.rawApiKey())
                .warning("This API key will not be shown again. Store it securely in your secret manager.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ApiKeyMetadataDto> listApiKeys(
            UserPrincipal principal,
            IntegrationScope scope,
            Long companyId,
            ApiKeyStatus status,
            String search,
            Pageable pageable) {

        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);

        if (isPlatformAdmin) {
            // Platform admin can query across all scopes and tenants
            return apiKeyRepository.searchKeys(scope, companyId, null, status, search, pageable)
                    .map(this::mapToMetadataDto);
        }

        // Non-platform users: enforce tenant boundary
        if (scope == IntegrationScope.COMPANY) {
            Long targetCompanyId = companyId != null ? companyId : authorizationService.resolvePrimaryCompanyId(principal);
            if (targetCompanyId == null || !authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, targetCompanyId)) {
                throw new AccessDeniedException("Access denied to company API keys");
            }
            return apiKeyRepository.searchKeys(IntegrationScope.COMPANY, targetCompanyId, null, status, search, pageable)
                    .map(this::mapToMetadataDto);
        } else if (scope == IntegrationScope.PERSONAL_USER) {
            return apiKeyRepository.searchKeys(IntegrationScope.PERSONAL_USER, null, principal.getId(), status, search, pageable)
                    .map(this::mapToMetadataDto);
        } else {
            // Default to primary company or personal
            Long targetCompanyId = authorizationService.resolvePrimaryCompanyId(principal);
            if (targetCompanyId != null && authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, targetCompanyId)) {
                return apiKeyRepository.searchKeys(IntegrationScope.COMPANY, targetCompanyId, null, status, search, pageable)
                        .map(this::mapToMetadataDto);
            } else {
                return apiKeyRepository.searchKeys(IntegrationScope.PERSONAL_USER, null, principal.getId(), status, search, pageable)
                        .map(this::mapToMetadataDto);
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ApiKeyMetadataDto getApiKeyMetadata(UserPrincipal principal, Long id) {
        PlatformApiKey entity = getAuthorizedKey(principal, id);
        return mapToMetadataDto(entity);
    }

    @Override
    @Transactional
    public ApiKeyMetadataDto updateApiKey(UserPrincipal principal, Long id, UpdateApiKeyRequest request) {
        PlatformApiKey entity = getAuthorizedKey(principal, id);
        requireManagementAuthority(principal, entity);

        if (entity.getStatus() == ApiKeyStatus.REVOKED) {
            throw new BusinessException("Cannot update a revoked API key");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription().trim());
        }
        if (request.getRateLimitPerMinute() != null) {
            entity.setRateLimitPerMinute(request.getRateLimitPerMinute());
        }
        if (request.getExpiresAt() != null) {
            entity.setExpiresAt(request.getExpiresAt());
        }

        if (request.getScopes() != null) {
            boolean isPlatformAdmin = isPlatformAdmin(principal);
            for (ApiKeyScopePermission perm : request.getScopes()) {
                if (perm.isPlatformRestricted() && !isPlatformAdmin) {
                    throw new AccessDeniedException("Cannot grant platform-restricted scope: " + perm.name());
                }
            }
            entity.setScopePermissions(request.getScopes());
        }

        PlatformApiKey saved = apiKeyRepository.save(entity);

        recordAuditLog(
                saved.getId(),
                "API_KEY",
                IntegrationActivityType.METADATA_UPDATED,
                principal,
                saved.getOwnershipScope(),
                "API key metadata updated: " + saved.getName()
        );

        return mapToMetadataDto(saved);
    }

    @Override
    @Transactional
    public CreateApiKeyResponse rotateApiKey(UserPrincipal principal, Long id, RotateApiKeyRequest request) {
        PlatformApiKey oldKey = getAuthorizedKey(principal, id);
        requireManagementAuthority(principal, oldKey);

        if (oldKey.getStatus() == ApiKeyStatus.REVOKED) {
            throw new BusinessException("Cannot rotate a revoked API key");
        }

        // 1. Generate replacement key
        ApiKeyGenerator.GeneratedApiKey generated = apiKeyGenerator.generateKey(oldKey.getEnvironment());

        PlatformApiKey newKey = PlatformApiKey.builder()
                .keyIdentifier(generated.keyIdentifier())
                .name(oldKey.getName() + " (Rotated)")
                .description(oldKey.getDescription())
                .ownershipScope(oldKey.getOwnershipScope())
                .companyId(oldKey.getCompanyId())
                .ownerUserId(principal.getId())
                .keyPrefix(generated.keyPrefix())
                .keyHash(generated.keyHash())
                .scopes(oldKey.getScopes())
                .status(ApiKeyStatus.ACTIVE)
                .environment(oldKey.getEnvironment())
                .rateLimitPerMinute(oldKey.getRateLimitPerMinute())
                .expiresAt(request != null && request.getExpiresAt() != null ? request.getExpiresAt() : oldKey.getExpiresAt())
                .rotatedFromKeyId(oldKey.getId())
                .createdBy(principal.getUsername())
                .build();

        PlatformApiKey savedNewKey = apiKeyRepository.save(newKey);

        // 2. Revoke old key
        oldKey.setStatus(ApiKeyStatus.REVOKED);
        oldKey.setRevokedAt(LocalDateTime.now());
        oldKey.setRevokedByUserId(principal.getId());
        oldKey.setRevocationReason(request != null && request.getReason() != null ? request.getReason() : "Replaced by rotation to key " + savedNewKey.getKeyIdentifier());
        apiKeyRepository.save(oldKey);

        // 3. Audit log
        recordAuditLog(
                savedNewKey.getId(),
                "API_KEY",
                IntegrationActivityType.REAUTHORIZED,
                principal,
                savedNewKey.getOwnershipScope(),
                "Rotated API key from id=" + oldKey.getKeyIdentifier() + " to new id=" + savedNewKey.getKeyIdentifier()
        );

        log.info("Rotated API key: oldId={} newId={} user={}",
                oldKey.getKeyIdentifier(), savedNewKey.getKeyIdentifier(), principal.getUsername());

        return CreateApiKeyResponse.builder()
                .metadata(mapToMetadataDto(savedNewKey))
                .rawApiKey(generated.rawApiKey())
                .warning("Previous key " + oldKey.getKeyIdentifier() + " revoked. Store the new key securely.")
                .build();
    }

    @Override
    @Transactional
    public ApiKeyMetadataDto revokeApiKey(UserPrincipal principal, Long id, RevokeApiKeyRequest request) {
        PlatformApiKey entity = getAuthorizedKey(principal, id);
        requireManagementAuthority(principal, entity);

        if (entity.getStatus() == ApiKeyStatus.REVOKED) {
            return mapToMetadataDto(entity); // Idempotent
        }

        entity.setStatus(ApiKeyStatus.REVOKED);
        entity.setRevokedAt(LocalDateTime.now());
        entity.setRevokedByUserId(principal.getId());
        entity.setRevocationReason(request != null && request.getReason() != null ? request.getReason() : "Explicitly revoked by user");

        PlatformApiKey saved = apiKeyRepository.save(entity);

        recordAuditLog(
                saved.getId(),
                "API_KEY",
                IntegrationActivityType.DISCONNECTED,
                principal,
                saved.getOwnershipScope(),
                "Revoked API key " + saved.getKeyIdentifier() + ". Reason: " + saved.getRevocationReason()
        );

        log.info("Revoked API key: identifier={} by={}", saved.getKeyIdentifier(), principal.getUsername());
        return mapToMetadataDto(saved);
    }

    @Override
    @Transactional
    public Optional<PlatformApiKey> authenticateKey(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }

        // 1. Compute hash
        String computedHash = apiKeyGenerator.hashKey(rawApiKey.trim());

        // 2. Lookup by hash
        Optional<PlatformApiKey> keyOpt = apiKeyRepository.findByKeyHash(computedHash);
        if (keyOpt.isEmpty()) {
            return Optional.empty();
        }

        PlatformApiKey key = keyOpt.get();

        // 3. Check status and expiration
        if (!key.isUsable()) {
            if (key.getStatus() == ApiKeyStatus.ACTIVE && key.isExpired()) {
                key.setStatus(ApiKeyStatus.EXPIRED);
                apiKeyRepository.save(key);
            }
            return Optional.empty();
        }

        // 4. Update last-used timestamp
        key.setLastUsedAt(LocalDateTime.now());
        apiKeyRepository.save(key);

        return Optional.of(key);
    }

    @Override
    public boolean hasPermission(PlatformApiKey apiKey, ApiKeyScopePermission requiredPermission) {
        if (apiKey == null || !apiKey.isUsable() || requiredPermission == null) {
            return false;
        }
        Set<ApiKeyScopePermission> perms = apiKey.getScopePermissions();
        // PLATFORM_ADMIN grants all permissions
        return perms.contains(ApiKeyScopePermission.PLATFORM_ADMIN) || perms.contains(requiredPermission);
    }

    // ─────────────────────────── HELPER METHODS ───────────────────────────

    private PlatformApiKey getAuthorizedKey(UserPrincipal principal, Long id) {
        // Reject missing IAM identity before querying or revealing key metadata.
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access API keys");
        }
        PlatformApiKey entity = apiKeyRepository.findById(id)
                .orElseThrow(() -> new BusinessException("API key not found: " + id));

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        if (isPlatformAdmin) {
            return entity;
        }

        if (entity.getOwnershipScope() == IntegrationScope.PERSONAL_USER) {
            if (!entity.getOwnerUserId().equals(principal.getId())) {
                throw new AccessDeniedException("Access denied to API key");
            }
        } else if (entity.getOwnershipScope() == IntegrationScope.COMPANY) {
            if (entity.getCompanyId() == null
                    || !authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, entity.getCompanyId())) {
                throw new AccessDeniedException("Access denied to company API key");
            }
        } else {
            throw new AccessDeniedException("Access denied to platform API key");
        }

        return entity;
    }

    private void requireManagementAuthority(UserPrincipal principal, PlatformApiKey entity) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (entity.getOwnershipScope() == IntegrationScope.COMPANY
                && !authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CREDENTIALS,
                        IntegrationScope.COMPANY, entity.getCompanyId())) {
            throw new AccessDeniedException("Credential management permission required for company API key");
        }
    }

    private void validateOwnershipAuthority(UserPrincipal principal, IntegrationScope scope, Long companyId) {
        if (scope == IntegrationScope.PLATFORM || scope == IntegrationScope.SYSTEM) {
            if (!isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Only platform administrators can manage platform API keys");
            }
        } else if (scope == IntegrationScope.COMPANY) {
            if (companyId == null) {
                companyId = authorizationService.resolvePrimaryCompanyId(principal);
            }
            if (companyId == null || !authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CREDENTIALS, IntegrationScope.COMPANY, companyId)) {
                throw new AccessDeniedException("Access denied: Insufficient permissions to create company API keys");
            }
        } else if (scope == IntegrationScope.PERSONAL_USER) {
            if (!authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CREDENTIALS, IntegrationScope.PERSONAL_USER, null)) {
                throw new AccessDeniedException("Access denied: Personal API key creation not permitted");
            }
        }
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() != null) {
            String roleName = principal.getRole().name();
            if ("SUPER_ADMIN".equalsIgnoreCase(roleName) || "ADMIN".equalsIgnoreCase(roleName)) {
                return true;
            }
        }
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        }
        return false;
    }

    private ApiKeyMetadataDto mapToMetadataDto(PlatformApiKey entity) {
        return ApiKeyMetadataDto.builder()
                .id(entity.getId())
                .keyIdentifier(entity.getKeyIdentifier())
                .name(entity.getName())
                .description(entity.getDescription())
                .ownershipScope(entity.getOwnershipScope())
                .companyId(entity.getCompanyId())
                .ownerUserId(entity.getOwnerUserId())
                .keyPrefix(entity.getKeyPrefix())
                .scopes(entity.getScopePermissions())
                .status(entity.getStatus())
                .environment(entity.getEnvironment())
                .rateLimitPerMinute(entity.getRateLimitPerMinute())
                .lastUsedAt(entity.getLastUsedAt())
                .expiresAt(entity.getExpiresAt())
                .revokedAt(entity.getRevokedAt())
                .revokedByUserId(entity.getRevokedByUserId())
                .revocationReason(entity.getRevocationReason())
                .rotatedFromKeyId(entity.getRotatedFromKeyId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private void recordAuditLog(Long instanceId, String providerId, IntegrationActivityType eventType,
                                UserPrincipal principal, IntegrationScope scope, String details) {
        try {
            IntegrationActivityLog logEntry = IntegrationActivityLog.builder()
                    .instanceId(instanceId != null ? instanceId : 0L)
                    .providerId(providerId)
                    .eventType(eventType)
                    .previousStatus(null)
                    .newStatus(IntegrationLifecycleState.CONNECTED)
                    .performedBy(principal.getUsername())
                    .userRole(principal.getRole() != null ? principal.getRole().name() : "USER")
                    .scope(scope)
                    .details(details)
                    .build();
            activityLogRepository.save(logEntry);
        } catch (Exception ex) {
            log.error("Failed to persist API key activity log: {}", ex.getMessage());
        }
    }
}
