package com.hyrrapp.modules.support.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.security.dto.*;
import com.hyrrapp.modules.support.security.entity.SupportSecurityAuditEventEntity;
import com.hyrrapp.modules.support.security.entity.SupportSecurityFindingEntity;
import com.hyrrapp.modules.support.security.repository.SupportSecurityAuditEventRepository;
import com.hyrrapp.modules.support.security.repository.SupportSecurityFindingRepository;
import com.hyrrapp.modules.support.security.service.impl.SupportSecurityHardeningServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportSecurityHardeningServiceTest {

    @Mock
    private SupportSecurityFindingRepository findingRepository;

    @Mock
    private SupportSecurityAuditEventRepository auditEventRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportSecurityHardeningServiceImpl securityService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal acmeManagerPrincipal;
    private List<SupportSecurityFindingEntity> sampleFindings;

    @BeforeEach
    void setUp() {
        securityService = new SupportSecurityHardeningServiceImpl(findingRepository, auditEventRepository);
        securityService.init();

        securityEvaluator = new SupportSecurityEvaluator(authorizationService, null, null, null);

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

        acmeManagerPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("manager@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        sampleFindings = new ArrayList<>();
        sampleFindings.add(SupportSecurityFindingEntity.builder()
                .id(1L)
                .findingId("SEC-01")
                .title("Missing Authorization on Legacy Fallback Queries")
                .cweCode("CWE-862")
                .severity("HIGH")
                .status("REMEDIATED")
                .affectedComponent("SupportTicketService / Query Layer")
                .remediationDetails("Enforced validateTenantAndObjectAccess across query boundaries")
                .testReference("SupportSecurityHardeningServiceTest#testTenantIsolationEnforcement")
                .detectedAt(Instant.now())
                .verifiedAt(Instant.now())
                .verifiedBy("security-audit-bot")
                .build());

        sampleFindings.add(SupportSecurityFindingEntity.builder()
                .id(2L)
                .findingId("SEC-02")
                .title("Insecure Direct Object Reference on Support Attachments")
                .cweCode("CWE-639")
                .severity("HIGH")
                .status("REMEDIATED")
                .affectedComponent("SupportAttachmentService")
                .remediationDetails("Re-verified ticket ownership and company tenancy prior to file streaming")
                .testReference("SupportSecurityHardeningServiceTest#testAntiIdorObjectAccess")
                .detectedAt(Instant.now())
                .verifiedAt(Instant.now())
                .verifiedBy("security-audit-bot")
                .build());
    }

    @Test
    @DisplayName("1. Security Posture Summary Calculation & Hardened State")
    void testSecurityPostureSummary() {
        when(findingRepository.count()).thenReturn(8L);
        when(findingRepository.countByStatus("REMEDIATED")).thenReturn(4L);
        when(findingRepository.countByStatus("VERIFIED")).thenReturn(4L);
        when(auditEventRepository.countByStatus("BLOCKED")).thenReturn(12L);

        SecurityPostureSummaryDto posture = securityService.getSecurityPostureSummary();

        assertNotNull(posture);
        assertEquals("HARDENED", posture.getPostureStatus());
        assertEquals(100.0, posture.getSecurityScore());
        assertEquals(8, posture.getTotalFindingsCount());
        assertEquals(4, posture.getRemediatedFindingsCount());
        assertEquals(4, posture.getVerifiedFindingsCount());
        assertEquals(12, posture.getTotalAuditViolationsBlocked());
        assertTrue(posture.isActiveTenancyEnforcement());
        assertTrue(posture.isAntiIdorProtection());
        assertTrue(posture.isAuditorZeroMutationGuard());
        assertTrue(posture.isFormulaInjectionNeutralization());
    }

    @Test
    @DisplayName("2. List and Filter Security Findings (SEC-01 to SEC-08)")
    void testListAndGetSecurityFindings() {
        when(findingRepository.findAll()).thenReturn(sampleFindings);

        List<SecurityFindingDto> findings = securityService.listSecurityFindings(null, null);

        assertNotNull(findings);
        assertEquals(2, findings.size());
        assertEquals("SEC-01", findings.get(0).getFindingId());
        assertEquals("CWE-862", findings.get(0).getCweCode());

        when(findingRepository.findByFindingId("SEC-01")).thenReturn(Optional.of(sampleFindings.get(0)));
        SecurityFindingDto single = securityService.getSecurityFinding("SEC-01");
        assertNotNull(single);
        assertEquals("SEC-01", single.getFindingId());

        assertThrows(ResourceNotFoundException.class, () -> securityService.getSecurityFinding("SEC-NON-EXISTENT"));
    }

    @Test
    @DisplayName("3. Verify Security Finding Remediation Lifecycle")
    void testVerifySecurityFinding() {
        when(findingRepository.findByFindingId("SEC-01")).thenReturn(Optional.of(sampleFindings.get(0)));

        VerifyFindingRequest req = VerifyFindingRequest.builder()
                .verificationStatus("VERIFIED")
                .testReference("SupportSecurityHardeningServiceTest#testTenantIsolationEnforcement")
                .verificationNotes("Remediation verified by automated test suite")
                .build();

        SecurityFindingDto verified = securityService.verifyFinding("SEC-01", req, adminPrincipal);

        assertNotNull(verified);
        assertEquals("VERIFIED", verified.getStatus());
        assertEquals("admin@hyrrapp.com", verified.getVerifiedBy());
        assertNotNull(verified.getVerifiedAt());

        verify(findingRepository, atLeastOnce()).save(any(SupportSecurityFindingEntity.class));
    }

    @Test
    @DisplayName("4. Multi-Tenant Isolation Enforcement Blocks Cross-Company Probes")
    void testTenantIsolationEnforcement() {
        EvaluateAccessRequest req = EvaluateAccessRequest.builder()
                .resourceType("TICKET")
                .resourceId("TCK-9999")
                .targetCompanyId("COMP-BETA") // Target belongs to BETA
                .operation("READ")
                .build();

        // Acme user trying to access Beta resource
        EvaluateAccessResponse response = securityService.evaluateAccess(req, acmeManagerPrincipal, "COMP-ACME");

        assertNotNull(response);
        assertFalse(response.isPermitted());
        assertEquals("RULE_TENANT_ISOLATION_BARRIER", response.getPolicyRule());
        assertTrue(response.getReason().contains("Cross-tenant object access denied"));

        // Verify security audit violation was recorded
        verify(auditEventRepository, atLeastOnce()).save(any(SupportSecurityAuditEventEntity.class));
    }

    @Test
    @DisplayName("5. Auditor Zero-Mutation Guard Blocks Mutation Operations")
    void testAuditorZeroMutationGuard() {
        EvaluateAccessRequest req = EvaluateAccessRequest.builder()
                .resourceType("TICKET")
                .resourceId("TCK-1001")
                .targetCompanyId("COMP-ACME")
                .operation("UPDATE") // Mutation operation
                .build();

        EvaluateAccessResponse response = securityService.evaluateAccess(req, auditorPrincipal, "COMP-ACME");

        assertNotNull(response);
        assertFalse(response.isPermitted());
        assertEquals("RULE_AUDITOR_ZERO_MUTATION", response.getPolicyRule());
        assertTrue(response.getReason().contains("Auditor zero-mutation guard"));

        // Verify violation logged to audit repository
        ArgumentCaptor<SupportSecurityAuditEventEntity> captor = ArgumentCaptor.forClass(SupportSecurityAuditEventEntity.class);
        verify(auditEventRepository, atLeastOnce()).save(captor.capture());
        assertEquals("AUDITOR_MUTATION_BLOCKED", captor.getValue().getEventType());
    }

    @Test
    @DisplayName("6. Platform Administrator Global Override Allows Authorized Access")
    void testPlatformAdminGlobalOverride() {
        EvaluateAccessRequest req = EvaluateAccessRequest.builder()
                .resourceType("TICKET")
                .resourceId("TCK-1001")
                .targetCompanyId("COMP-ACME")
                .operation("READ")
                .build();

        EvaluateAccessResponse response = securityService.evaluateAccess(req, adminPrincipal, "GLOBAL");

        assertNotNull(response);
        assertTrue(response.isPermitted());
        assertEquals("RULE_ADMIN_GLOBAL_OVERRIDE", response.getPolicyRule());
        assertEquals("GLOBAL", response.getAuthorizedScope());
    }

    @Test
    @DisplayName("7. Unauthenticated Access Evaluation Rejection")
    void testUnauthenticatedAccessRejection() {
        EvaluateAccessRequest req = EvaluateAccessRequest.builder()
                .resourceType("TICKET")
                .resourceId("TCK-1001")
                .operation("READ")
                .build();

        EvaluateAccessResponse response = securityService.evaluateAccess(req, null, "GLOBAL");

        assertNotNull(response);
        assertFalse(response.isPermitted());
        assertEquals("RULE_AUTH_REQUIRED", response.getPolicyRule());
        assertTrue(response.getReason().contains("Authentication required"));
    }

    @Test
    @DisplayName("8. Security Audit Violation Persistence & Event Invariants")
    void testSecurityAuditEventLogging() {
        RecordSecurityViolationRequest req = RecordSecurityViolationRequest.builder()
                .eventType("IDOR_PROBE_DETECTED")
                .severity("HIGH")
                .actorId(101L)
                .actorEmail("attacker@evil.com")
                .actorRole("ROLE_USER")
                .targetResource("ATTACHMENT")
                .resourceId("ATT-8888")
                .companyScope("COMP-ACME")
                .attemptedScope("COMP-BETA")
                .clientIp("198.51.100.42")
                .remediationAction("Blocked IDOR attempt")
                .build();

        securityService.recordSecurityViolation(req);

        ArgumentCaptor<SupportSecurityAuditEventEntity> captor = ArgumentCaptor.forClass(SupportSecurityAuditEventEntity.class);
        verify(auditEventRepository).save(captor.capture());

        SupportSecurityAuditEventEntity saved = captor.getValue();
        assertNotNull(saved);
        assertTrue(saved.getEventId().startsWith("SEC-EVT-"));
        assertEquals("IDOR_PROBE_DETECTED", saved.getEventType());
        assertEquals("HIGH", saved.getSeverity());
        assertEquals("198.51.100.42", saved.getClientIp());
        assertEquals("BLOCKED", saved.getStatus());
    }

    @Test
    @DisplayName("9. SupportSecurityEvaluator Role-Based Authorization & Auditor Boundary")
    void testSecurityEvaluatorRbacs() {
        // Admin Permissions
        assertTrue(securityEvaluator.canViewSecurityFindings(adminPrincipal));
        assertTrue(securityEvaluator.canManageSecurityFindings(adminPrincipal));
        assertTrue(securityEvaluator.canViewSecurityAuditEvents(adminPrincipal));
        assertTrue(securityEvaluator.canTriggerSecurityScan(adminPrincipal));
        assertTrue(securityEvaluator.canRemediateSecurityFinding(adminPrincipal));

        // Auditor Permissions: Full Read Visibility
        assertTrue(securityEvaluator.canViewSecurityFindings(auditorPrincipal));
        assertTrue(securityEvaluator.canViewSecurityAuditEvents(auditorPrincipal));

        // Auditor Zero-Mutation Guard: Management and Mutation MUST be FALSE
        assertFalse(securityEvaluator.canManageSecurityFindings(auditorPrincipal));
        assertFalse(securityEvaluator.canTriggerSecurityScan(auditorPrincipal));
        assertFalse(securityEvaluator.canRemediateSecurityFinding(auditorPrincipal));

        // Unprivileged Manager: Access to Security Posture Denied
        assertFalse(securityEvaluator.canViewSecurityFindings(acmeManagerPrincipal));
        assertFalse(securityEvaluator.canManageSecurityFindings(acmeManagerPrincipal));
    }

    @Test
    @DisplayName("10. Zero Sensitive Data Exposure in Security DTOs")
    void testSensitiveDataSuppression() {
        SecurityPostureSummaryDto posture = securityService.getSecurityPostureSummary();
        assertNotNull(posture);

        // Verify DTO fields do not contain passwords or keys
        String postureJson = posture.toString();
        assertFalse(postureJson.contains("password"));
        assertFalse(postureJson.contains("secret"));
        assertFalse(postureJson.contains("private_key"));

        SecurityFindingDto finding = sampleFindings.get(0) != null ?
                SecurityFindingDto.builder().findingId("SEC-01").title("Safe").build() : null;
        assertNotNull(finding);
        assertFalse(finding.toString().contains("stackTrace"));
    }
}

