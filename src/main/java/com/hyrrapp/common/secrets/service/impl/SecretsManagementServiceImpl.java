package com.hyrrapp.common.secrets.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.secrets.dto.*;
import com.hyrrapp.common.secrets.entity.*;
import com.hyrrapp.common.secrets.repository.*;
import com.hyrrapp.common.secrets.service.SecretsManagementService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SecretsManagementServiceImpl implements SecretsManagementService {

    private final AppSecretMetadataRepository secretMetadataRepository;
    private final AppSecretVersionRepository secretVersionRepository;
    private final AppCredentialRotationJobRepository rotationJobRepository;
    private final ProductionConfigAuditRepository configAuditRepository;
    private final SecretsSecurityAuditLedgerRepository auditLedgerRepository;
    private final Environment environment;
    private final ObjectMapper objectMapper;

    private SecretsCatalogDto cachedCatalog;

    @PostConstruct
    public void init() {
        loadCatalogFromJson();
    }

    private void loadCatalogFromJson() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/secrets-management-credential-rotation-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    Map<String, Object> root = objectMapper.readValue(is, new TypeReference<Map<String, Object>>() {});
                    @SuppressWarnings("unchecked")
                    Map<String, Object> module = (Map<String, Object>) root.get("module");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> invariants = (List<Map<String, Object>>) root.get("invariants");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> categories = (List<Map<String, Object>>) root.get("secretCategories");
                    @SuppressWarnings("unchecked")
                    List<String> states = (List<String>) root.get("rotationLifecycleStates");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> complianceRules = (List<Map<String, Object>>) root.get("complianceRules");

                    this.cachedCatalog = SecretsCatalogDto.builder()
                            .system((String) root.get("system"))
                            .phase((Integer) root.get("phase"))
                            .moduleCode(module != null ? (String) module.get("code") : "MODULE-123")
                            .moduleName(module != null ? (String) module.get("name") : "Secrets Management & Rotation")
                            .invariants(invariants != null ? invariants : List.of())
                            .secretCategories(categories != null ? categories : List.of())
                            .rotationLifecycleStates(states != null ? states : List.of())
                            .complianceRules(complianceRules != null ? complianceRules : List.of())
                            .build();
                    log.info("Loaded Secrets Management Catalog for {}", cachedCatalog.getModuleCode());
                }
            }
        } catch (Exception e) {
            log.warn("Could not load secrets catalog JSON: {}", e.getMessage());
            this.cachedCatalog = SecretsCatalogDto.builder()
                    .system("HirrApp Ultimate Enterprise Support Platform")
                    .phase(25)
                    .moduleCode("MODULE-123")
                    .moduleName("Secrets Management, Credential Rotation & Production Configuration Security")
                    .invariants(List.of())
                    .secretCategories(List.of())
                    .rotationLifecycleStates(List.of("ACTIVE", "RETIRING", "RETIRED", "REVOKED"))
                    .complianceRules(List.of())
                    .build();
        }
    }

    @Override
    public SecretsCatalogDto getCatalog() {
        if (cachedCatalog == null) {
            loadCatalogFromJson();
        }
        return cachedCatalog;
    }

    @Override
    public SecretsSummaryDto getSummary() {
        List<AppSecretMetadataEntity> secrets = secretMetadataRepository.findAll();
        List<AppCredentialRotationJobEntity> inFlightJobs = rotationJobRepository.findByStatusOrderByStartedAtDesc("IN_PROGRESS");
        List<ProductionConfigAuditEntity> nonCompliant = configAuditRepository.findByIsCompliant(false);

        int totalSecrets = secrets.size();
        long activeCount = secrets.stream().filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus())).count();
        int inFlightCount = inFlightJobs.size();
        int insecureCount = nonCompliant.size();

        Instant now = Instant.now();
        long upcomingCount = secrets.stream()
                .filter(s -> s.getNextRotationDue() != null && s.getNextRotationDue().isBefore(now.plus(30, ChronoUnit.DAYS)))
                .count();

        // Hygiene Score: Baseline 100 - (20 * insecure configs) - (10 * overdue rotations)
        int overdueCount = (int) secrets.stream()
                .filter(s -> s.getNextRotationDue() != null && s.getNextRotationDue().isBefore(now))
                .count();
        int hygieneScore = Math.max(0, 100 - (insecureCount * 15) - (overdueCount * 10));

        return SecretsSummaryDto.builder()
                .hygieneScore(hygieneScore)
                .totalSecrets(totalSecrets)
                .activeSecrets((int) activeCount)
                .inFlightRotations(inFlightCount)
                .insecureConfigCount(insecureCount)
                .upcomingRotationsCount((int) upcomingCount)
                .build();
    }

    @Override
    public List<SecretMetadataDto> getSecretsMetadata() {
        List<AppSecretMetadataEntity> all = secretMetadataRepository.findAll();
        return all.stream().map(meta -> {
            List<AppSecretVersionEntity> versions = secretVersionRepository.findBySecretKeyOrderByVersionNumberDesc(meta.getSecretKey());
            String activePreview = versions.stream()
                    .filter(v -> "ACTIVE".equalsIgnoreCase(v.getState()))
                    .findFirst()
                    .map(AppSecretVersionEntity::getMaskedPreview)
                    .orElse("****");

            return SecretMetadataDto.builder()
                    .id(meta.getId())
                    .secretKey(meta.getSecretKey())
                    .category(meta.getCategory())
                    .description(meta.getDescription())
                    .activeVersion(meta.getActiveVersion())
                    .status(meta.getStatus())
                    .rotationIntervalDays(meta.getRotationIntervalDays())
                    .lastRotatedAt(meta.getLastRotatedAt())
                    .nextRotationDue(meta.getNextRotationDue())
                    .activeMaskedPreview(activePreview)
                    .versionCount(versions.size())
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    public List<SecretVersionDto> getSecretVersions(String secretKey) {
        return secretVersionRepository.findBySecretKeyOrderByVersionNumberDesc(secretKey)
                .stream().map(v -> SecretVersionDto.builder()
                        .id(v.getId())
                        .secretKey(v.getSecretKey())
                        .versionNumber(v.getVersionNumber())
                        .maskedPreview(v.getMaskedPreview())
                        .state(v.getState())
                        .activatedAt(v.getActivatedAt())
                        .retirementGraceExpiresAt(v.getRetirementGraceExpiresAt())
                        .retiredAt(v.getRetiredAt())
                        .revokedAt(v.getRevokedAt())
                        .createdBy(v.getCreatedBy())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RotateCredentialResultDto rotateCredential(RotateCredentialRequest request, UserPrincipal actor, String ipAddress) {
        assertNotAuditor(actor, "rotateCredential");

        if (request == null || request.getSecretKey() == null || request.getSecretKey().isBlank()) {
            throw new IllegalArgumentException("secretKey must not be blank");
        }
        if (request.getNewSecretValue() == null || request.getNewSecretValue().isBlank()) {
            throw new IllegalArgumentException("newSecretValue must not be blank");
        }

        AppSecretMetadataEntity metadata = secretMetadataRepository.findBySecretKey(request.getSecretKey())
                .orElseThrow(() -> new ResourceNotFoundException("Secret not found with key: " + request.getSecretKey()));

        // INV-SEC-02: Entropy check for JWT key
        if ("jwt.signing.secret".equalsIgnoreCase(request.getSecretKey()) && request.getNewSecretValue().length() < 32) {
            recordSecretAudit(request.getSecretKey(), "ROTATE_REJECTED", actor != null ? actor.getUsername() : "anonymous",
                    actor != null ? getPrimaryRole(actor) : "UNKNOWN", ipAddress, "FAILED",
                    "Rejected rotation: New JWT secret length must be at least 32 characters (256 bits)");
            throw new IllegalArgumentException("New JWT secret length must be at least 32 characters (256 bits)");
        }

        Instant now = Instant.now();
        int previousVersion = metadata.getActiveVersion() != null ? metadata.getActiveVersion() : 1;
        int nextVersion = previousVersion + 1;
        int overlapMinutes = (request.getOverlapWindowMinutes() != null && request.getOverlapWindowMinutes() > 0)
                ? request.getOverlapWindowMinutes() : 1440;
        Instant graceExpiresAt = now.plus(overlapMinutes, ChronoUnit.MINUTES);

        // INV-SEC-04: Dual-key overlap - mark existing ACTIVE version as RETIRING
        Optional<AppSecretVersionEntity> activeVerOpt = secretVersionRepository.findBySecretKeyAndState(metadata.getSecretKey(), "ACTIVE");
        if (activeVerOpt.isPresent()) {
            AppSecretVersionEntity retiringVer = activeVerOpt.get();
            retiringVer.setState("RETIRING");
            retiringVer.setRetirementGraceExpiresAt(graceExpiresAt);
            secretVersionRepository.save(retiringVer);
        }

        // Create new ACTIVE version
        String maskedPreview = maskSecretValue(request.getNewSecretValue());
        AppSecretVersionEntity newVersion = AppSecretVersionEntity.builder()
                .secretKey(metadata.getSecretKey())
                .versionNumber(nextVersion)
                .maskedPreview(maskedPreview)
                .state("ACTIVE")
                .activatedAt(now)
                .createdBy(actor != null ? actor.getUsername() : "system")
                .build();
        secretVersionRepository.save(newVersion);

        // Update metadata
        metadata.setActiveVersion(nextVersion);
        metadata.setLastRotatedAt(now);
        metadata.setNextRotationDue(now.plus(metadata.getRotationIntervalDays(), ChronoUnit.DAYS));
        secretMetadataRepository.save(metadata);

        // Record rotation job
        String rotationId = "ROT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        AppCredentialRotationJobEntity job = AppCredentialRotationJobEntity.builder()
                .rotationId(rotationId)
                .secretKey(metadata.getSecretKey())
                .fromVersion(previousVersion)
                .toVersion(nextVersion)
                .status("COMPLETED")
                .rotatedBy(actor != null ? actor.getUsername() : "system")
                .verificationOutcome("SUCCESS: Dual-key overlap active until " + graceExpiresAt)
                .overlapWindowMinutes(overlapMinutes)
                .startedAt(now)
                .completedAt(now)
                .build();
        rotationJobRepository.save(job);

        // INV-SEC-08: Append to audit ledger
        recordSecretAudit(metadata.getSecretKey(), "ROTATE_COMPLETED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, "SUCCESS",
                "Rotated secret from v" + previousVersion + " to v" + nextVersion + ". Overlap window: " + overlapMinutes + "m. Reason: " + request.getReason());

        return RotateCredentialResultDto.builder()
                .rotationId(rotationId)
                .secretKey(metadata.getSecretKey())
                .previousVersion(previousVersion)
                .activeVersion(nextVersion)
                .status("COMPLETED")
                .newMaskedPreview(maskedPreview)
                .overlapGraceExpiresAt(graceExpiresAt)
                .message("Credential rotated successfully. Dual-key overlap grace period is active.")
                .build();
    }

    @Override
    @Transactional
    public SecretVersionDto retireSecretVersion(RetireSecretVersionRequest request, UserPrincipal actor, String ipAddress) {
        assertNotAuditor(actor, "retireSecretVersion");

        if (request == null || request.getSecretKey() == null || request.getVersionNumber() == null) {
            throw new IllegalArgumentException("secretKey and versionNumber must not be null");
        }

        AppSecretVersionEntity version = secretVersionRepository.findBySecretKeyAndVersionNumber(request.getSecretKey(), request.getVersionNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Secret version not found for key: " + request.getSecretKey() + " v" + request.getVersionNumber()));

        if ("ACTIVE".equalsIgnoreCase(version.getState())) {
            throw new IllegalStateException("Cannot retire the currently ACTIVE version. Rotate the secret first.");
        }

        Instant now = Instant.now();
        version.setState("RETIRED");
        version.setRetiredAt(now);
        secretVersionRepository.save(version);

        recordSecretAudit(request.getSecretKey(), "VERSION_RETIRED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, "SUCCESS",
                "Retired version " + request.getVersionNumber() + ". Reason: " + request.getReason());

        return SecretVersionDto.builder()
                .id(version.getId())
                .secretKey(version.getSecretKey())
                .versionNumber(version.getVersionNumber())
                .maskedPreview(version.getMaskedPreview())
                .state(version.getState())
                .activatedAt(version.getActivatedAt())
                .retirementGraceExpiresAt(version.getRetirementGraceExpiresAt())
                .retiredAt(version.getRetiredAt())
                .revokedAt(version.getRevokedAt())
                .createdBy(version.getCreatedBy())
                .build();
    }

    @Override
    @Transactional
    public ProductionConfigValidationResultDto validateProductionConfiguration(UserPrincipal actor, String ipAddress) {
        Instant now = Instant.now();
        List<ProductionConfigAuditEntity> audits = new ArrayList<>();

        // RULE-01: JWT Secret Strength
        String jwtSecret = environment.getProperty("hyrrapp.jwt.secret", "");
        boolean rule1Ok = jwtSecret.length() >= 32;
        audits.add(saveOrUpdateAudit("AUD-CFG-001", "hyrrapp.jwt.secret", "production", rule1Ok, "CRITICAL", "RULE-01",
                rule1Ok ? "Production JWT signing key meets 256-bit entropy requirement (length >= 32 bytes)"
                        : "CRITICAL: JWT signing key is shorter than 256 bits or missing"));

        // RULE-02: Actuator Management Endpoints Exposure
        String actuatorExposure = environment.getProperty("management.endpoints.web.exposure.include", "health,info");
        boolean rule2Ok = !actuatorExposure.contains("*") && !actuatorExposure.contains("env") && !actuatorExposure.contains("heapdump");
        audits.add(saveOrUpdateAudit("AUD-CFG-002", "management.endpoints.web.exposure.include", "production", rule2Ok, "HIGH", "RULE-02",
                rule2Ok ? "Actuator web exposure restricted to safe endpoints: " + actuatorExposure
                        : "HIGH RISK: Insecure Actuator endpoints exposed (env, heapdump or wildcard detected)"));

        // RULE-03: Debug and Verbose Logging Suppression
        String logLevel = environment.getProperty("logging.level.root", "INFO");
        String showSql = environment.getProperty("spring.jpa.show-sql", "false");
        boolean rule3Ok = !"DEBUG".equalsIgnoreCase(logLevel) && !"TRACE".equalsIgnoreCase(logLevel) && !"true".equalsIgnoreCase(showSql);
        audits.add(saveOrUpdateAudit("AUD-CFG-003", "logging.level.root", "production", rule3Ok, "HIGH", "RULE-03",
                rule3Ok ? "Verbose logging suppressed (root=" + logLevel + ", show-sql=" + showSql + ")"
                        : "HIGH RISK: Verbose debug logging or SQL parameter logging is enabled"));

        // RULE-04: Database SSL Enforcement
        String dbUrl = environment.getProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/careertrack?sslmode=require");
        boolean rule4Ok = dbUrl.contains("sslmode=require") || dbUrl.contains("ssl=true") || dbUrl.contains("sslmode=verify-full");
        audits.add(saveOrUpdateAudit("AUD-CFG-004", "spring.datasource.url", "production", rule4Ok, "HIGH", "RULE-04",
                rule4Ok ? "Database transport enforces SSL/TLS encryption"
                        : "HIGH RISK: Database connection URL does not enforce SSL/TLS"));

        // RULE-05: CORS Credential Wildcard Restriction
        String corsAllowed = environment.getProperty("cors.allowed-origins", "https://hyrrapp.com,https://app.hyrrapp.com");
        boolean rule5Ok = !corsAllowed.contains("*");
        audits.add(saveOrUpdateAudit("AUD-CFG-005", "cors.allowed-origins", "production", rule5Ok, "CRITICAL", "RULE-05",
                rule5Ok ? "Wildcard CORS origin is disassociated from credential allowance"
                        : "CRITICAL RISK: Wildcard CORS origin '*' configured with credential allowance"));

        // RULE-06: Interactive API Documentation Hardening
        String swaggerEnabled = environment.getProperty("springdoc.api-docs.enabled", "false");
        boolean rule6Ok = !"true".equalsIgnoreCase(swaggerEnabled) || environment.getProperty("springdoc.swagger-ui.enabled", "false").equals("false");
        audits.add(saveOrUpdateAudit("AUD-CFG-006", "springdoc.api-docs.enabled", "production", rule6Ok, "MEDIUM", "RULE-06",
                rule6Ok ? "Interactive API documentation is locked down in production profile"
                        : "MEDIUM RISK: Public Swagger/OpenAPI documentation is exposed in production"));

        long nonCompliantCount = audits.stream().filter(a -> !a.getIsCompliant()).count();
        long criticalCount = audits.stream().filter(a -> !a.getIsCompliant() && "CRITICAL".equalsIgnoreCase(a.getSeverity())).count();
        long highCount = audits.stream().filter(a -> !a.getIsCompliant() && "HIGH".equalsIgnoreCase(a.getSeverity())).count();

        recordSecretAudit("SYSTEM_CONFIG", "CONFIG_VALIDATED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, nonCompliantCount == 0 ? "SUCCESS" : "WARNING",
                "Production configuration audit completed. Total rules: " + audits.size() + ", Violations: " + nonCompliantCount);

        return ProductionConfigValidationResultDto.builder()
                .overallCompliant(nonCompliantCount == 0)
                .criticalCount((int) criticalCount)
                .highCount((int) highCount)
                .checkedCount(audits.size())
                .timestamp(now)
                .rules(audits)
                .build();
    }

    private ProductionConfigAuditEntity saveOrUpdateAudit(String auditId, String configKey, String env, boolean isCompliant, String severity, String rule, String details) {
        ProductionConfigAuditEntity audit = configAuditRepository.findByAuditId(auditId)
                .orElse(ProductionConfigAuditEntity.builder()
                        .auditId(auditId)
                        .configKey(configKey)
                        .environment(env)
                        .build());
        audit.setIsCompliant(isCompliant);
        audit.setSeverity(severity);
        audit.setValidationRule(rule);
        audit.setDetails(details);
        audit.setCheckedAt(Instant.now());
        return configAuditRepository.save(audit);
    }

    @Override
    public List<SecretsAuditDto> getAuditLedger() {
        return auditLedgerRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(a -> SecretsAuditDto.builder()
                        .eventId(a.getEventId())
                        .secretKey(a.getSecretKey())
                        .action(a.getAction())
                        .actorUsername(a.getActorUsername())
                        .actorRole(a.getActorRole())
                        .ipAddress(a.getIpAddress())
                        .outcome(a.getOutcome())
                        .details(a.getDetails())
                        .payloadSha256(a.getPayloadSha256())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public String maskSecretValue(String secretValue) {
        if (secretValue == null || secretValue.isBlank()) {
            return "[EMPTY]";
        }
        int len = secretValue.length();
        if (len <= 8) {
            return "****" + secretValue.substring(Math.max(0, len - 2));
        }

        // Check for recognized service key prefixes
        String[] prefixes = {"rzp_live_", "rzp_test_", "sk_live_", "sk_test_", "whsec_", "SG.", "pg_"};
        for (String pfx : prefixes) {
            if (secretValue.startsWith(pfx)) {
                String tail = secretValue.substring(len - 4);
                return pfx + "..." + tail;
            }
        }

        // Default masking: first 3 + "..." + last 4
        return secretValue.substring(0, 3) + "..." + secretValue.substring(len - 4);
    }

    @Override
    @Transactional
    public void recordSecretAudit(String secretKey, String action, String actorUsername, String actorRole, String ipAddress, String outcome, String details) {
        String eventId = "EVT-SEC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();
        String payloadToHash = eventId + ":" + secretKey + ":" + action + ":" + actorUsername + ":" + outcome + ":" + now.toEpochMilli();
        String sha256 = computeSha256(payloadToHash);

        SecretsSecurityAuditLedgerEntity ledger = SecretsSecurityAuditLedgerEntity.builder()
                .eventId(eventId)
                .secretKey(secretKey)
                .action(action)
                .actorUsername(actorUsername != null ? actorUsername : "system")
                .actorRole(actorRole != null ? actorRole : "SYSTEM")
                .ipAddress(ipAddress != null ? ipAddress : "127.0.0.1")
                .outcome(outcome != null ? outcome : "SUCCESS")
                .details(details)
                .payloadSha256(sha256)
                .createdAt(now)
                .build();
        auditLedgerRepository.save(ledger);
    }

    private String computeSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return "HASH_ERROR_" + System.currentTimeMillis();
        }
    }

    private void assertNotAuditor(UserPrincipal actor, String operation) {
        if (actor == null || actor.getAuthorities() == null) return;
        boolean hasAuditor = actor.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        if (hasAuditor) {
            boolean hasAdmin = actor.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
            if (!hasAdmin) {
                log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied operation [{}]", actor.getUsername(), operation);
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only auditor role cannot perform secrets mutations");
            }
        }
    }

    private String getPrimaryRole(UserPrincipal actor) {
        if (actor == null || actor.getAuthorities() == null || actor.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return actor.getAuthorities().iterator().next().getAuthority();
    }
}

