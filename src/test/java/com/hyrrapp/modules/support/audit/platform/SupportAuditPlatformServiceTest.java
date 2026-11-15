package com.hyrrapp.modules.support.audit.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.audit.platform.dto.*;
import com.hyrrapp.modules.support.audit.platform.entity.*;
import com.hyrrapp.modules.support.audit.platform.repository.*;
import com.hyrrapp.modules.support.audit.platform.service.impl.SupportAuditPlatformServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportAuditPlatformServiceTest {

    @Mock
    private SupportAuditPlatformEventRepository eventRepository;

    @Mock
    private SupportAuditSuspiciousAlertRepository alertRepository;

    @Mock
    private SupportAuditIntegrityRunRepository integrityRunRepository;

    @Mock
    private SupportAuditDetectionRuleRepository ruleRepository;

    private ObjectMapper objectMapper;
    private SupportAuditPlatformServiceImpl auditService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal standardPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        auditService = new SupportAuditPlatformServiceImpl(
                eventRepository,
                alertRepository,
                integrityRunRepository,
                ruleRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        standardPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("agent@customer.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();
    }

    @Test
    @DisplayName("Test 1: Server-side event recording calculates SHA-256 integrity hash and sets sequence")
    void testRecordEvent_Success_GeneratesEventAndHash() {
        when(eventRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                .thenReturn(Optional.empty());
        when(eventRepository.save(any(SupportAuditPlatformEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType("TICKET_READ_SENSITIVE")
                .eventCategory("SENSITIVE_ACCESS")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-9901")
                .action("VIEW")
                .outcome("SUCCESS")
                .build();

        SupportAuditEventDto result = auditService.recordEvent(req, standardPrincipal);

        assertNotNull(result);
        assertNotNull(result.getEventId());
        assertTrue(result.getEventId().startsWith("AUD-EVT-"));
        assertEquals("TICKET_READ_SENSITIVE", result.getEventType());
        assertEquals("SENSITIVE_ACCESS", result.getEventCategory());
        assertEquals(1L, result.getChainSequence());
        assertEquals("0000000000000000000000000000000000000000000000000000000000000000", result.getPreviousRecordHash());
        assertNotNull(result.getIntegrityHash());
        assertEquals(64, result.getIntegrityHash().length());
    }

    @Test
    @DisplayName("Test 2: Invalid event category or outcome is rejected with BadRequestException")
    void testRecordEvent_InvalidCategoryOrOutcome_ThrowsBadRequestException() {
        RecordAuditEventRequest invalidCategoryReq = RecordAuditEventRequest.builder()
                .eventType("SOME_EVENT")
                .eventCategory("INVALID_CATEGORY")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-001")
                .action("VIEW")
                .build();

        assertThrows(BadRequestException.class, () ->
                auditService.recordEvent(invalidCategoryReq, adminPrincipal));

        RecordAuditEventRequest invalidOutcomeReq = RecordAuditEventRequest.builder()
                .eventType("SOME_EVENT")
                .eventCategory("SENSITIVE_ACCESS")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-001")
                .action("VIEW")
                .outcome("ILLEGAL_OUTCOME")
                .build();

        assertThrows(BadRequestException.class, () ->
                auditService.recordEvent(invalidOutcomeReq, adminPrincipal));
    }

    @Test
    @DisplayName("Test 3: Data minimization redacts sensitive authentication credentials from event payloads")
    void testDataMinimization_RedactsSensitiveFields() {
        when(eventRepository.save(any(SupportAuditPlatformEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("password", "SuperSecret123!");
        metadata.put("apiKey", "live_sk_abcdef");
        metadata.put("targetTable", "support_users");

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType("SECURITY_CONFIG_MUTATED")
                .eventCategory("SECURITY_CONFIGURATION")
                .targetResourceType("SYSTEM_CONFIG")
                .targetResourceId("AUTH_KEY")
                .action("UPDATE")
                .metadata(metadata)
                .build();

        SupportAuditEventDto result = auditService.recordEvent(req, adminPrincipal);

        assertNotNull(result.getMetadataJson());
        assertTrue(result.getMetadataJson().contains("[REDACTED]"));
        assertFalse(result.getMetadataJson().contains("SuperSecret123!"));
        assertFalse(result.getMetadataJson().contains("live_sk_abcdef"));
        assertTrue(result.getMetadataJson().contains("support_users"));
    }

    @Test
    @DisplayName("Test 4: Cryptographic hash calculation is deterministic and tamper-evident")
    void testComputeRecordHash_DeterministicAndMatchesSha256() {
        SupportAuditPlatformEventEntity entity = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(1L)
                .eventId("AUD-EVT-1001")
                .actorEmail("admin@hyrrapp.com")
                .action("VIEW")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-1001")
                .outcome("SUCCESS")
                .build();

        String prevHash = "0000000000000000000000000000000000000000000000000000000000000000";
        String hash1 = auditService.computeRecordHash(entity, prevHash);
        String hash2 = auditService.computeRecordHash(entity, prevHash);

        assertEquals(hash1, hash2, "Identical inputs must yield identical hash");

        // Altering any character changes hash
        entity.setAction("DELETE");
        String hash3 = auditService.computeRecordHash(entity, prevHash);
        assertNotEquals(hash1, hash3, "Altered action must change the computed hash");
    }

    @Test
    @DisplayName("Test 5: Verification of pristine chain returns status VERIFIED")
    void testRunIntegrityVerification_PristineChain_ReturnsVerified() {
        String prevHash = "0000000000000000000000000000000000000000000000000000000000000000";

        SupportAuditPlatformEventEntity e1 = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(1L)
                .eventId("EVT-1")
                .actorEmail("user1@test.com")
                .action("VIEW")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-1")
                .outcome("SUCCESS")
                .previousRecordHash(prevHash)
                .build();
        e1.setIntegrityHash(auditService.computeRecordHash(e1, prevHash));

        SupportAuditPlatformEventEntity e2 = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(2L)
                .eventId("EVT-2")
                .actorEmail("user2@test.com")
                .action("DOWNLOAD")
                .targetResourceType("ATTACHMENT")
                .targetResourceId("ATT-2")
                .outcome("SUCCESS")
                .previousRecordHash(e1.getIntegrityHash())
                .build();
        e2.setIntegrityHash(auditService.computeRecordHash(e2, e1.getIntegrityHash()));

        when(eventRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                .thenReturn(Optional.of(e2));
        when(eventRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
                "GLOBAL", 1L, 2L)).thenReturn(List.of(e1, e2));
        when(integrityRunRepository.save(any(SupportAuditIntegrityRunEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AuditIntegrityRunDto result = auditService.runIntegrityVerification(
                TriggerIntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), adminPrincipal);

        assertNotNull(result);
        assertEquals("VERIFIED", result.getStatus());
        assertEquals(2L, result.getRecordsChecked());
        assertNull(result.getMismatchedEventId());
    }

    @Test
    @DisplayName("Test 6: Payload alteration in historical event is detected during integrity verification")
    void testRunIntegrityVerification_TamperedPayload_DetectsTamper() {
        String prevHash = "0000000000000000000000000000000000000000000000000000000000000000";

        SupportAuditPlatformEventEntity e1 = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(1L)
                .eventId("EVT-GENUINE")
                .actorEmail("user1@test.com")
                .action("VIEW")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-1")
                .outcome("SUCCESS")
                .previousRecordHash(prevHash)
                .build();
        e1.setIntegrityHash(auditService.computeRecordHash(e1, prevHash));

        // Maliciously tamper with actor email without updating hash
        e1.setActorEmail("attacker@evil.com");

        when(eventRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                .thenReturn(Optional.of(e1));
        when(eventRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
                "GLOBAL", 1L, 1L)).thenReturn(List.of(e1));
        when(integrityRunRepository.save(any(SupportAuditIntegrityRunEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AuditIntegrityRunDto result = auditService.runIntegrityVerification(
                TriggerIntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), adminPrincipal);

        assertNotNull(result);
        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertEquals("EVT-GENUINE", result.getMismatchedEventId());
        assertTrue(result.getMismatchDetails().contains("Payload integrity failure"));
        verify(alertRepository, times(1)).save(any(SupportAuditSuspiciousAlertEntity.class));
    }

    @Test
    @DisplayName("Test 7: Broken hash chain linkage between adjacent events is detected")
    void testRunIntegrityVerification_BrokenPreviousLink_DetectsTamper() {
        String prevHash = "0000000000000000000000000000000000000000000000000000000000000000";

        SupportAuditPlatformEventEntity e1 = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(1L)
                .eventId("EVT-1")
                .actorEmail("user1@test.com")
                .action("VIEW")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-1")
                .outcome("SUCCESS")
                .previousRecordHash(prevHash)
                .build();
        e1.setIntegrityHash(auditService.computeRecordHash(e1, prevHash));

        // e2 points to a forged previous hash instead of e1's integrityHash
        SupportAuditPlatformEventEntity e2 = SupportAuditPlatformEventEntity.builder()
                .chainPartitionKey("GLOBAL")
                .chainSequence(2L)
                .eventId("EVT-2")
                .actorEmail("user2@test.com")
                .action("DOWNLOAD")
                .targetResourceType("ATTACHMENT")
                .targetResourceId("ATT-2")
                .outcome("SUCCESS")
                .previousRecordHash("forged_previous_hash_0000000000000000000000000000000000000000000")
                .build();
        e2.setIntegrityHash(auditService.computeRecordHash(e2, e2.getPreviousRecordHash()));

        when(eventRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                .thenReturn(Optional.of(e2));
        when(eventRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
                "GLOBAL", 1L, 2L)).thenReturn(List.of(e1, e2));
        when(integrityRunRepository.save(any(SupportAuditIntegrityRunEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AuditIntegrityRunDto result = auditService.runIntegrityVerification(
                TriggerIntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(), adminPrincipal);

        assertEquals("TAMPER_DETECTED", result.getStatus());
        assertEquals("EVT-2", result.getMismatchedEventId());
        assertTrue(result.getMismatchDetails().contains("Broken hash chain linkage"));
    }

    @Test
    @DisplayName("Test 8: Auditor Zero-Mutation Guard blocks alert status changes and rule modifications")
    void testAuditorZeroMutationGuard_BlocksAlertAndRuleUpdates() {
        UpdateAlertStatusRequest statusReq = UpdateAlertStatusRequest.builder()
                .status("RESOLVED")
                .resolutionSummary("Auditor resolution attempt")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                auditService.updateAlertStatus("ALT-001", statusReq, auditorPrincipal));

        UpdateDetectionRuleRequest ruleReq = UpdateDetectionRuleRequest.builder()
                .threshold(10)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                auditService.updateDetectionRule("RULE-DENIED-SPIKE", ruleReq, auditorPrincipal));
    }

    @Test
    @DisplayName("Test 9: Rapid sequence of denied requests triggers suspicious activity alert")
    void testSuspiciousActivityDetection_RepeatedDeniedEvents_GeneratesAlert() {
        when(eventRepository.save(any(SupportAuditPlatformEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<SupportAuditPlatformEventEntity> recentDenied = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            recentDenied.add(SupportAuditPlatformEventEntity.builder()
                    .eventId("EVT-DENIED-" + i)
                    .outcome("DENIED")
                    .build());
        }

        when(eventRepository.findByActorEmailAndCreatedAtAfter(eq("attacker@test.com"), any(Instant.class)))
                .thenReturn(recentDenied);

        RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                .eventType("ACCESS_DENIED")
                .eventCategory("AUTHORIZATION")
                .actorEmail("attacker@test.com")
                .targetResourceType("SUPPORT_TICKET")
                .targetResourceId("TCK-999")
                .action("VIEW")
                .outcome("DENIED")
                .reason("Cross-tenant access prohibited")
                .build();

        auditService.recordEvent(req, null);

        verify(alertRepository, atLeastOnce()).save(any(SupportAuditSuspiciousAlertEntity.class));
    }

    @Test
    @DisplayName("Test 10: Alert status updates transition through valid lifecycle states")
    void testAlertStatusTransitions_ValidWorkflow() {
        SupportAuditSuspiciousAlertEntity alert = SupportAuditSuspiciousAlertEntity.builder()
                .id(1L)
                .alertId("ALT-9001")
                .ruleId("RULE-BULK-EXPORT")
                .ruleName("High-Volume Data Export Generation")
                .severity("MEDIUM")
                .status("OPEN")
                .actorEmail("user@export.com")
                .companyScope("GLOBAL")
                .build();

        when(alertRepository.findByAlertId("ALT-9001")).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(SupportAuditSuspiciousAlertEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpdateAlertStatusRequest req = UpdateAlertStatusRequest.builder()
                .status("INVESTIGATING")
                .assignedInvestigator("sec-officer@hyrrapp.com")
                .build();

        SuspiciousAlertDto dto = auditService.updateAlertStatus("ALT-9001", req, adminPrincipal);
        assertEquals("INVESTIGATING", dto.getStatus());
        assertEquals("sec-officer@hyrrapp.com", dto.getAssignedInvestigator());

        // Resolve
        req.setStatus("RESOLVED");
        req.setResolutionSummary("Authorized executive export by CEO executive assistant");
        SuspiciousAlertDto resolved = auditService.updateAlertStatus("ALT-9001", req, adminPrincipal);
        assertEquals("RESOLVED", resolved.getStatus());
        assertNotNull(resolved.getResolvedAt());
    }
}

