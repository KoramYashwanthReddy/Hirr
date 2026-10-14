package com.hyrrapp.modules.integration.vault.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.dto.RotateCredentialRequest;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;
import com.hyrrapp.modules.integration.vault.entity.IntegrationCredential;
import com.hyrrapp.modules.integration.vault.model.CredentialStatus;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationCredentialVaultServiceImpl implements IntegrationCredentialVaultService {

    private final IntegrationCredentialRepository credentialRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final VaultEncryptionService encryptionService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public CredentialMetadataDto storeCredential(UserPrincipal principal, Long instanceId, StoreCredentialRequest request) {
        validatePrincipal(principal);
        Objects.requireNonNull(request, "StoreCredentialRequest cannot be null");
        Objects.requireNonNull(request.getCredentialType(), "credentialType cannot be null");

        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);

        Map<String, String> creds = sanitizeAndValidateCredentials(request.getCredentials(), request.getCredentialType());
        String serialized = serializeCredentials(creds);

        // Bind AAD context to instance key
        String aad = buildAssociatedData(instance);
        EncryptedPayload encrypted = encryptionService.encrypt(serialized, aad);

        IntegrationCredential credential = credentialRepository.findByInstanceId(instanceId)
                .orElseGet(() -> IntegrationCredential.builder()
                        .instanceId(instanceId)
                        .providerId(instance.getProviderId())
                        .createdBy(principal.getUsername())
                        .build());

        credential.setCredentialType(request.getCredentialType());
        credential.setEncryptedPayload(encrypted.cipherText());
        credential.setNonce(encrypted.nonce());
        credential.setKeyVersion(encrypted.keyVersion());
        credential.setAlgorithm(encrypted.algorithm());
        credential.setStatus(CredentialStatus.ACTIVE);
        credential.setExpiresAt(request.getExpiresAt());
        credential.setUpdatedBy(principal.getUsername());

        IntegrationCredential saved = credentialRepository.save(credential);

        recordAudit(principal, instance, "CREDENTIAL_STORED",
                "Stored credential of type " + request.getCredentialType() + " for instance id=" + instanceId);

        log.info("Securely stored credential type='{}' for instance id={} (performedBy={})",
                request.getCredentialType(), instanceId, principal.getUsername());

        return toMetadataDto(saved, instance);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> getDecryptedCredentials(UserPrincipal principal, Long instanceId) {
        validatePrincipal(principal);
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);
        return retrieveAndDecrypt(instance);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> getInternalDecryptedCredentials(Long instanceId) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));
        return retrieveAndDecrypt(instance);
    }

    @Override
    @Transactional(readOnly = true)
    public CredentialMetadataDto getCredentialMetadata(UserPrincipal principal, Long instanceId) {
        validatePrincipal(principal);
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.VIEW_DETAILS);

        Optional<IntegrationCredential> credOpt = credentialRepository.findByInstanceId(instanceId);
        if (credOpt.isEmpty()) {
            return CredentialMetadataDto.builder()
                    .instanceId(instanceId)
                    .providerId(instance.getProviderId())
                    .scope(instance.getScope())
                    .companyId(instance.getCompanyId())
                    .userId(instance.getUserId())
                    .present(false)
                    .status(null)
                    .build();
        }

        return toMetadataDto(credOpt.get(), instance);
    }

    @Override
    @Transactional
    public CredentialMetadataDto rotateCredential(UserPrincipal principal, Long instanceId, RotateCredentialRequest request) {
        validatePrincipal(principal);
        Objects.requireNonNull(request, "RotateCredentialRequest cannot be null");

        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);
        IntegrationCredential credential = credentialRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("No credential found for integration instance: " + instanceId));

        CredentialType type = request.getCredentialType() != null ? request.getCredentialType() : credential.getCredentialType();
        Map<String, String> creds = sanitizeAndValidateCredentials(request.getNewCredentials(), type);
        String serialized = serializeCredentials(creds);

        String aad = buildAssociatedData(instance);
        EncryptedPayload encrypted = encryptionService.encrypt(serialized, aad);

        credential.setCredentialType(type);
        credential.setEncryptedPayload(encrypted.cipherText());
        credential.setNonce(encrypted.nonce());
        credential.setKeyVersion(encrypted.keyVersion());
        credential.setAlgorithm(encrypted.algorithm());
        credential.setStatus(CredentialStatus.ACTIVE);
        credential.setLastRotatedAt(LocalDateTime.now());
        if (request.getExpiresAt() != null) {
            credential.setExpiresAt(request.getExpiresAt());
        }
        credential.setUpdatedBy(principal.getUsername());

        IntegrationCredential saved = credentialRepository.save(credential);

        String reason = request.getReason() != null ? request.getReason() : "Routine security rotation";
        recordAudit(principal, instance, "CREDENTIAL_ROTATED",
                "Rotated credential for instance id=" + instanceId + " (" + reason + ")");

        log.info("Rotated credential for instance id={} (performedBy={})", instanceId, principal.getUsername());
        return toMetadataDto(saved, instance);
    }

    @Override
    @Transactional
    public CredentialMetadataDto revokeCredential(UserPrincipal principal, Long instanceId, String reason) {
        validatePrincipal(principal);
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);
        IntegrationCredential credential = credentialRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("No credential found for integration instance: " + instanceId));

        credential.setStatus(CredentialStatus.REVOKED);
        credential.setUpdatedBy(principal.getUsername());
        IntegrationCredential saved = credentialRepository.save(credential);

        recordAudit(principal, instance, "CREDENTIAL_REVOKED",
                "Revoked credential for instance id=" + instanceId + ": " + (reason != null ? reason : "Explicit revocation"));

        log.info("Revoked credential for instance id={} (performedBy={})", instanceId, principal.getUsername());
        return toMetadataDto(saved, instance);
    }

    @Override
    @Transactional
    public void deleteCredential(UserPrincipal principal, Long instanceId) {
        validatePrincipal(principal);
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);

        if (credentialRepository.existsByInstanceId(instanceId)) {
            credentialRepository.deleteByInstanceId(instanceId);
            recordAudit(principal, instance, "CREDENTIAL_DELETED",
                    "Purged credential vault record for instance id=" + instanceId);
            log.info("Purged credential for instance id={} (performedBy={})", instanceId, principal.getUsername());
        }
    }

    @Override
    @Transactional
    public CredentialMetadataDto reEncryptCredential(UserPrincipal principal, Long instanceId) {
        validatePrincipal(principal);
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.MANAGE_CREDENTIALS);
        IntegrationCredential credential = credentialRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("No credential found for instance id: " + instanceId));

        String aad = buildAssociatedData(instance);
        EncryptedPayload existingPayload = new EncryptedPayload(
                credential.getEncryptedPayload(),
                credential.getNonce(),
                credential.getKeyVersion(),
                credential.getAlgorithm()
        );

        EncryptedPayload upgraded = encryptionService.reEncrypt(existingPayload, aad);

        credential.setEncryptedPayload(upgraded.cipherText());
        credential.setNonce(upgraded.nonce());
        credential.setKeyVersion(upgraded.keyVersion());
        credential.setAlgorithm(upgraded.algorithm());
        credential.setUpdatedBy(principal.getUsername());

        IntegrationCredential saved = credentialRepository.save(credential);
        recordAudit(principal, instance, "CREDENTIAL_KEY_MIGRATED",
                "Upgraded credential encryption to key version " + upgraded.keyVersion());

        return toMetadataDto(saved, instance);
    }

    private Map<String, String> retrieveAndDecrypt(IntegrationInstance instance) {
        Optional<IntegrationCredential> credOpt = credentialRepository.findByInstanceId(instance.getId());
        if (credOpt.isEmpty()) {
            return Collections.emptyMap();
        }

        IntegrationCredential cred = credOpt.get();
        if (cred.getStatus() == CredentialStatus.REVOKED) {
            log.warn("Attempt to retrieve revoked credential for instance id={}", instance.getId());
            throw new SecurityException("Credential for instance " + instance.getId() + " is REVOKED and cannot be used");
        }

        String aad = buildAssociatedData(instance);
        EncryptedPayload payload = new EncryptedPayload(
                cred.getEncryptedPayload(),
                cred.getNonce(),
                cred.getKeyVersion(),
                cred.getAlgorithm()
        );

        String json = encryptionService.decrypt(payload, aad);
        return deserializeCredentials(json);
    }

    private IntegrationInstance getAuthorizedInstance(UserPrincipal principal, Long instanceId, IntegrationCapability capability) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        boolean permitted = authorizationService.hasCapability(
                principal,
                capability,
                instance.getScope(),
                instance.getCompanyId()
        );

        if (!permitted) {
            throw new AccessDeniedException("You do not have permission (" + capability + ") for integration: " + instanceId);
        }

        // Additional tenant boundary validation
        if (instance.getScope() == IntegrationScope.PERSONAL_USER && !instance.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Cannot access personal integration belonging to another user");
        }

        return instance;
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication is required to access credential vault");
        }
    }

    private String buildAssociatedData(IntegrationInstance instance) {
        // Cryptographic AAD binds the cipher to immutable tenant attributes
        return "instanceKey:" + instance.getInstanceKey() + "|provider:" + instance.getProviderId() + "|scope:" + instance.getScope();
    }

    private Map<String, String> sanitizeAndValidateCredentials(Map<String, String> creds, CredentialType type) {
        if (creds == null || creds.isEmpty()) {
            throw new BadRequestException("Credentials map cannot be empty");
        }

        Map<String, String> clean = new HashMap<>();
        for (Map.Entry<String, String> entry : creds.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) continue;
            String val = entry.getValue() != null ? entry.getValue().trim() : "";
            if (val.isBlank()) {
                throw new BadRequestException("Credential value for key '" + entry.getKey() + "' cannot be blank");
            }
            clean.put(entry.getKey().trim(), val);
        }

        if (clean.isEmpty()) {
            throw new BadRequestException("At least one valid credential key-value pair is required");
        }

        return clean;
    }

    private String serializeCredentials(Map<String, String> creds) {
        try {
            return objectMapper.writeValueAsString(creds);
        } catch (Exception e) {
            throw new BadRequestException("Failed to serialize credentials map: " + e.getMessage());
        }
    }

    private Map<String, String> deserializeCredentials(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception e) {
            log.error("Failed to parse decrypted credentials JSON: {}", e.getMessage());
            throw new SecurityException("Corrupted credential payload structure", e);
        }
    }

    private CredentialMetadataDto toMetadataDto(IntegrationCredential cred, IntegrationInstance instance) {
        boolean expired = cred.getExpiresAt() != null && LocalDateTime.now().isAfter(cred.getExpiresAt());

        return CredentialMetadataDto.builder()
                .credentialId(cred.getId())
                .instanceId(cred.getInstanceId())
                .providerId(cred.getProviderId())
                .scope(instance.getScope())
                .companyId(instance.getCompanyId())
                .userId(instance.getUserId())
                .credentialType(cred.getCredentialType())
                .status(cred.getStatus())
                .present(true)
                .expired(expired)
                .expiresAt(cred.getExpiresAt())
                .lastRotatedAt(cred.getLastRotatedAt())
                .lastValidatedAt(cred.getLastValidatedAt())
                .keyVersion(cred.getKeyVersion())
                .createdBy(cred.getCreatedBy())
                .createdAt(cred.getCreatedAt())
                .updatedAt(cred.getUpdatedAt())
                .build();
    }

    private void recordAudit(UserPrincipal principal, IntegrationInstance instance, String eventName, String details) {
        try {
            IntegrationActivityLog act = IntegrationActivityLog.builder()
                    .instanceId(instance.getId())
                    .providerId(instance.getProviderId())
                    .eventType(IntegrationActivityType.METADATA_UPDATED)
                    .performedBy(principal.getUsername())
                    .userRole(principal.getRole() != null ? principal.getRole().name() : "USER")
                    .scope(instance.getScope())
                    .details("[VAULT] " + eventName + ": " + details)
                    .build();
            activityLogRepository.save(act);

            auditLogService.logAction(
                    principal.getId(),
                    principal.getUsername(),
                    instance.getId(),
                    instance.getName(),
                    eventName,
                    details
            );
        } catch (Exception e) {
            log.warn("Failed to record vault audit event: {}", e.getMessage());
        }
    }
}
