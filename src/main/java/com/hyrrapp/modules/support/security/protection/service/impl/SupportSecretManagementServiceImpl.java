package com.hyrrapp.modules.support.security.protection.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.audit.platform.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.support.audit.platform.service.SupportAuditPlatformService;
import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.entity.SupportKeyRotationHistoryEntity;
import com.hyrrapp.modules.support.security.protection.entity.SupportWebhookEndpointEntity;
import com.hyrrapp.modules.support.security.protection.repository.SupportKeyRotationHistoryRepository;
import com.hyrrapp.modules.support.security.protection.repository.SupportWebhookEndpointRepository;
import com.hyrrapp.modules.support.security.protection.service.SupportEncryptionService;
import com.hyrrapp.modules.support.security.protection.service.SupportJwtKeyRegistry;
import com.hyrrapp.modules.support.security.protection.service.SupportSecretManagementService;
import com.hyrrapp.modules.support.security.protection.service.SupportServiceIdentityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportSecretManagementServiceImpl implements SupportSecretManagementService {

    private final SupportEncryptionService encryptionService;
    private final SupportJwtKeyRegistry jwtKeyRegistry;
    private final SupportServiceIdentityService serviceIdentityService;
    private final SupportKeyRotationHistoryRepository rotationRepository;
    private final SupportWebhookEndpointRepository webhookEndpointRepository;
    private final ObjectMapper objectMapper;
    private final Environment environment;

    @Autowired(required = false)
    private SupportAuditPlatformService auditPlatformService;

    @Value("${hyrrapp.jwt.secret:}")
    private String jwtSecretConfig;

    @Value("${spring.datasource.password:}")
    private String dbPasswordConfig;

    @Value("${spring.mail.password:}")
    private String mailPasswordConfig;

    @Value("${spring.data.redis.password:}")
    private String redisPasswordConfig;

    private static final String CATALOG_RESOURCE_PATH = "architecture/support-secrets-encryption-api-protection-catalog.json";
    private static final long REPLAY_WINDOW_MILLIS = 300_000L; // 5 minutes

    @Override
    public SecretHealthStatusDto evaluateSecretHealth() {
        boolean dbConfigured = (dbPasswordConfig != null && !dbPasswordConfig.isBlank()) ||
                (environment.getProperty("DB_PASSWORD") != null && !environment.getProperty("DB_PASSWORD").isBlank());

        boolean jwtConfigured = (jwtSecretConfig != null && !jwtSecretConfig.isBlank()) ||
                (environment.getProperty("JWT_SECRET") != null && !environment.getProperty("JWT_SECRET").isBlank());

        boolean mailConfigured = (mailPasswordConfig != null && !mailPasswordConfig.isBlank()) ||
                (environment.getProperty("MAIL_PASSWORD") != null && !environment.getProperty("MAIL_PASSWORD").isBlank());

        boolean redisConfigured = (redisPasswordConfig != null && !redisPasswordConfig.isBlank()) ||
                (environment.getProperty("REDIS_PASSWORD") != null && !environment.getProperty("REDIS_PASSWORD").isBlank());

        boolean oauthConfigured = (environment.getProperty("HYRRAPP_OAUTH_GOOGLE_CLIENT_SECRET") != null &&
                !environment.getProperty("HYRRAPP_OAUTH_GOOGLE_CLIENT_SECRET").isBlank()) ||
                (environment.getProperty("OAUTH_GOOGLE_CLIENT_SECRET") != null &&
                !environment.getProperty("OAUTH_GOOGLE_CLIENT_SECRET").isBlank());

        boolean encryptionActive = encryptionService.getActiveKeyMetadata() != null &&
                "ACTIVE".equalsIgnoreCase(encryptionService.getActiveKeyMetadata().getStatus());

        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isProd = activeProfiles.contains("prod") || activeProfiles.contains("production");

        List<String> warnings = new ArrayList<>();
        boolean prodPass = true;
        if (isProd) {
            if (!jwtConfigured) {
                warnings.add("CRITICAL: Production JWT_SECRET is missing or empty.");
                prodPass = false;
            }
            if (!dbConfigured) {
                warnings.add("CRITICAL: Production SPRING_DATASOURCE_PASSWORD is missing.");
                prodPass = false;
            }
        } else {
            if (!jwtConfigured) {
                warnings.add("INFO: Using development JWT signing key; configure JWT_SECRET for production.");
            }
        }

        return SecretHealthStatusDto.builder()
                .databaseConfigured(dbConfigured)
                .jwtConfigured(jwtConfigured)
                .mailConfigured(mailConfigured)
                .redisConfigured(redisConfigured)
                .oauthConfigured(oauthConfigured)
                .encryptionActive(encryptionActive)
                .mandatoryProductionCheckPassed(prodPass)
                .activeJwtKid(jwtKeyRegistry.getActiveKeyId())
                .activeEncryptionKid(encryptionService.getActiveKeyMetadata().getKeyIdentifier())
                .activeEnvironment(activeProfiles.isEmpty() ? "default" : String.join(",", activeProfiles))
                .warnings(warnings)
                .build();
    }

    @Override
    public SecurityProtectionCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE_PATH);
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, SecurityProtectionCatalogDto.class);
            }
        } catch (Exception e) {
            log.error("Failed to load catalog from classpath {}: {}", CATALOG_RESOURCE_PATH, e.getMessage());
            return SecurityProtectionCatalogDto.builder()
                    .module("MODULE_104")
                    .name("Secrets Management, Encryption, API Protection & Service Identity Security")
                    .phase("PHASE_21_SECURITY_PRIVACY_COMPLIANCE")
                    .version("1.0.0")
                    .domains(List.of())
                    .securityInvariants(List.of("INV-SEC-01", "INV-SEC-02", "INV-SEC-03", "INV-SEC-04"))
                    .build();
        }
    }

    @Override
    @Transactional
    public KeyRotationStatusDto initiateKeyRotation(KeyRotationRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        String category = request.getKeyCategory();
        String actor = principal != null ? principal.getUsername() : "SECURITY_ADMIN";
        int graceDays = request.getGracePeriodDays() != null ? request.getGracePeriodDays() : 7;

        KeyRotationStatusDto result;

        if ("APP_ENCRYPTION_KEY".equalsIgnoreCase(category)) {
            result = encryptionService.rotateEncryptionKey(actor, graceDays);
        } else if ("JWT_SIGNING_KEY".equalsIgnoreCase(category)) {
            String newKid = "jwt-hmac-" + OffsetDateTime.now().getYear() + "-v" + System.currentTimeMillis();
            byte[] newKeyBytes = new byte[32];
            new SecureRandom().nextBytes(newKeyBytes);

            String prevKid = jwtKeyRegistry.getActiveKeyId();
            jwtKeyRegistry.rotateActiveKey(newKid, newKeyBytes, graceDays);

            String rotationId = "ROT-JWT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            SupportKeyRotationHistoryEntity history = SupportKeyRotationHistoryEntity.builder()
                    .rotationId(rotationId)
                    .keyCategory("JWT_SIGNING_KEY")
                    .previousKeyIdentifier(prevKid)
                    .newKeyIdentifier(newKid)
                    .status("COMPLETED")
                    .recordsMigrated(0)
                    .recordsFailed(0)
                    .initiatedBy(actor)
                    .initiatedAt(OffsetDateTime.now())
                    .completedAt(OffsetDateTime.now())
                    .build();
            rotationRepository.save(history);
            result = toRotationStatusDto(history);
        } else if ("SERVICE_CREDENTIAL".equalsIgnoreCase(category)) {
            if (request.getTargetIdentifier() == null || request.getTargetIdentifier().isBlank()) {
                throw new IllegalArgumentException("targetIdentifier (serviceCode) is required for service key rotation");
            }
            ServiceKeyIssuedResponse issued = serviceIdentityService.rotateServiceKey(request.getTargetIdentifier(), principal);
            String rotationId = "ROT-SVC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            SupportKeyRotationHistoryEntity history = SupportKeyRotationHistoryEntity.builder()
                    .rotationId(rotationId)
                    .keyCategory("SERVICE_CREDENTIAL")
                    .previousKeyIdentifier("PREVIOUS_SVC_KEY")
                    .newKeyIdentifier(issued.getApiKeyPrefix())
                    .status("COMPLETED")
                    .recordsMigrated(0)
                    .recordsFailed(0)
                    .initiatedBy(actor)
                    .initiatedAt(OffsetDateTime.now())
                    .completedAt(OffsetDateTime.now())
                    .build();
            rotationRepository.save(history);
            result = toRotationStatusDto(history);
        } else {
            throw new IllegalArgumentException("Unsupported key rotation category: " + category);
        }

        // Record audit event in Module 103 platform
        recordSecurityAuditEvent("SECRET_KEY_ROTATION", "KEY_ROTATION", result.getRotationId(), "SUCCESS", actor);

        return result;
    }

    @Override
    public KeyRotationStatusDto getRotationStatus(String rotationId) {
        return rotationRepository.findByRotationId(rotationId)
                .map(this::toRotationStatusDto)
                .orElseThrow(() -> new IllegalArgumentException("Rotation record not found for ID: " + rotationId));
    }

    @Override
    public List<KeyRotationStatusDto> getRecentRotations() {
        return rotationRepository.findTop20ByOrderByInitiatedAtDesc().stream()
                .map(this::toRotationStatusDto)
                .collect(Collectors.toList());
    }

    @Override
    public WebhookVerificationResultDto verifyWebhookSignature(WebhookVerificationRequest request) {
        if (request.getPayload() == null || request.getSignatureHeader() == null) {
            return WebhookVerificationResultDto.builder()
                    .valid(false)
                    .reason("Payload and signature header are required")
                    .signatureAlgorithm("HmacSHA256")
                    .timestampValid(false)
                    .timingSafe(true)
                    .build();
        }

        // Replay defense window check
        boolean timestampValid = true;
        if (request.getTimestamp() != null) {
            long tsMillis = request.getTimestamp() > 10_000_000_000L ? request.getTimestamp() : request.getTimestamp() * 1000L;
            long now = System.currentTimeMillis();
            if (Math.abs(now - tsMillis) > REPLAY_WINDOW_MILLIS) {
                timestampValid = false;
                log.warn("Webhook rejected: timestamp drift exceeds replay defense tolerance window of {}ms", REPLAY_WINDOW_MILLIS);
                return WebhookVerificationResultDto.builder()
                        .valid(false)
                        .reason("Replay attack protection: timestamp drift exceeds 300 seconds")
                        .signatureAlgorithm("HmacSHA256")
                        .timestampValid(false)
                        .timingSafe(true)
                        .build();
            }
        }

        String secret = request.getExplicitSecret();
        if ((secret == null || secret.isBlank()) && request.getSecretKeyIdentifier() != null) {
            Optional<SupportWebhookEndpointEntity> epOpt = webhookEndpointRepository.findByEndpointId(request.getSecretKeyIdentifier());
            if (epOpt.isPresent()) {
                try {
                    secret = encryptionService.decrypt(epOpt.get().getEncryptedSecretPayload(), "WEBHOOK:" + epOpt.get().getEndpointId());
                } catch (Exception e) {
                    log.warn("Failed to decrypt webhook endpoint secret: {}", e.getMessage());
                }
            }
        }

        if (secret == null || secret.isBlank()) {
            secret = "hyrrapp-default-webhook-verification-test-secret-256";
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);

            byte[] expectedHmac = mac.doFinal(request.getPayload().getBytes(StandardCharsets.UTF_8));
            String expectedHex = bytesToHex(expectedHmac);

            // Clean header: strip "sha256=" or "v1=" prefix if present
            String candidateSignature = request.getSignatureHeader().trim();
            if (candidateSignature.startsWith("sha256=")) {
                candidateSignature = candidateSignature.substring(7);
            } else if (candidateSignature.startsWith("v1=")) {
                candidateSignature = candidateSignature.substring(3);
            }

            // Constant-time comparison
            byte[] expectedBytes = expectedHex.getBytes(StandardCharsets.UTF_8);
            byte[] candidateBytes = candidateSignature.getBytes(StandardCharsets.UTF_8);
            boolean match = MessageDigest.isEqual(expectedBytes, candidateBytes);

            return WebhookVerificationResultDto.builder()
                    .valid(match)
                    .reason(match ? "Signature and timestamp verified" : "Signature mismatch")
                    .signatureAlgorithm("HmacSHA256")
                    .timestampValid(timestampValid)
                    .timingSafe(true)
                    .build();

        } catch (Exception e) {
            log.error("Webhook signature verification error: {}", e.getMessage());
            return WebhookVerificationResultDto.builder()
                    .valid(false)
                    .reason("Verification error: " + e.getMessage())
                    .signatureAlgorithm("HmacSHA256")
                    .timestampValid(false)
                    .timingSafe(true)
                    .build();
        }
    }

    private void recordSecurityAuditEvent(String action, String resourceType, String resourceId, String outcome, String actor) {
        if (auditPlatformService == null) return;
        try {
            RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                    .eventType("SECURITY_CONFIGURATION_CHANGE")
                    .eventCategory("SECURITY_CONFIGURATION")
                    .action(action)
                    .targetResourceType(resourceType)
                    .targetResourceId(resourceId)
                    .outcome(outcome)
                    .metadata(Map.of("initiatedBy", actor != null ? actor : "SECURITY_ADMIN"))
                    .build();
            auditPlatformService.recordEvent(req, null);
        } catch (Exception e) {
            log.warn("Failed to record security audit event in Module 103 platform: {}", e.getMessage());
        }
    }

    private void assertNotAuditor(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        if (isAuditor && !isAdmin) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied secret rotation operation", principal.getUsername());
            throw new SecurityException("Auditor zero-mutation guard: Auditors have read-only access to secrets management");
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private KeyRotationStatusDto toRotationStatusDto(SupportKeyRotationHistoryEntity h) {
        return KeyRotationStatusDto.builder()
                .rotationId(h.getRotationId())
                .keyCategory(h.getKeyCategory())
                .previousKeyIdentifier(h.getPreviousKeyIdentifier())
                .newKeyIdentifier(h.getNewKeyIdentifier())
                .status(h.getStatus())
                .recordsMigrated(h.getRecordsMigrated())
                .recordsFailed(h.getRecordsFailed())
                .initiatedBy(h.getInitiatedBy())
                .initiatedAt(h.getInitiatedAt())
                .completedAt(h.getCompletedAt())
                .errorMessage(h.getErrorMessage())
                .build();
    }
}

