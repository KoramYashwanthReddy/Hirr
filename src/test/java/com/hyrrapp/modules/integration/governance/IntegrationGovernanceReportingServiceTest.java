package com.hyrrapp.modules.integration.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.governance.dto.EvidenceExportRequest;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditLogDto;
import com.hyrrapp.modules.integration.governance.dto.GovernanceSummaryDto;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationCompliancePolicyRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationIntegrityVerificationRunRepository;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceReportingService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationGovernanceReportingServiceTest {

    @Mock
    private IntegrationGovernanceAuditLogRepository auditLogRepository;

    @Mock
    private IntegrationCompliancePolicyRepository policyRepository;

    @Mock
    private IntegrationIntegrityVerificationRunRepository verificationRunRepository;

    @Mock
    private IntegrationAlertIncidentRepository alertIncidentRepository;

    @Mock
    private IntegrationGovernanceAuditService auditService;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private IntegrationGovernanceReportingService reportingService;

    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrr.app")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
    }

    @Test
    void testGetGovernanceSummary_AggregatesKpis() {
        when(auditLogRepository.countAccessibleRecords(eq(true), isNull())).thenReturn(450L);
        when(auditLogRepository.countBySeverity(eq(true), isNull(), eq(GovernanceEventSeverity.CRITICAL))).thenReturn(5L);
        when(auditLogRepository.countByOutcome(eq(true), isNull(), eq(GovernanceOutcome.FAILURE))).thenReturn(8L);
        when(auditLogRepository.countByOutcome(eq(true), isNull(), eq(GovernanceOutcome.DENIED))).thenReturn(2L);
        when(auditLogRepository.countLegalHold(eq(true), isNull())).thenReturn(14L);
        when(policyRepository.findAccessiblePolicies(eq(true), isNull())).thenReturn(List.of());

        IntegrationIntegrityVerificationRun lastRun = IntegrationIntegrityVerificationRun.builder()
                .status(IntegrityVerificationStatus.VERIFIED)
                .createdAt(LocalDateTime.now())
                .build();
        when(verificationRunRepository.findFirstByCompanyIdIsNullOrderByCreatedAtDesc())
                .thenReturn(Optional.of(lastRun));

        when(alertIncidentRepository.searchIncidents(anyBoolean(), any(), any(), any(), eq("INTEGRATION_GOVERNANCE"), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        when(auditLogRepository.countEligibleForRetention(eq(true), isNull(), any())).thenReturn(120L);

        GovernanceSummaryDto summary = reportingService.getGovernanceSummary(adminPrincipal, null);

        assertNotNull(summary);
        assertEquals(450L, summary.getTotalAuditRecords());
        assertEquals(5L, summary.getCriticalSeverityCount());
        assertEquals(10L, summary.getFailureOutcomeCount());
        assertEquals(14L, summary.getLegalHoldCount());
        assertEquals(IntegrityVerificationStatus.VERIFIED, summary.getChainIntegrityStatus());
        assertEquals(120L, summary.getEligibleForRetentionCount());
    }

    @Test
    void testExportEvidence_CsvFormulaInjectionNeutralized() {
        IntegrationGovernanceAuditLog rec = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .eventType(GovernanceEventType.INTEGRATION_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .outcome(GovernanceOutcome.SUCCESS)
                .actorEmail("=cmd|' /C calc'!A0") // Malicious formula payload!
                .actionSummary("+123456 malicious phone")
                .scope(IntegrationScope.PLATFORM)
                .resourceType("@resource")
                .resourceId("ID123")
                .recordHash("hash123")
                .previousHash("prev123")
                .legalHold(false)
                .createdAt(LocalDateTime.of(2026, 10, 1, 12, 0, 0))
                .build();

        when(auditLogRepository.searchAuditLogs(anyBoolean(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(rec)));

        EvidenceExportRequest req = new EvidenceExportRequest();
        req.setFormat("CSV");

        byte[] csvBytes = reportingService.exportEvidence(adminPrincipal, null, req);

        assertNotNull(csvBytes);
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

        // Verify formula characters were escaped with leading single quote
        assertTrue(csvContent.contains("\"'=cmd|' /C calc'!A0\""));
        assertTrue(csvContent.contains("\"'+123456 malicious phone\""));
        assertTrue(csvContent.contains("\"'@resource\""));
        verify(auditService).recordEvent(any());
    }

    @Test
    void testExportEvidence_JsonFormat() {
        IntegrationGovernanceAuditLog rec = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .actionSummary("Regular action")
                .build();

        when(auditLogRepository.searchAuditLogs(anyBoolean(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(rec)));

        when(auditService.toDto(any())).thenReturn(GovernanceAuditLogDto.builder()
                .id(1L)
                .sequenceNumber(1L)
                .actionSummary("Regular action")
                .build());

        EvidenceExportRequest req = new EvidenceExportRequest();
        req.setFormat("JSON");

        byte[] jsonBytes = reportingService.exportEvidence(adminPrincipal, null, req);

        assertNotNull(jsonBytes);
        String jsonContent = new String(jsonBytes, StandardCharsets.UTF_8);
        assertTrue(jsonContent.contains("\"sequenceNumber\" : 1"));
        verify(auditService).recordEvent(any());
    }
}
