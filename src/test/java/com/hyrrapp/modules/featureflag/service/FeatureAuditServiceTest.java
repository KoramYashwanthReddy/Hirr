package com.hyrrapp.modules.featureflag.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import com.hyrrapp.modules.featureflag.repository.FeatureAuditLogRepository;
import com.hyrrapp.modules.featureflag.service.impl.FeatureAuditServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureAuditServiceTest {

    @Mock
    private FeatureAuditLogRepository auditLogRepository;

    @Spy
    private AuditSanitizer auditSanitizer = new AuditSanitizer(new ObjectMapper());

    @Spy
    private AuditIntegrityService integrityService = new AuditIntegrityService();

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    @InjectMocks
    private FeatureAuditServiceImpl auditService;

    private FeatureAuditLog sampleLog;

    @BeforeEach
    void setUp() {
        sampleLog = FeatureAuditLog.builder()
                .id(1L)
                .eventId(UUID.randomUUID().toString())
                .category(AuditCategory.CONFIGURATION)
                .action("FEATURE_FLAG_CREATED")
                .resourceType(AuditResourceType.FEATURE_FLAG)
                .resourceId("10")
                .featureKey("AI_RESUME_PARSER")
                .environmentKey("Production")
                .actorId(1L)
                .actorEmail("superadmin@hyrrapp.com")
                .actorRole("SUPER_ADMIN")
                .ipAddress("127.0.0.1")
                .correlationId("test-correlation-123")
                .outcome(AuditOutcome.SUCCESS)
                .reasonCode("INITIAL_SEED")
                .changeSummary("Created feature flag AI_RESUME_PARSER")
                .previousHash(AuditIntegrityService.GENESIS_HASH)
                .recordHash("sample-hash-123")
                .timestamp(Instant.now())
                .build();
    }

    @Test
    @DisplayName("Should create and persist audit event with valid SHA-256 hash chaining")
    void shouldRecordAuditEventWithHashChaining() {
        when(auditLogRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());
        when(auditLogRepository.save(any(FeatureAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> before = Map.of("enabled", false);
        Map<String, Object> after = Map.of("enabled", true);

        auditService.recordEvent(
                AuditCategory.LIFECYCLE,
                "FEATURE_FLAG_ENABLED",
                AuditResourceType.FEATURE_FLAG,
                "10",
                "AI_RESUME_PARSER",
                "Production",
                null,
                1L,
                "superadmin@hyrrapp.com",
                "SUPER_ADMIN",
                AuditOutcome.SUCCESS,
                "RAMP_UP",
                "Enabled flag AI_RESUME_PARSER",
                before,
                after
        );

        ArgumentCaptor<FeatureAuditLog> captor = ArgumentCaptor.forClass(FeatureAuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        FeatureAuditLog saved = captor.getValue();
        assertThat(saved.getEventId()).isNotBlank();
        assertThat(saved.getAction()).isEqualTo("FEATURE_FLAG_ENABLED");
        assertThat(saved.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(saved.getPreviousHash()).isEqualTo(AuditIntegrityService.GENESIS_HASH);
        assertThat(saved.getRecordHash()).isNotBlank();
        assertThat(saved.getRecordHash()).hasSize(64); // SHA-256 hex string
        assertThat(saved.getDiffSummary()).contains("enabled: 'false' -> 'true'");
    }

    @Test
    @DisplayName("Should redact sensitive fields like passwords, tokens, API keys in before/after states")
    void shouldRedactSensitiveFieldsInAuditSnapshot() {
        Map<String, Object> stateWithSecrets = new HashMap<>();
        stateWithSecrets.put("name", "Test Flag");
        stateWithSecrets.put("apiKey", "super-secret-key-12345");
        stateWithSecrets.put("jwtToken", "Bearer eyJhbGciOiJIUzI1NiJ9...");
        stateWithSecrets.put("password", "p@ssword123");

        String sanitizedJson = auditSanitizer.sanitizeAndSerialize(stateWithSecrets);

        assertThat(sanitizedJson).doesNotContain("super-secret-key-12345");
        assertThat(sanitizedJson).doesNotContain("p@ssword123");
        assertThat(sanitizedJson).contains("[REDACTED]");
    }

    @Test
    @DisplayName("Should calculate and verify single record hash correctly")
    void shouldVerifySingleRecordHash() {
        Instant now = Instant.now();
        String eventId = UUID.randomUUID().toString();
        String before = "{\"enabled\":false}";
        String after = "{\"enabled\":true}";

        String hash = integrityService.calculateRecordHash(
                eventId, now, "FEATURE_FLAG_ENABLED", "FEATURE_FLAG", "10",
                "AI_RESUME_PARSER", "admin@hyrr.io", "SUCCESS", before, after,
                AuditIntegrityService.GENESIS_HASH
        );

        FeatureAuditLog log = FeatureAuditLog.builder()
                .eventId(eventId)
                .timestamp(now)
                .action("FEATURE_FLAG_ENABLED")
                .resourceType(AuditResourceType.FEATURE_FLAG)
                .resourceId("10")
                .featureKey("AI_RESUME_PARSER")
                .actorEmail("admin@hyrr.io")
                .outcome(AuditOutcome.SUCCESS)
                .beforeState(before)
                .afterState(after)
                .previousHash(AuditIntegrityService.GENESIS_HASH)
                .recordHash(hash)
                .build();

        boolean isValid = integrityService.verifyRecord(log);
        assertThat(isValid).isTrue();

        // Alter after state (tampering test)
        log.setAfterState("{\"enabled\":false,\"tampered\":true}");
        boolean isTampered = integrityService.verifyRecord(log);
        assertThat(isTampered).isFalse();
    }

    @Test
    @DisplayName("Should detect broken chain and tampered records in verifyChain")
    void shouldDetectBrokenChainInVerification() {
        Instant now = Instant.now();

        // 1. Genesis record
        String id1 = UUID.randomUUID().toString();
        String hash1 = integrityService.calculateRecordHash(id1, now, "ACTION_1", "FEATURE_FLAG", "1", "FLAG_1", "admin@hyrr.io", "SUCCESS", null, null, AuditIntegrityService.GENESIS_HASH);
        FeatureAuditLog log1 = FeatureAuditLog.builder().id(1L).eventId(id1).timestamp(now).action("ACTION_1").resourceType(AuditResourceType.FEATURE_FLAG).resourceId("1").featureKey("FLAG_1").actorEmail("admin@hyrr.io").outcome(AuditOutcome.SUCCESS).previousHash(AuditIntegrityService.GENESIS_HASH).recordHash(hash1).build();

        // 2. Chained record
        String id2 = UUID.randomUUID().toString();
        String hash2 = integrityService.calculateRecordHash(id2, now, "ACTION_2", "FEATURE_FLAG", "2", "FLAG_2", "admin@hyrr.io", "SUCCESS", null, null, hash1);
        FeatureAuditLog log2 = FeatureAuditLog.builder().id(2L).eventId(id2).timestamp(now).action("ACTION_2").resourceType(AuditResourceType.FEATURE_FLAG).resourceId("2").featureKey("FLAG_2").actorEmail("admin@hyrr.io").outcome(AuditOutcome.SUCCESS).previousHash(hash1).recordHash(hash2).build();

        AuditIntegrityReportResponse reportValid = integrityService.verifyChain(List.of(log1, log2));
        assertThat(reportValid.getStatus()).isEqualTo("VERIFIED");
        assertThat(reportValid.getVerifiedRecords()).isEqualTo(2);
        assertThat(reportValid.getInvalidRecords()).isEqualTo(0);

        // Tamper with record 2 previousHash
        log2.setPreviousHash("tampered-hash-xxxx");
        AuditIntegrityReportResponse reportTampered = integrityService.verifyChain(List.of(log1, log2));
        assertThat(reportTampered.getStatus()).isEqualTo("TAMPER_DETECTED");
        assertThat(reportTampered.getInvalidRecords()).isGreaterThan(0);
        assertThat(reportTampered.getBrokenChainAtEventId()).isEqualTo(id2);
    }

    @Test
    @DisplayName("Should record security events with independent transaction propagation")
    void shouldRecordSecurityEvent() {
        when(auditLogRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(sampleLog));
        when(auditLogRepository.save(any(FeatureAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        auditService.recordSecurityEvent(
                "UNAUTHORIZED_ACCESS_ATTEMPT",
                AuditResourceType.SECURITY_EVENT,
                null,
                "AI_RESUME_PARSER",
                "attacker@malicious.com",
                "198.51.100.1",
                "corr-sec-999",
                "FORBIDDEN",
                "Attempted write on feature flags without SUPER_ADMIN credentials"
        );

        ArgumentCaptor<FeatureAuditLog> captor = ArgumentCaptor.forClass(FeatureAuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        FeatureAuditLog saved = captor.getValue();
        assertThat(saved.getCategory()).isEqualTo(AuditCategory.SECURITY);
        assertThat(saved.getOutcome()).isEqualTo(AuditOutcome.FAILURE);
        assertThat(saved.getActorEmail()).isEqualTo("attacker@malicious.com");
        assertThat(saved.getPreviousHash()).isEqualTo(sampleLog.getRecordHash());
    }

    @Test
    @DisplayName("Should prevent CSV formula injection (CWE-1236)")
    void shouldPreventCsvFormulaInjection() {
        FeatureAuditLog formulaLog = FeatureAuditLog.builder()
                .id(2L)
                .eventId(UUID.randomUUID().toString())
                .category(AuditCategory.CONFIGURATION)
                .action("=cmd|'/C calc'!A0")
                .resourceType(AuditResourceType.FEATURE_FLAG)
                .resourceId("+123456789")
                .featureKey("@SUM(A1:A10)")
                .actorEmail("-malicious@hyrr.io")
                .outcome(AuditOutcome.SUCCESS)
                .changeSummary("Formula test")
                .correlationId("corr-1")
                .timestamp(Instant.now())
                .build();

        Page<FeatureAuditLog> page = new PageImpl<>(List.of(formulaLog));
        when(auditLogRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        byte[] csvBytes = auditService.exportCsv(null, null, null, null, null, null, null, null, null, null, 10);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        // Ensure dangerous formula prefixes are escaped with prepended single quote
        assertThat(csv).contains("=\"'=cmd|'/C calc'!A0\"");
        assertThat(csv).contains("\"'+123456789\"");
        assertThat(csv).contains("\"'@SUM(A1:A10)\"");
        assertThat(csv).contains("\"'-malicious@hyrr.io\"");
    }

    @Test
    @DisplayName("Should search logs with pagination and filters")
    void shouldSearchLogsWithFilters() {
        Page<FeatureAuditLog> page = new PageImpl<>(List.of(sampleLog));
        when(auditLogRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<FeatureAuditResponse> response = auditService.searchLogs(
                0, 10, "AI_RESUME", AuditCategory.CONFIGURATION, null, AuditOutcome.SUCCESS,
                AuditResourceType.FEATURE_FLAG, "AI_RESUME_PARSER", "Production", null,
                null, null, null, null
        );

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getFeatureKey()).isEqualTo("AI_RESUME_PARSER");
    }
}
