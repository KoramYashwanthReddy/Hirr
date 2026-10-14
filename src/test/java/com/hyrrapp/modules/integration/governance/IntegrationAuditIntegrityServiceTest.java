package com.hyrrapp.modules.integration.governance;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.IntegrityVerificationResultDto;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationIntegrityVerificationRunRepository;
import com.hyrrapp.modules.integration.governance.service.IntegrationAuditIntegrityService;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAuditIntegrityServiceTest {

    @Mock
    private IntegrationGovernanceAuditLogRepository auditLogRepository;

    @Mock
    private IntegrationIntegrityVerificationRunRepository verificationRunRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @InjectMocks
    private IntegrationAuditIntegrityService integrityService;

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
    void testVerifyChainIntegrity_EmptyChain() {
        when(auditLogRepository.findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(any()))
                .thenReturn(List.of());
        when(verificationRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IntegrityVerificationResultDto result = integrityService.verifyChainIntegrity(adminPrincipal, null, IntegrationScope.PLATFORM);

        assertNotNull(result);
        assertEquals(IntegrityVerificationStatus.NO_RECORDS, result.getStatus());
        assertEquals(0L, result.getTotalRecordsChecked());
    }

    @Test
    void testVerifyChainIntegrity_ValidChain() {
        LocalDateTime time1 = LocalDateTime.of(2026, 10, 1, 10, 0, 0);
        LocalDateTime time2 = LocalDateTime.of(2026, 10, 1, 10, 5, 0);

        String hash1 = IntegrationGovernanceAuditService.calculateRecordHash(
                1L, IntegrationGovernanceAuditService.GENESIS_HASH,
                "INTEGRATION_CREATED", "INFO", "admin@hyrr.app", "",
                "INSTANCE", "1", "Created instance", "SUCCESS", time1
        );

        IntegrationGovernanceAuditLog rec1 = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .previousHash(IntegrationGovernanceAuditService.GENESIS_HASH)
                .recordHash(hash1)
                .eventType(GovernanceEventType.INTEGRATION_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorEmail("admin@hyrr.app")
                .resourceType("INSTANCE")
                .resourceId("1")
                .actionSummary("Created instance")
                .outcome(GovernanceOutcome.SUCCESS)
                .createdAt(time1)
                .build();

        String hash2 = IntegrationGovernanceAuditService.calculateRecordHash(
                2L, hash1,
                "CREDENTIAL_ROTATED", "HIGH", "admin@hyrr.app", "",
                "SECRET", "10", "Rotated secret", "SUCCESS", time2
        );

        IntegrationGovernanceAuditLog rec2 = IntegrationGovernanceAuditLog.builder()
                .id(2L)
                .sequenceNumber(2L)
                .previousHash(hash1)
                .recordHash(hash2)
                .eventType(GovernanceEventType.CREDENTIAL_ROTATED)
                .severity(GovernanceEventSeverity.HIGH)
                .actorEmail("admin@hyrr.app")
                .resourceType("SECRET")
                .resourceId("10")
                .actionSummary("Rotated secret")
                .outcome(GovernanceOutcome.SUCCESS)
                .createdAt(time2)
                .build();

        when(auditLogRepository.findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(any()))
                .thenReturn(List.of(rec1, rec2));
        when(verificationRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IntegrityVerificationResultDto result = integrityService.verifyChainIntegrity(adminPrincipal, null, IntegrationScope.PLATFORM);

        assertNotNull(result);
        assertEquals(IntegrityVerificationStatus.VERIFIED, result.getStatus());
        assertEquals(2L, result.getTotalRecordsChecked());
        assertEquals(hash2, result.getLastVerifiedHash());
    }

    @Test
    void testVerifyChainIntegrity_DetectsSequenceGap() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 1, 10, 0, 0);
        String hash1 = IntegrationGovernanceAuditService.calculateRecordHash(
                1L, IntegrationGovernanceAuditService.GENESIS_HASH,
                "INTEGRATION_CREATED", "INFO", "admin@hyrr.app", "",
                "INSTANCE", "1", "Created instance", "SUCCESS", time
        );

        IntegrationGovernanceAuditLog rec1 = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .previousHash(IntegrationGovernanceAuditService.GENESIS_HASH)
                .recordHash(hash1)
                .eventType(GovernanceEventType.INTEGRATION_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorEmail("admin@hyrr.app")
                .resourceType("INSTANCE")
                .resourceId("1")
                .actionSummary("Created instance")
                .outcome(GovernanceOutcome.SUCCESS)
                .createdAt(time)
                .build();

        IntegrationGovernanceAuditLog rec3 = IntegrationGovernanceAuditLog.builder()
                .id(3L)
                .sequenceNumber(3L) // Gap: 2 is missing!
                .previousHash(hash1)
                .recordHash("b".repeat(64))
                .build();

        when(auditLogRepository.findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(any()))
                .thenReturn(List.of(rec1, rec3));
        when(verificationRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IntegrityVerificationResultDto result = integrityService.verifyChainIntegrity(adminPrincipal, null, IntegrationScope.PLATFORM);

        assertNotNull(result);
        assertEquals(IntegrityVerificationStatus.BROKEN_CHAIN, result.getStatus());
        assertEquals(3L, result.getTamperedRecordId());
        assertTrue(result.getMessage().contains("Sequence gap detected"));
    }

    @Test
    void testVerifyChainIntegrity_DetectsTamperedHash() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 1, 10, 0, 0);

        IntegrationGovernanceAuditLog rec = IntegrationGovernanceAuditLog.builder()
                .id(1L)
                .sequenceNumber(1L)
                .previousHash(IntegrationGovernanceAuditService.GENESIS_HASH)
                .recordHash("forged_hash_" + "0".repeat(52)) // Forged hash!
                .eventType(GovernanceEventType.INTEGRATION_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorEmail("admin@hyrr.app")
                .resourceType("INSTANCE")
                .resourceId("1")
                .actionSummary("Created instance")
                .outcome(GovernanceOutcome.SUCCESS)
                .createdAt(time)
                .build();

        when(auditLogRepository.findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(any()))
                .thenReturn(List.of(rec));
        when(verificationRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IntegrityVerificationResultDto result = integrityService.verifyChainIntegrity(adminPrincipal, null, IntegrationScope.PLATFORM);

        assertNotNull(result);
        assertEquals(IntegrityVerificationStatus.TAMPERED, result.getStatus());
        assertEquals(1L, result.getTamperedRecordId());
        assertTrue(result.getMessage().contains("Cryptographic hash mismatch"));
    }
}
