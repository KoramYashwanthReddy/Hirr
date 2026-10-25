package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.model.GovernanceAuditLog;
import com.hyrrapp.governance.service.impl.AuditIntegrityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Unit Tests — Audit Integrity HMAC-SHA256 Hash Chaining & Compliance")
class AuditIntegrityAndChainingUnitTest {

    private AuditIntegrityServiceImpl integrityService;

    @BeforeEach
    void setUp() {
        integrityService = new AuditIntegrityServiceImpl();
        ReflectionTestUtils.setField(integrityService, "integritySecret", "TestSecretKey-Audit-2026");
    }

    @Test
    @DisplayName("Compute Hash with Genesis Block produces deterministic HMAC-SHA256 hex string")
    void testComputeHashGenesis() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 25, 12, 0, 0);
        GovernanceAuditLog log = GovernanceAuditLog.builder()
                .eventRef("AUD-GENESIS-1")
                .actorEmail("superadmin@hyrrapp.com")
                .action("SYSTEM_INITIALIZATION")
                .outcome("SUCCESS")
                .severity("INFO")
                .timestamp(now)
                .build();

        String hash1 = integrityService.computeHash(log, "GENESIS_BLOCK");
        String hash2 = integrityService.computeHash(log, "GENESIS_BLOCK");

        assertThat(hash1).isNotNull().hasSize(64);
        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    @DisplayName("Hash Chaining and Integrity Verification on Valid Chain")
    void testValidChainVerification() {
        LocalDateTime baseTime = LocalDateTime.of(2026, 10, 25, 12, 0, 0);
        List<GovernanceAuditLog> logs = new ArrayList<>();

        // Block 1
        GovernanceAuditLog log1 = GovernanceAuditLog.builder()
                .id(1L)
                .eventRef("AUD-001")
                .actorEmail("admin1@hyrrapp.com")
                .action("LOGIN")
                .outcome("SUCCESS")
                .severity("INFO")
                .previousHash("GENESIS_BLOCK")
                .timestamp(baseTime)
                .build();
        log1.setIntegrityHash(integrityService.computeHash(log1, "GENESIS_BLOCK"));
        logs.add(log1);

        // Block 2
        GovernanceAuditLog log2 = GovernanceAuditLog.builder()
                .id(2L)
                .eventRef("AUD-002")
                .actorEmail("admin1@hyrrapp.com")
                .action("FEATURE_FLAG_TOGGLE")
                .outcome("SUCCESS")
                .severity("WARNING")
                .previousHash(log1.getIntegrityHash())
                .timestamp(baseTime.plusMinutes(5))
                .build();
        log2.setIntegrityHash(integrityService.computeHash(log2, log1.getIntegrityHash()));
        logs.add(log2);

        // Block 3
        GovernanceAuditLog log3 = GovernanceAuditLog.builder()
                .id(3L)
                .eventRef("AUD-003")
                .actorEmail("superadmin@hyrrapp.com")
                .action("PLATFORM_SETTINGS_UPDATE")
                .outcome("SUCCESS")
                .severity("CRITICAL")
                .previousHash(log2.getIntegrityHash())
                .timestamp(baseTime.plusMinutes(10))
                .build();
        log3.setIntegrityHash(integrityService.computeHash(log3, log2.getIntegrityHash()));
        logs.add(log3);

        AuditIntegrityVerificationResultDto result = integrityService.verifyIntegrity(logs);

        assertThat(result.isChainValid()).isTrue();
        assertThat(result.getTotalRecordsEvaluated()).isEqualTo(3);
        assertThat(result.getValidRecordsCount()).isEqualTo(3);
        assertThat(result.getTamperedRecordsCount()).isZero();
        assertThat(result.getHeadRecordHash()).isEqualTo(log3.getIntegrityHash());
    }

    @Test
    @DisplayName("Tamper Detection: Tampering with a record in the middle invalidates the chain")
    void testTamperDetection() {
        LocalDateTime baseTime = LocalDateTime.of(2026, 10, 25, 12, 0, 0);
        List<GovernanceAuditLog> logs = new ArrayList<>();

        GovernanceAuditLog log1 = GovernanceAuditLog.builder()
                .id(1L)
                .eventRef("AUD-001")
                .actorEmail("user1@hyrrapp.com")
                .action("ROLE_CHANGE")
                .outcome("SUCCESS")
                .severity("INFO")
                .previousHash("GENESIS_BLOCK")
                .timestamp(baseTime)
                .build();
        log1.setIntegrityHash(integrityService.computeHash(log1, "GENESIS_BLOCK"));
        logs.add(log1);

        GovernanceAuditLog log2 = GovernanceAuditLog.builder()
                .id(2L)
                .eventRef("AUD-002")
                .actorEmail("user2@hyrrapp.com")
                .action("SECURITY_CONFIG_CHANGE")
                .outcome("SUCCESS")
                .severity("CRITICAL")
                .previousHash(log1.getIntegrityHash())
                .timestamp(baseTime.plusMinutes(5))
                .build();
        log2.setIntegrityHash(integrityService.computeHash(log2, log1.getIntegrityHash()));
        logs.add(log2);

        // Tamper with log1's action
        log1.setAction("UNAUTHORIZED_ESCALATION");

        AuditIntegrityVerificationResultDto result = integrityService.verifyIntegrity(logs);

        assertThat(result.isChainValid()).isFalse();
        assertThat(result.getTamperedRecordsCount()).isGreaterThanOrEqualTo(1);
        assertThat(result.getCorruptedEventReferences()).contains("AUD-001");
    }

    @Test
    @DisplayName("Sensitive metadata redaction: passwords, tokens, API keys are sanitized")
    void testMetadataSanitization() {
        String sensitiveJson = "{\"username\":\"admin\",\"password\":\"supersecret123\",\"token\":\"eyJhbGciOi...\",\"apiKey\":\"secret-key\"}";
        String sanitized = integrityService.sanitizeMetadata(sensitiveJson);

        assertThat(sanitized).doesNotContain("supersecret123");
        assertThat(sanitized).doesNotContain("eyJhbGciOi");
        assertThat(sanitized).doesNotContain("secret-key");
        assertThat(sanitized).contains("[REDACTED]");
    }

    @Test
    @DisplayName("CSV Formula Injection Prevention: cells starting with special chars are escaped")
    void testCsvFormulaInjectionPrevention() {
        String cell1 = "=SUM(A1:A10)";
        String escaped1 = integrityService.escapeCsvCell(cell1);
        assertThat(escaped1).isEqualTo("\"'=SUM(A1:A10)\"");

        String cell2 = "+cmd|'/C calc'!A0";
        String escaped2 = integrityService.escapeCsvCell(cell2);
        assertThat(escaped2).isEqualTo("\"'+cmd|'/C calc'!A0\"");

        String cell3 = "-100";
        String escaped3 = integrityService.escapeCsvCell(cell3);
        assertThat(escaped3).isEqualTo("\"'-100\"");

        String cell4 = "@hyperlink";
        String escaped4 = integrityService.escapeCsvCell(cell4);
        assertThat(escaped4).isEqualTo("\"'@hyperlink\"");
    }

    @Test
    @DisplayName("Export CSV generates valid UTF-8 BOM byte array")
    void testExportCsv() {
        List<GovernanceAuditLog> logs = List.of(
                GovernanceAuditLog.builder()
                        .eventRef("AUD-EXP-1")
                        .actorEmail("superadmin@hyrrapp.com")
                        .action("PLATFORM_CONFIG")
                        .outcome("SUCCESS")
                        .severity("INFO")
                        .timestamp(LocalDateTime.now())
                        .build()
        );

        byte[] csv = integrityService.exportToCsv(logs);
        String csvString = new String(csv, StandardCharsets.UTF_8);

        assertThat(csvString).startsWith("\uFEFF");
        assertThat(csvString).contains("Event Ref,Timestamp,Actor Email");
        assertThat(csvString).contains("AUD-EXP-1");
    }
}
