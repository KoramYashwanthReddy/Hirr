package com.hyrrapp.modules.superadmin;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.impl.AuditIntegrityAndComplianceServiceImpl;
import com.hyrrapp.modules.superadmin.service.impl.SuperAdminAuditLogServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Module31AuditAndComplianceIntegrationTest {

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    private AuditIntegrityAndComplianceService integrityService;
    private SuperAdminAuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        integrityService = new AuditIntegrityAndComplianceServiceImpl();
        auditLogService = new SuperAdminAuditLogServiceImpl(auditLogRepository, integrityService);
    }

    @Test
    @DisplayName("Audit Creation: Populates eventRef, outcome, severity, and cryptographic hash")
    void testAuditEvent_Creation_PopulatesCategoryOutcomeAndHash() {
        when(auditLogRepository.findTopByOrderByTimestampDesc()).thenReturn(Optional.empty());
        when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MDC.put("correlationId", "CORR-TEST-1001");
        try {
            auditLogService.logAction(
                    1L, "admin@hyrrapp.com", 200L, "Target Company",
                    "TENANT_SUSPENDED", "Company suspended due to policy infraction",
                    AuditCategory.TENANT_GOVERNANCE.name(), AuditSeverity.HIGH, "SUCCESS",
                    50L, "{\"reason\":\"policy infraction\"}"
            );

            verify(auditLogRepository).save(argThat(log -> {
                assertNotNull(log.getEventRef());
                assertTrue(log.getEventRef().startsWith("AUD-"));
                assertEquals("CORR-TEST-1001", log.getCorrelationId());
                assertEquals("TENANT_SUSPENDED", log.getAction());
                assertEquals(AuditCategory.TENANT_GOVERNANCE.name(), log.getCategory());
                assertEquals(AuditSeverity.HIGH, log.getSeverity());
                assertEquals("SUCCESS", log.getOutcome());
                assertEquals(50L, log.getTenantId());
                assertNotNull(log.getIntegrityHash());
                assertEquals(64, log.getIntegrityHash().length());
                return true;
            }));
        } finally {
            MDC.remove("correlationId");
        }
    }

    @Test
    @DisplayName("Tamper Resistance: Verifies integrity check succeeds on intact chain")
    void testAuditIntegrity_Verification_DetectsIntactChain() {
        SuperAdminAuditLog log1 = SuperAdminAuditLog.builder()
                .id(1L)
                .eventRef("AUD-20261021-001")
                .actorEmail("superadmin@hyrrapp.com")
                .action("UPDATE_PLATFORM_SETTINGS")
                .outcome("SUCCESS")
                .severity(AuditSeverity.MEDIUM)
                .timestamp(LocalDateTime.now().minusMinutes(10))
                .previousHash("GENESIS_BLOCK")
                .build();
        log1.setIntegrityHash(integrityService.computeHash(log1, "GENESIS_BLOCK"));

        SuperAdminAuditLog log2 = SuperAdminAuditLog.builder()
                .id(2L)
                .eventRef("AUD-20261021-002")
                .actorEmail("admin@hyrrapp.com")
                .action("USER_LOGIN")
                .outcome("SUCCESS")
                .severity(AuditSeverity.INFO)
                .timestamp(LocalDateTime.now().minusMinutes(5))
                .previousHash(log1.getIntegrityHash())
                .build();
        log2.setIntegrityHash(integrityService.computeHash(log2, log1.getIntegrityHash()));

        AuditIntegrityVerificationResultDto result = integrityService.verifyIntegrity(List.of(log1, log2));

        assertNotNull(result);
        assertTrue(result.isIntact());
        assertEquals(0, result.getTamperedCount());
        assertEquals(2, result.getTotalEventsChecked());
    }

    @Test
    @DisplayName("Tamper Resistance: Verifies integrity check detects tampered action or actor")
    void testAuditIntegrity_Verification_DetectsTamperedRecord() {
        SuperAdminAuditLog log1 = SuperAdminAuditLog.builder()
                .id(1L)
                .eventRef("AUD-20261021-001")
                .actorEmail("superadmin@hyrrapp.com")
                .action("UPDATE_PLATFORM_SETTINGS")
                .outcome("SUCCESS")
                .severity(AuditSeverity.MEDIUM)
                .timestamp(LocalDateTime.now().minusMinutes(10))
                .previousHash("GENESIS_BLOCK")
                .build();
        log1.setIntegrityHash(integrityService.computeHash(log1, "GENESIS_BLOCK"));

        // Tamper with action after hash computation
        log1.setAction("TAMPERED_ACTION_MALICIOUS");

        AuditIntegrityVerificationResultDto result = integrityService.verifyIntegrity(List.of(log1));

        assertNotNull(result);
        assertFalse(result.isIntact());
        assertEquals(1, result.getTamperedCount());
        assertTrue(result.getTamperedEventRefs().contains("AUD-20261021-001"));
    }

    @Test
    @DisplayName("Compliance Export: Escapes formula injection symbols (=, +, -, @, \\t, \\r)")
    void testCsvExport_FormulaInjectionDefense_EscapesSpecialCharacters() {
        assertEquals("\"'=SUM(A1:A10)\"", integrityService.escapeCsvCell("=SUM(A1:A10)"));
        assertEquals("\"'+1234567890\"", integrityService.escapeCsvCell("+1234567890"));
        assertEquals("\"'-cmd|' /C calc'!A0\"", integrityService.escapeCsvCell("-cmd|' /C calc'!A0"));
        assertEquals("\"'@malicious\"", integrityService.escapeCsvCell("@malicious"));
        assertEquals("\"Normal Safe Text\"", integrityService.escapeCsvCell("Normal Safe Text"));

        SuperAdminAuditLog logItem = SuperAdminAuditLog.builder()
                .eventRef("AUD-20261021-CSV1")
                .actorEmail("=admin@evil.com")
                .action("+UPDATE_CONFIG")
                .outcome("SUCCESS")
                .severity(AuditSeverity.LOW)
                .details("-Dangerous details payload")
                .timestamp(LocalDateTime.now())
                .build();

        byte[] csvBytes = integrityService.exportToCsv(List.of(logItem));
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csvContent.contains("''=admin@evil.com\"") || csvContent.contains("\"'=admin@evil.com\""));
        assertTrue(csvContent.contains("''+UPDATE_CONFIG\"") || csvContent.contains("\"'+UPDATE_CONFIG\""));
        assertTrue(csvContent.contains("''-Dangerous details payload\"") || csvContent.contains("\"'-Dangerous details payload\""));
    }

    @Test
    @DisplayName("Metadata Sanitization: Automatically redacts passwords, tokens, and secrets")
    void testMetadataSanitizer_RedactsPasswordsAndTokens() {
        String rawJson = "{\"username\":\"admin\",\"password\":\"superSecretPassword123!\",\"apiKey\":\"key_live_99214\"}";
        String sanitized = integrityService.sanitizeMetadata(rawJson);

        assertFalse(sanitized.contains("superSecretPassword123!"));
        assertFalse(sanitized.contains("key_live_99214"));
        assertTrue(sanitized.contains("\"password\":\"[REDACTED]\""));
        assertTrue(sanitized.contains("\"apiKey\":\"[REDACTED]\""));
    }

    @Test
    @DisplayName("Tenant Isolation: Filtered queries enforce tenant scoping")
    void testTenantIsolation_RestrictsEventsToCompanyTenant() {
        SuperAdminAuditLog logTenant1 = SuperAdminAuditLog.builder()
                .id(1L)
                .eventRef("AUD-T1")
                .actorEmail("recruiter@tenant1.com")
                .action("JOB_CREATED")
                .tenantId(10L)
                .timestamp(LocalDateTime.now())
                .build();

        SuperAdminAuditLog logTenant2 = SuperAdminAuditLog.builder()
                .id(2L)
                .eventRef("AUD-T2")
                .actorEmail("recruiter@tenant2.com")
                .action("JOB_CREATED")
                .tenantId(20L)
                .timestamp(LocalDateTime.now())
                .build();

        when(auditLogRepository.findAll()).thenReturn(List.of(logTenant1, logTenant2));

        PageResponse<AuditLogResponse> response = auditLogService.getAuditLogsFiltered(
                0, 20, null, null, null, null, null, 10L, null, null, null
        );

        assertNotNull(response);
        assertEquals(1, response.getContent().size());
        assertEquals("AUD-T1", response.getContent().get(0).getEventRef());
    }

    @Test
    @DisplayName("Correlation Search: Finds events connected by correlation ID")
    void testCorrelationSearch_RetrievesCorrelatedEvents() {
        SuperAdminAuditLog log1 = SuperAdminAuditLog.builder()
                .id(1L)
                .eventRef("AUD-C1")
                .action("CHECKOUT_INITIATED")
                .correlationId("CORR-ABC-123")
                .timestamp(LocalDateTime.now().minusMinutes(2))
                .build();

        SuperAdminAuditLog log2 = SuperAdminAuditLog.builder()
                .id(2L)
                .eventRef("AUD-C2")
                .action("PAYMENT_CONFIRMED")
                .correlationId("CORR-ABC-123")
                .timestamp(LocalDateTime.now().minusMinutes(1))
                .build();

        SuperAdminAuditLog log3 = SuperAdminAuditLog.builder()
                .id(3L)
                .eventRef("AUD-C3")
                .action("UNRELATED_ACTION")
                .correlationId("CORR-XYZ-999")
                .timestamp(LocalDateTime.now())
                .build();

        when(auditLogRepository.findAll()).thenReturn(List.of(log1, log2, log3));

        PageResponse<AuditLogResponse> response = auditLogService.getAuditLogsFiltered(
                0, 20, null, null, null, null, null, null, "CORR-ABC-123", null, null
        );

        assertNotNull(response);
        assertEquals(2, response.getContent().size());
        assertTrue(response.getContent().stream().allMatch(e -> e.getCorrelationId().equals("CORR-ABC-123")));
    }
}
