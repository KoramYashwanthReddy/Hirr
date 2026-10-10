package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.service.impl.BillingSecurityAuditServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingSecurityAuditTest {

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    private BillingSecurityAuditService securityAuditService;

    @BeforeEach
    void setUp() {
        securityAuditService = new BillingSecurityAuditServiceImpl(auditLogRepository);
    }

    @Test
    @DisplayName("Should record audit event and automatically redact sensitive secrets in summary")
    void testRecordAuditEventWithSecretRedaction() {
        when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(invocation -> {
            BillingAuditLogEntity entity = invocation.getArgument(0);
            entity.setId(100L);
            return entity;
        });

        String rawSummary = "Updated key_secret: secret123456 and password: mySuperPassword";

        BillingAuditLogEntity result = securityAuditService.recordAuditEvent(
                "admin@hyrrapp.com",
                "ROLE_SUPER_ADMIN",
                "UPDATE_SETTING",
                "BillingSetting",
                "razorpay_key_secret",
                "SUCCESS",
                "INFO",
                rawSummary,
                "Routine security rotation",
                "192.168.1.50",
                "CORR-1234",
                "{\"key_secret\":\"secret123456\"}"
        );

        assertNotNull(result);
        ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
        verify(auditLogRepository).save(captor.capture());

        BillingAuditLogEntity saved = captor.getValue();
        assertFalse(saved.getSafeSummary().contains("mySuperPassword"));
        assertTrue(saved.getSafeSummary().contains("••••••••"));
        assertFalse(saved.getMetadataJson().contains("secret123456"));
    }

    @Test
    @DisplayName("Should enforce tenant isolation and record security denial event on unauthorized cross-company access")
    void testTenantIsolationPolicyDenial() {
        Long requestedTenantCompanyId = 50L;
        Long callerCompanyId = 99L;
        boolean isSuperAdmin = false;

        when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> i.getArgument(0));

        assertThrows(AccessDeniedException.class, () ->
                securityAuditService.validateTenantAccess(requestedTenantCompanyId, callerCompanyId, isSuperAdmin)
        );

        ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
        verify(auditLogRepository).save(captor.capture());

        BillingAuditLogEntity denialEvent = captor.getValue();
        assertEquals("TENANT_ISOLATION_VIOLATION", denialEvent.getAction());
        assertEquals("DENIED", denialEvent.getOutcome());
        assertEquals("HIGH", denialEvent.getSeverity());
    }

    @Test
    @DisplayName("Should allow access for Super Admin regardless of company ID scope")
    void testTenantIsolationSuperAdminBypass() {
        assertDoesNotThrow(() ->
                securityAuditService.validateTenantAccess(50L, 99L, true)
        );
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should retrieve security dashboard operational stats from backend repositories")
    void testGetSecurityDashboardStats() {
        when(auditLogRepository.count()).thenReturn(150L);
        when(auditLogRepository.countByOutcome("DENIED")).thenReturn(3L);
        when(auditLogRepository.countBySeverity("WARNING")).thenReturn(2L);
        when(auditLogRepository.countBySeverity("HIGH")).thenReturn(1L);
        when(auditLogRepository.countBySeverity("CRITICAL")).thenReturn(0L);
        when(auditLogRepository.countByAction("WEBHOOK_SIGNATURE_FAILED")).thenReturn(1L);
        when(auditLogRepository.countByActionIn(anyList())).thenReturn(5L).thenReturn(2L);
        when(auditLogRepository.findTop50ByOrderByCreatedAtDesc()).thenReturn(List.of());

        Map<String, Object> stats = securityAuditService.getSecurityDashboardStats();

        assertNotNull(stats);
        assertEquals(150L, stats.get("totalAuditEvents"));
        assertEquals(3L, stats.get("authorizationDenials"));
        assertEquals("HEALTHY", stats.get("auditSystemStatus"));
    }

    @Test
    @DisplayName("Should export audit logs to CSV and record an audit log event for the export operation")
    void testExportAuditLogsCsv() {
        BillingAuditLogEntity sampleLog = BillingAuditLogEntity.builder()
                .id(1L)
                .eventId("SEC-AUD-001")
                .actorEmail("admin@hyrrapp.com")
                .actorRole("ROLE_SUPER_ADMIN")
                .action("UPDATE_SETTING")
                .targetEntity("BillingSetting")
                .targetEntityId("tax_rate")
                .outcome("SUCCESS")
                .severity("INFO")
                .safeSummary("Tax rate set to 18%")
                .ipAddress("127.0.0.1")
                .createdAt(LocalDateTime.now())
                .build();

        Page<BillingAuditLogEntity> page = new PageImpl<>(List.of(sampleLog));
        when(auditLogRepository.filterAuditLogs(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        byte[] csvBytes = securityAuditService.exportAuditLogsCsv("", "", "", "", "", "", "export_user@hyrrapp.com");

        assertNotNull(csvBytes);
        String csv = new String(csvBytes);
        assertTrue(csv.contains("SEC-AUD-001"));
        assertTrue(csv.contains("Tax rate set to 18%"));

        // Verify audit log event recorded for the export
        verify(auditLogRepository).save(argThat(log -> "EXPORT_SECURITY_AUDIT_LOGS".equals(log.getAction())));
    }
}
