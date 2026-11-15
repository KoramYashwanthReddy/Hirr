package com.hyrrapp.modules.support.security.protection.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.entity.SupportServiceIdentityEntity;
import com.hyrrapp.modules.support.security.protection.repository.SupportServiceIdentityRepository;
import com.hyrrapp.modules.support.security.protection.service.SupportServiceIdentityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportServiceIdentityServiceImpl implements SupportServiceIdentityService {

    private final SupportServiceIdentityRepository serviceIdentityRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    private static final String KEY_PREFIX = "hyrr_svc_live_";

    @Override
    public List<ServiceIdentityDto> listServiceIdentities(Long companyId) {
        List<SupportServiceIdentityEntity> entities;
        if (companyId != null) {
            entities = serviceIdentityRepository.findByCompanyId(companyId);
        } else {
            entities = serviceIdentityRepository.findAll();
        }
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ServiceKeyIssuedResponse createServiceIdentity(CreateServiceIdentityRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        if (serviceIdentityRepository.findByServiceCode(request.getServiceCode()).isPresent()) {
            throw new IllegalArgumentException("Service identity already exists for code: " + request.getServiceCode());
        }

        String rawApiKey = generateSecureApiKey();
        String prefix = rawApiKey.substring(0, Math.min(rawApiKey.length(), 14));
        String hash = computeSha256Hex(rawApiKey);

        SupportServiceIdentityEntity entity = SupportServiceIdentityEntity.builder()
                .serviceCode(request.getServiceCode())
                .serviceName(request.getServiceName())
                .companyId(request.getCompanyId())
                .apiKeyPrefix(prefix)
                .apiKeyHash(hash)
                .allowedScopes(request.getAllowedScopes())
                .rateLimitRpm(request.getRateLimitRpm() != null ? request.getRateLimitRpm() : 120)
                .status("ACTIVE")
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        serviceIdentityRepository.save(entity);
        log.info("Created service identity {} with prefix {}", request.getServiceCode(), prefix);

        return ServiceKeyIssuedResponse.builder()
                .serviceCode(entity.getServiceCode())
                .serviceName(entity.getServiceName())
                .apiKeyPrefix(prefix)
                .rawApiKey(rawApiKey) // Displayed only once
                .allowedScopes(entity.getAllowedScopes())
                .rateLimitRpm(entity.getRateLimitRpm())
                .build();
    }

    @Override
    @Transactional
    public ServiceKeyIssuedResponse rotateServiceKey(String serviceCode, UserPrincipal principal) {
        assertNotAuditor(principal);

        SupportServiceIdentityEntity entity = serviceIdentityRepository.findByServiceCode(serviceCode)
                .orElseThrow(() -> new IllegalArgumentException("Service identity not found for code: " + serviceCode));

        if ("REVOKED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot rotate key for a revoked service identity: " + serviceCode);
        }

        String rawApiKey = generateSecureApiKey();
        String prefix = rawApiKey.substring(0, Math.min(rawApiKey.length(), 14));
        String hash = computeSha256Hex(rawApiKey);

        entity.setApiKeyPrefix(prefix);
        entity.setApiKeyHash(hash);
        entity.setUpdatedAt(OffsetDateTime.now());
        serviceIdentityRepository.save(entity);

        log.info("Rotated API key for service identity {} (new prefix={})", serviceCode, prefix);

        return ServiceKeyIssuedResponse.builder()
                .serviceCode(entity.getServiceCode())
                .serviceName(entity.getServiceName())
                .apiKeyPrefix(prefix)
                .rawApiKey(rawApiKey)
                .allowedScopes(entity.getAllowedScopes())
                .rateLimitRpm(entity.getRateLimitRpm())
                .warning("Previous service key has been replaced. Update the client workload immediately.")
                .build();
    }

    @Override
    @Transactional
    public void revokeServiceIdentity(String serviceCode, String reason, UserPrincipal principal) {
        assertNotAuditor(principal);

        SupportServiceIdentityEntity entity = serviceIdentityRepository.findByServiceCode(serviceCode)
                .orElseThrow(() -> new IllegalArgumentException("Service identity not found for code: " + serviceCode));

        entity.setStatus("REVOKED");
        entity.setRevokedAt(OffsetDateTime.now());
        entity.setRevocationReason(reason != null ? reason : "Revoked by security administrator");
        entity.setUpdatedAt(OffsetDateTime.now());
        serviceIdentityRepository.save(entity);

        log.warn("Revoked service identity {}: {}", serviceCode, entity.getRevocationReason());
    }

    @Override
    @Transactional
    public Optional<SupportServiceIdentityEntity> authenticateServiceKey(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }

        String computedHash = computeSha256Hex(rawApiKey.trim());
        byte[] computedHashBytes = computedHash.getBytes(StandardCharsets.UTF_8);

        // Find candidate by prefix or hash
        Optional<SupportServiceIdentityEntity> candidateOpt = serviceIdentityRepository.findByApiKeyHash(computedHash);
        if (candidateOpt.isEmpty()) {
            return Optional.empty();
        }

        SupportServiceIdentityEntity candidate = candidateOpt.get();
        byte[] storedHashBytes = candidate.getApiKeyHash().getBytes(StandardCharsets.UTF_8);

        // Constant-time comparison to prevent timing attacks
        if (!MessageDigest.isEqual(computedHashBytes, storedHashBytes)) {
            return Optional.empty();
        }

        if (!"ACTIVE".equalsIgnoreCase(candidate.getStatus())) {
            log.warn("Service authentication denied for non-active service {}: status={}",
                    candidate.getServiceCode(), candidate.getStatus());
            return Optional.empty();
        }

        if (candidate.getExpiresAt() != null && candidate.getExpiresAt().isBefore(OffsetDateTime.now())) {
            log.warn("Service authentication denied for expired service {}", candidate.getServiceCode());
            return Optional.empty();
        }

        candidate.setLastAuthenticatedAt(OffsetDateTime.now());
        serviceIdentityRepository.save(candidate);

        return Optional.of(candidate);
    }

    @Override
    public ServiceIdentityDto getServiceIdentity(String serviceCode) {
        return serviceIdentityRepository.findByServiceCode(serviceCode)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Service identity not found: " + serviceCode));
    }

    private String generateSecureApiKey() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        return KEY_PREFIX + token;
    }

    private String computeSha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 digest unavailable", e);
        }
    }

    private void assertNotAuditor(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        if (isAuditor && !isAdmin) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied service identity modification", principal.getUsername());
            throw new SecurityException("Auditor zero-mutation guard: Auditors have read-only access to service identities");
        }
    }

    private ServiceIdentityDto toDto(SupportServiceIdentityEntity e) {
        return ServiceIdentityDto.builder()
                .id(e.getId())
                .serviceCode(e.getServiceCode())
                .serviceName(e.getServiceName())
                .companyId(e.getCompanyId())
                .apiKeyPrefix(e.getApiKeyPrefix())
                .allowedScopes(e.getAllowedScopes())
                .rateLimitRpm(e.getRateLimitRpm())
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .lastAuthenticatedAt(e.getLastAuthenticatedAt())
                .expiresAt(e.getExpiresAt())
                .revokedAt(e.getRevokedAt())
                .revocationReason(e.getRevocationReason())
                .build();
    }
}

