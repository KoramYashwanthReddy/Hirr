package com.hyrrapp.modules.integration.governance;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.controller.IntegrationGovernanceController;
import com.hyrrapp.modules.integration.governance.dto.*;
import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.governance.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationGovernanceControllerTest {

    @Mock
    private IntegrationGovernanceAuditService auditService;

    @Mock
    private IntegrationAuditIntegrityService integrityService;

    @Mock
    private IntegrationSecurityEventMonitoringService securityMonitoringService;

    @Mock
    private IntegrationCompliancePolicyService policyService;

    @Mock
    private IntegrationRetentionService retentionService;

    @Mock
    private IntegrationGovernanceReportingService reportingService;

    @InjectMocks
    private IntegrationGovernanceController controller;

    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrr.app")
                .role(Role.SUPER_ADMIN)
                .build();
    }

    @Test
    @DisplayName("getSummary: returns summary DTO and HTTP 200")
    void getSummary_returnsOk() {
        GovernanceSummaryDto summary = GovernanceSummaryDto.builder()
                .totalAuditRecords(100L)
                .chainIntegrityStatus(IntegrityVerificationStatus.VERIFIED)
                .build();

        when(reportingService.getGovernanceSummary(adminPrincipal, null)).thenReturn(summary);

        ResponseEntity<GovernanceSummaryDto> response = controller.getSummary(adminPrincipal, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(100L, response.getBody().getTotalAuditRecords());
        assertEquals(IntegrityVerificationStatus.VERIFIED, response.getBody().getChainIntegrityStatus());
    }

    @Test
    @DisplayName("searchAuditLogs: returns paged audit logs and HTTP 200")
    void searchAuditLogs_returnsOk() {
        GovernanceAuditSearchRequest req = new GovernanceAuditSearchRequest();
        when(auditService.searchAuditLogs(adminPrincipal, null, req))
                .thenReturn(new PageImpl<>(List.of()));

        ResponseEntity<Page<GovernanceAuditLogDto>> response = controller.searchAuditLogs(adminPrincipal, null, req);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("verifyIntegrity: triggers verification and returns HTTP 200")
    void verifyIntegrity_returnsOk() {
        IntegrityVerificationResultDto result = IntegrityVerificationResultDto.builder()
                .status(IntegrityVerificationStatus.VERIFIED)
                .totalRecordsChecked(50L)
                .message("All records intact")
                .build();

        when(integrityService.verifyChainIntegrity(adminPrincipal, null, null)).thenReturn(result);

        ResponseEntity<IntegrityVerificationResultDto> response = controller.verifyIntegrity(adminPrincipal, null, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(IntegrityVerificationStatus.VERIFIED, response.getBody().getStatus());
        assertEquals(50L, response.getBody().getTotalRecordsChecked());
    }

    @Test
    @DisplayName("toggleLegalHold: updates record and returns HTTP 200")
    void toggleLegalHold_returnsOk() {
        GovernanceAuditLogDto dto = GovernanceAuditLogDto.builder().id(15L).legalHold(true).build();
        when(auditService.toggleLegalHold(adminPrincipal, 15L, true, "Case 123")).thenReturn(dto);

        ResponseEntity<GovernanceAuditLogDto> response = controller.toggleLegalHold(
                adminPrincipal, 15L, Map.of("hold", true, "justification", "Case 123"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().getLegalHold());
    }

    @Test
    @DisplayName("exportEvidence: returns binary data and attachment header")
    void exportEvidence_returnsOk() {
        byte[] csvData = "col1,col2\nval1,val2\n".getBytes(StandardCharsets.UTF_8);
        EvidenceExportRequest req = new EvidenceExportRequest();
        req.setFormat("CSV");

        when(reportingService.exportEvidence(adminPrincipal, null, req)).thenReturn(csvData);

        ResponseEntity<byte[]> response = controller.exportEvidence(adminPrincipal, null, req);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("attachment; filename="));
    }
}
