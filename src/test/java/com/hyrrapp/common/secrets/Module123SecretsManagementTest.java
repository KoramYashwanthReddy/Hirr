package com.hyrrapp.common.secrets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.secrets.dto.*;
import com.hyrrapp.common.secrets.entity.*;
import com.hyrrapp.common.secrets.repository.*;
import com.hyrrapp.common.secrets.service.impl.SecretsManagementServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.env.Environment;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module123SecretsManagementTest {

    @Mock
    private AppSecretMetadataRepository secretMetadataRepository;

    @Mock
    private AppSecretVersionRepository secretVersionRepository;

    @Mock
    private AppCredentialRotationJobRepository rotationJobRepository;

    @Mock
    private ProductionConfigAuditRepository configAuditRepository;

    @Mock
    private SecretsSecurityAuditLedgerRepository auditLedgerRepository;

    @Mock
    private Environment environment;

    private SecretsManagementServiceImpl secretsService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        secretsService = new SecretsManagementServiceImpl(
                secretMetadataRepository,
                secretVersionRepository,
                rotationJobRepository,
                configAuditRepository,
                auditLedgerRepository,
                environment,
                new ObjectMapper()
        );
        secretsService.init();

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Scenario 01: Catalog retrieval returns valid Phase 25 identity and 8 invariants")
    void testScenario01_GetCatalog() {
        SecretsCatalogDto catalog = secretsService.getCatalog();
        assertNotNull(catalog);
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertEquals(25, catalog.getPhase());
        assertEquals("MODULE-123", catalog.getModuleCode());
        assertTrue(catalog.getInvariants().size() >= 8);
        assertTrue(catalog.getSecretCategories().size() >= 6);
        assertTrue(catalog.getComplianceRules().size() >= 6);
    }

    @Test
    @DisplayName("Scenario 02: Secrets summary calculation computes hygiene score and active secrets")
    void testScenario02_GetSummary() {
        Instant now = Instant.now();
        List<AppSecretMetadataEntity> mockSecrets = List.of(
                AppSecretMetadataEntity.builder().id(1L).secretKey("jwt.signing.secret").status("ACTIVE").nextRotationDue(now.plus(10, ChronoUnit.DAYS)).build(),
                AppSecretMetadataEntity.builder().id(2L).secretKey("datasource.postgres.password").status("ACTIVE").nextRotationDue(now.plus(50, ChronoUnit.DAYS)).build()
        );
        when(secretMetadataRepository.findAll()).thenReturn(mockSecrets);
        when(rotationJobRepository.findByStatusOrderByStartedAtDesc("IN_PROGRESS")).thenReturn(List.of());
        when(configAuditRepository.findByIsCompliant(false)).thenReturn(List.of());

        SecretsSummaryDto summary = secretsService.getSummary();
        assertNotNull(summary);
        assertEquals(2, summary.getTotalSecrets());
        assertEquals(2, summary.getActiveSecrets());
        assertEquals(0, summary.getInFlightRotations());
        assertEquals(0, summary.getInsecureConfigCount());
        assertEquals(100, summary.getHygieneScore());
    }

    @Test
    @DisplayName("Scenario 03: Secrets metadata retrieval returns active masked previews and version counts")
    void testScenario03_GetSecretsMetadata() {
        AppSecretMetadataEntity meta = AppSecretMetadataEntity.builder()
                .id(1L)
                .secretKey("datasource.postgres.password")
                .category("DATABASE_CREDENTIAL")
                .activeVersion(1)
                .status("ACTIVE")
                .build();
        when(secretMetadataRepository.findAll()).thenReturn(List.of(meta));

        AppSecretVersionEntity ver = AppSecretVersionEntity.builder()
                .id(10L)
                .secretKey("datasource.postgres.password")
                .versionNumber(1)
                .maskedPreview("pg_...b3c2")
                .state("ACTIVE")
                .build();
        when(secretVersionRepository.findBySecretKeyOrderByVersionNumberDesc("datasource.postgres.password"))
                .thenReturn(List.of(ver));

        List<SecretMetadataDto> result = secretsService.getSecretsMetadata();
        assertEquals(1, result.size());
        assertEquals("datasource.postgres.password", result.get(0).getSecretKey());
        assertEquals("pg_...b3c2", result.get(0).getActiveMaskedPreview());
        assertEquals(1, result.get(0).getVersionCount());
    }

    @Test
    @DisplayName("Scenario 04: Secret versions retrieval lists key lifecycle history in descending order")
    void testScenario04_GetSecretVersions() {
        AppSecretVersionEntity v1 = AppSecretVersionEntity.builder().id(1L).secretKey("jwt.signing.secret").versionNumber(1).state("RETIRED").maskedPreview("jwt_...0001").build();
        AppSecretVersionEntity v2 = AppSecretVersionEntity.builder().id(2L).secretKey("jwt.signing.secret").versionNumber(2).state("ACTIVE").maskedPreview("jwt_...0002").build();
        when(secretVersionRepository.findBySecretKeyOrderByVersionNumberDesc("jwt.signing.secret"))
                .thenReturn(List.of(v2, v1));

        List<SecretVersionDto> versions = secretsService.getSecretVersions("jwt.signing.secret");
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).getVersionNumber());
        assertEquals("ACTIVE", versions.get(0).getState());
        assertEquals(1, versions.get(1).getVersionNumber());
        assertEquals("RETIRED", versions.get(1).getState());
    }

    @Test
    @DisplayName("Scenario 05: Safe dual-key credential rotation transitions outgoing key to RETIRING")
    void testScenario05_RotateCredential_DualKeyOverlap() {
        AppSecretMetadataEntity meta = AppSecretMetadataEntity.builder()
                .id(1L)
                .secretKey("jwt.signing.secret")
                .activeVersion(1)
                .rotationIntervalDays(30)
                .status("ACTIVE")
                .build();
        when(secretMetadataRepository.findBySecretKey("jwt.signing.secret")).thenReturn(Optional.of(meta));

        AppSecretVersionEntity activeVer = AppSecretVersionEntity.builder()
                .id(10L)
                .secretKey("jwt.signing.secret")
                .versionNumber(1)
                .maskedPreview("jwt_...prev")
                .state("ACTIVE")
                .build();
        when(secretVersionRepository.findBySecretKeyAndState("jwt.signing.secret", "ACTIVE")).thenReturn(Optional.of(activeVer));

        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .secretKey("jwt.signing.secret")
                .newSecretValue("my-super-secure-production-jwt-signing-key-32bytes!")
                .overlapWindowMinutes(1440)
                .reason("Scheduled 30-day rotation")
                .build();

        RotateCredentialResultDto result = secretsService.rotateCredential(req, adminPrincipal, "192.168.1.100");

        assertNotNull(result);
        assertEquals(1, result.getPreviousVersion());
        assertEquals(2, result.getActiveVersion());
        assertEquals("COMPLETED", result.getStatus());
        assertNotNull(result.getOverlapGraceExpiresAt());

        // Verify outgoing key was transitioned to RETIRING
        assertEquals("RETIRING", activeVer.getState());
        assertNotNull(activeVer.getRetirementGraceExpiresAt());
        verify(secretVersionRepository).save(activeVer);
    }

    @Test
    @DisplayName("Scenario 06: Rotation creates new ACTIVE version with safe masked preview")
    void testScenario06_RotateCredential_CreatesNewActiveVersion() {
        AppSecretMetadataEntity meta = AppSecretMetadataEntity.builder()
                .id(2L)
                .secretKey("datasource.postgres.password")
                .activeVersion(1)
                .rotationIntervalDays(90)
                .status("ACTIVE")
                .build();
        when(secretMetadataRepository.findBySecretKey("datasource.postgres.password")).thenReturn(Optional.of(meta));
        when(secretVersionRepository.findBySecretKeyAndState("datasource.postgres.password", "ACTIVE")).thenReturn(Optional.empty());

        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .secretKey("datasource.postgres.password")
                .newSecretValue("pg_super_secret_db_pass_2026")
                .overlapWindowMinutes(2880)
                .reason("Quarterly password rotation")
                .build();

        RotateCredentialResultDto result = secretsService.rotateCredential(req, adminPrincipal, "127.0.0.1");

        ArgumentCaptor<AppSecretVersionEntity> verCaptor = ArgumentCaptor.forClass(AppSecretVersionEntity.class);
        verify(secretVersionRepository).save(verCaptor.capture());

        AppSecretVersionEntity saved = verCaptor.getValue();
        assertEquals(2, saved.getVersionNumber());
        assertEquals("ACTIVE", saved.getState());
        assertTrue(saved.getMaskedPreview().startsWith("pg_..."));
        assertEquals("admin@hyrrapp.com", saved.getCreatedBy());
    }

    @Test
    @DisplayName("Scenario 07: Rotation records completed rotation job with audit details")
    void testScenario07_RotateCredential_JobRecorded() {
        AppSecretMetadataEntity meta = AppSecretMetadataEntity.builder()
                .id(3L)
                .secretKey("redis.cluster.password")
                .activeVersion(1)
                .rotationIntervalDays(90)
                .status("ACTIVE")
                .build();
        when(secretMetadataRepository.findBySecretKey("redis.cluster.password")).thenReturn(Optional.of(meta));

        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .secretKey("redis.cluster.password")
                .newSecretValue("redis_high_entropy_secret_token_123")
                .reason("Redis cluster key refresh")
                .build();

        secretsService.rotateCredential(req, adminPrincipal, "10.0.0.5");

        ArgumentCaptor<AppCredentialRotationJobEntity> jobCaptor = ArgumentCaptor.forClass(AppCredentialRotationJobEntity.class);
        verify(rotationJobRepository).save(jobCaptor.capture());

        AppCredentialRotationJobEntity savedJob = jobCaptor.getValue();
        assertEquals("redis.cluster.password", savedJob.getSecretKey());
        assertEquals(1, savedJob.getFromVersion());
        assertEquals(2, savedJob.getToVersion());
        assertEquals("COMPLETED", savedJob.getStatus());
        assertEquals("admin@hyrrapp.com", savedJob.getRotatedBy());
    }

    @Test
    @DisplayName("Scenario 08: Zero Plaintext Secret Exposure masks credentials correctly")
    void testScenario08_ZeroPlaintextSecretExposure() {
        assertEquals("rzp_live_...4f8a", secretsService.maskSecretValue("rzp_live_1234567890abcdef4f8a"));
        assertEquals("sk_live_...9921", secretsService.maskSecretValue("sk_live_verysecretstripekey9921"));
        assertEquals("whsec_...19d2", secretsService.maskSecretValue("whsec_somewebhooksecretmaterial19d2"));
        assertEquals("SG....8b9c", secretsService.maskSecretValue("SG.verylongsendgridapikeyvalue8b9c"));
        assertEquals("jwt...4321", secretsService.maskSecretValue("jwt_secret_token_signing_key_4321"));
        assertEquals("****99", secretsService.maskSecretValue("short99"));
        assertEquals("[EMPTY]", secretsService.maskSecretValue(""));
        assertEquals("[EMPTY]", secretsService.maskSecretValue(null));
    }

    @Test
    @DisplayName("Scenario 09: Sub-256-bit JWT signing keys are blocked with IllegalArgumentException")
    void testScenario09_EntropyCheckBlocksShortJwtKey() {
        AppSecretMetadataEntity meta = AppSecretMetadataEntity.builder()
                .id(1L)
                .secretKey("jwt.signing.secret")
                .activeVersion(1)
                .status("ACTIVE")
                .build();
        when(secretMetadataRepository.findBySecretKey("jwt.signing.secret")).thenReturn(Optional.of(meta));

        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .secretKey("jwt.signing.secret")
                .newSecretValue("short_weak_key_123") // only 18 chars (< 32)
                .reason("Attempt weak rotation")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                secretsService.rotateCredential(req, adminPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("at least 32 characters (256 bits)"));
    }

    @Test
    @DisplayName("Scenario 10: Auditor Zero-Mutation Guard blocks auditor from rotating credentials")
    void testScenario10_AuditorZeroMutationGuard_RotateBlocked() {
        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .secretKey("jwt.signing.secret")
                .newSecretValue("valid_high_entropy_secret_32_characters_long!")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                secretsService.rotateCredential(req, auditorPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("Scenario 11: Auditor Zero-Mutation Guard blocks auditor from retiring secret versions")
    void testScenario11_AuditorZeroMutationGuard_RetireBlocked() {
        RetireSecretVersionRequest req = RetireSecretVersionRequest.builder()
                .secretKey("jwt.signing.secret")
                .versionNumber(1)
                .reason("Retire test")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                secretsService.retireSecretVersion(req, auditorPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
    }

    @Test
    @DisplayName("Scenario 12: Retiring an currently active key without prior rotation is rejected")
    void testScenario12_RetireActiveVersionRejected() {
        AppSecretVersionEntity activeVer = AppSecretVersionEntity.builder()
                .id(10L)
                .secretKey("sendgrid.api.key")
                .versionNumber(1)
                .state("ACTIVE")
                .build();
        when(secretVersionRepository.findBySecretKeyAndVersionNumber("sendgrid.api.key", 1))
                .thenReturn(Optional.of(activeVer));

        RetireSecretVersionRequest req = RetireSecretVersionRequest.builder()
                .secretKey("sendgrid.api.key")
                .versionNumber(1)
                .reason("Premature retire")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                secretsService.retireSecretVersion(req, adminPrincipal, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("Cannot retire the currently ACTIVE version"));
    }

    @Test
    @DisplayName("Scenario 13: Retiring a retiring version succeeds and sets RETIRED state")
    void testScenario13_RetireRetiringVersionSucceeds() {
        AppSecretVersionEntity retiringVer = AppSecretVersionEntity.builder()
                .id(11L)
                .secretKey("sendgrid.api.key")
                .versionNumber(1)
                .state("RETIRING")
                .build();
        when(secretVersionRepository.findBySecretKeyAndVersionNumber("sendgrid.api.key", 1))
                .thenReturn(Optional.of(retiringVer));

        RetireSecretVersionRequest req = RetireSecretVersionRequest.builder()
                .secretKey("sendgrid.api.key")
                .versionNumber(1)
                .reason("Overlap window completed")
                .build();

        SecretVersionDto result = secretsService.retireSecretVersion(req, adminPrincipal, "127.0.0.1");

        assertNotNull(result);
        assertEquals("RETIRED", result.getState());
        assertNotNull(result.getRetiredAt());
        verify(secretVersionRepository).save(retiringVer);
    }

    @Test
    @DisplayName("Scenario 14: Production configuration validation evaluates all compliance rules")
    void testScenario14_ValidateProductionConfiguration() {
        when(environment.getProperty("hyrrapp.jwt.secret", "")).thenReturn("my-32-byte-secret-for-jwt-signing-256bits");
        when(environment.getProperty("management.endpoints.web.exposure.include", "health,info")).thenReturn("health,info");
        when(environment.getProperty("logging.level.root", "INFO")).thenReturn("INFO");
        when(environment.getProperty("spring.jpa.show-sql", "false")).thenReturn("false");
        when(environment.getProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/careertrack?sslmode=require"))
                .thenReturn("jdbc:postgresql://postgres.prod.hyrrapp.com:5432/careertrack?sslmode=require");
        when(environment.getProperty("cors.allowed-origins", "https://hyrrapp.com,https://app.hyrrapp.com"))
                .thenReturn("https://hyrrapp.com,https://app.hyrrapp.com");
        when(environment.getProperty("springdoc.api-docs.enabled", "false")).thenReturn("false");

        when(configAuditRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProductionConfigValidationResultDto result = secretsService.validateProductionConfiguration(adminPrincipal, "127.0.0.1");

        assertNotNull(result);
        assertTrue(result.getOverallCompliant());
        assertEquals(0, result.getCriticalCount());
        assertEquals(0, result.getHighCount());
        assertEquals(6, result.getCheckedCount());
    }

    @Test
    @DisplayName("Scenario 15: SHA-256 cryptographic audit ledger writes append-only entries")
    void testScenario15_CryptographicAuditLedgerSha256() {
        secretsService.recordSecretAudit("jwt.signing.secret", "ROTATE_COMPLETED", "admin", "ROLE_ADMIN", "127.0.0.1", "SUCCESS", "Rotated key");

        ArgumentCaptor<SecretsSecurityAuditLedgerEntity> ledgerCaptor = ArgumentCaptor.forClass(SecretsSecurityAuditLedgerEntity.class);
        verify(auditLedgerRepository).save(ledgerCaptor.capture());

        SecretsSecurityAuditLedgerEntity saved = ledgerCaptor.getValue();
        assertNotNull(saved);
        assertEquals("jwt.signing.secret", saved.getSecretKey());
        assertEquals("ROTATE_COMPLETED", saved.getAction());
        assertNotNull(saved.getPayloadSha256());
        assertEquals(64, saved.getPayloadSha256().length()); // SHA-256 is 64 hex characters
    }

    @Test
    @DisplayName("Scenario 16: Security evaluator grants admin rights while enforcing auditor read-only guard")
    void testScenario16_SecurityEvaluatorRoleEnforcement() {
        // canViewSecretsDashboard
        assertTrue(securityEvaluator.canViewSecretsDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canViewSecretsDashboard(auditorPrincipal));
        assertFalse(securityEvaluator.canViewSecretsDashboard(regularUserPrincipal));

        // canManageSecrets
        assertTrue(securityEvaluator.canManageSecrets(adminPrincipal));
        assertFalse(securityEvaluator.canManageSecrets(auditorPrincipal), "Auditor must be blocked by Auditor Zero-Mutation Guard");
        assertFalse(securityEvaluator.canManageSecrets(regularUserPrincipal));

        // canRotateCredentials
        assertTrue(securityEvaluator.canRotateCredentials(adminPrincipal));
        assertFalse(securityEvaluator.canRotateCredentials(auditorPrincipal), "Auditor must be blocked by Auditor Zero-Mutation Guard");
        assertFalse(securityEvaluator.canRotateCredentials(regularUserPrincipal));
    }
}

