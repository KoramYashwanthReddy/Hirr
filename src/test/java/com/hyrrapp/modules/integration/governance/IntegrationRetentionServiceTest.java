package com.hyrrapp.modules.integration.governance;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.ExecuteRetentionRequest;
import com.hyrrapp.modules.integration.governance.dto.RetentionExecutionDto;
import com.hyrrapp.modules.integration.governance.dto.RetentionPreviewResponse;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.model.RetentionJobStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationRetentionExecutionRepository;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import com.hyrrapp.modules.integration.governance.service.IntegrationRetentionService;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationRetentionServiceTest {

    @Mock
    private IntegrationGovernanceAuditLogRepository auditLogRepository;

    @Mock
    private IntegrationRetentionExecutionRepository retentionExecutionRepository;

    @Mock
    private IntegrationGovernanceAuditService auditService;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @InjectMocks
    private IntegrationRetentionService retentionService;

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
    void testPreviewRetention_CalculatesEligibleAndLegalHoldCounts() {
        when(auditLogRepository.countEligibleForRetention(eq(true), isNull(), any()))
                .thenReturn(150L);
        when(auditLogRepository.countLegalHold(eq(true), isNull()))
                .thenReturn(12L);

        IntegrationGovernanceAuditLog sample = IntegrationGovernanceAuditLog.builder()
                .createdAt(LocalDateTime.now().minusDays(400))
                .build();
        when(auditLogRepository.findEligibleForRetention(eq(true), isNull(), any(), any()))
                .thenReturn(List.of(sample));

        RetentionPreviewResponse preview = retentionService.previewRetention(adminPrincipal, null, 365);

        assertNotNull(preview);
        assertEquals(150L, preview.getEligibleRecordCount());
        assertEquals(12L, preview.getLegalHoldPreservedCount());
        assertEquals(365, preview.getRetentionDays());
        assertNotNull(preview.getEarliestEligibleTimestamp());
    }

    @Test
    void testExecuteRetention_DryRunMode() {
        when(auditLogRepository.countEligibleForRetention(eq(true), isNull(), any()))
                .thenReturn(80L);
        when(retentionExecutionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ExecuteRetentionRequest req = new ExecuteRetentionRequest();
        req.setRetentionDays(180);
        req.setDryRun(true);

        RetentionExecutionDto result = retentionService.executeRetention(adminPrincipal, null, req);

        assertNotNull(result);
        assertTrue(result.getIsDryRun());
        assertEquals(RetentionJobStatus.DRY_RUN_COMPLETED, result.getStatus());
        assertEquals(80L, result.getEligibleRecordCount());
        assertEquals(0L, result.getProcessedRecordCount());
        verify(auditService).recordEvent(any());
    }

    @Test
    void testExecuteRetention_ActiveExecution() {
        when(auditLogRepository.countEligibleForRetention(eq(true), isNull(), any()))
                .thenReturn(50L);

        IntegrationGovernanceAuditLog log1 = IntegrationGovernanceAuditLog.builder().id(1L).build();
        when(auditLogRepository.findEligibleForRetention(eq(true), isNull(), any(), any()))
                .thenReturn(List.of(log1));

        when(retentionExecutionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ExecuteRetentionRequest req = new ExecuteRetentionRequest();
        req.setRetentionDays(365);
        req.setDryRun(false);

        RetentionExecutionDto result = retentionService.executeRetention(adminPrincipal, null, req);

        assertNotNull(result);
        assertFalse(result.getIsDryRun());
        assertEquals(RetentionJobStatus.COMPLETED, result.getStatus());
        assertEquals(1L, result.getProcessedRecordCount());
        verify(auditService).recordEvent(any());
    }
}
