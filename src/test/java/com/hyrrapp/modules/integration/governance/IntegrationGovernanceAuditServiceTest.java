package com.hyrrapp.modules.integration.governance;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditLogDto;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditSearchRequest;
import com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationGovernanceAuditServiceTest {

    @Mock
    private IntegrationGovernanceAuditLogRepository auditLogRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @InjectMocks
    private IntegrationGovernanceAuditService auditService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrr.app")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        userPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("user@company.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
    }

    @Test
    void testRecordEvent_GenesisBlockCreation() {
        when(auditLogRepository.findTopByScopeAndCompanyIdOrderBySequenceNumberDesc(any(), eq(100L)))
                .thenReturn(Optional.empty());

        when(auditLogRepository.save(any(IntegrationGovernanceAuditLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.INTEGRATION_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(2L)
                .actorEmail("user@company.com")
                .companyId(100L)
                .scope(IntegrationScope.COMPANY)
                .resourceType("INTEGRATION_INSTANCE")
                .resourceId("42")
                .actionSummary("Created new Slack integration")
                .outcome(GovernanceOutcome.SUCCESS)
                .build();

        IntegrationGovernanceAuditLog saved = auditService.recordEvent(req);

        assertNotNull(saved);
        assertEquals(1L, saved.getSequenceNumber());
        assertEquals(IntegrationGovernanceAuditService.GENESIS_HASH, saved.getPreviousHash());
        assertNotNull(saved.getRecordHash());
        assertEquals(64, saved.getRecordHash().length());
        assertEquals(GovernanceEventType.INTEGRATION_CREATED, saved.getEventType());
        assertTrue(saved.getIsImmutable());
        assertFalse(saved.getLegalHold());
    }

    @Test
    void testRecordEvent_ChainContinuation() {
        IntegrationGovernanceAuditLog previous = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .recordHash("a".repeat(64))
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(auditLogRepository.findTopByScopeAndCompanyIdOrderBySequenceNumberDesc(any(), eq(100L)))
                .thenReturn(Optional.of(previous));

        when(auditLogRepository.save(any(IntegrationGovernanceAuditLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.CREDENTIAL_ROTATED)
                .severity(GovernanceEventSeverity.HIGH)
                .actorUserId(2L)
                .actorEmail("user@company.com")
                .companyId(100L)
                .scope(IntegrationScope.COMPANY)
                .resourceType("VAULT_SECRET")
                .resourceId("99")
                .actionSummary("Rotated API key credentials")
                .outcome(GovernanceOutcome.SUCCESS)
                .build();

        IntegrationGovernanceAuditLog saved = auditService.recordEvent(req);

        assertEquals(2L, saved.getSequenceNumber());
        assertEquals("a".repeat(64), saved.getPreviousHash());
        assertNotNull(saved.getRecordHash());
        assertNotEquals(previous.getRecordHash(), saved.getRecordHash());
    }

    @Test
    void testRecordEvent_SanitizationOfSecretsAndCrlf() {
        when(auditLogRepository.findTopByScopeAndCompanyIdOrderBySequenceNumberDesc(any(), eq(100L)))
                .thenReturn(Optional.empty());

        ArgumentCaptor<IntegrationGovernanceAuditLog> captor = ArgumentCaptor.forClass(IntegrationGovernanceAuditLog.class);
        when(auditLogRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.CREDENTIAL_CREATED)
                .severity(GovernanceEventSeverity.MEDIUM)
                .companyId(100L)
                .scope(IntegrationScope.COMPANY)
                .actionSummary("Saved secret\r\nclient_secret=super_secret_value_123")
                .detailsJson("{\"token\":\"Bearer secret_token_xyz\"}")
                .build();

        auditService.recordEvent(req);

        IntegrationGovernanceAuditLog captured = captor.getValue();
        assertFalse(captured.getActionSummary().contains("super_secret_value_123"));
        assertFalse(captured.getActionSummary().contains("\r\n"));
        assertFalse(captured.getDetailsJson().contains("secret_token_xyz"));
    }

    @Test
    void testSearchAuditLogs_TenantIsolationEnforced() {
        GovernanceAuditSearchRequest req = new GovernanceAuditSearchRequest();
        req.setPage(0);
        req.setSize(10);

        when(authorizationService.resolvePrimaryCompanyId(userPrincipal)).thenReturn(100L);
        when(auditLogRepository.searchAuditLogs(eq(false), eq(100L), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        Page<GovernanceAuditLogDto> result = auditService.searchAuditLogs(userPrincipal, 999L, req);

        assertNotNull(result);
        verify(auditLogRepository).searchAuditLogs(eq(false), eq(100L), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testGetAuditLogById_CrossTenantAccessDenied() {
        IntegrationGovernanceAuditLog log = IntegrationGovernanceAuditLog.builder()
                .id(10L)
                .companyId(200L) // Different company
                .actionSummary("Event for company 200")
                .build();

        when(auditLogRepository.findById(10L)).thenReturn(Optional.of(log));
        when(authorizationService.resolvePrimaryCompanyId(userPrincipal)).thenReturn(100L);

        assertThrows(AccessDeniedException.class, () -> auditService.getAuditLogById(userPrincipal, 10L));
    }

    @Test
    void testToggleLegalHold_Success() {
        IntegrationGovernanceAuditLog log = IntegrationGovernanceAuditLog.builder()
                .id(10L)
                .companyId(100L)
                .legalHold(false)
                .build();

        when(auditLogRepository.findById(10L)).thenReturn(Optional.of(log));
        when(authorizationService.resolvePrimaryCompanyId(userPrincipal)).thenReturn(100L);
        when(auditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GovernanceAuditLogDto updated = auditService.toggleLegalHold(userPrincipal, 10L, true, "Investigation case #1024");

        assertTrue(updated.getLegalHold());
        assertEquals("Investigation case #1024", updated.getJustification());
    }
}
