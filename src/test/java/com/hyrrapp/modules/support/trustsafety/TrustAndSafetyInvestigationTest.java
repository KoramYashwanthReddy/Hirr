package com.hyrrapp.modules.support.trustsafety;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.trustsafety.dto.*;
import com.hyrrapp.modules.support.trustsafety.entity.*;
import com.hyrrapp.modules.support.trustsafety.repository.*;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyNotificationService;
import com.hyrrapp.modules.support.trustsafety.service.impl.TrustSafetyInvestigationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TrustAndSafetyInvestigationTest {

    @Mock
    private TrustSafetyInvestigationRepository investigationRepository;

    @Mock
    private TrustSafetyInvestigationAssignmentRepository assignmentRepository;

    @Mock
    private TrustSafetyInvestigationNoteRepository noteRepository;

    @Mock
    private TrustSafetyRelatedEntityRepository relatedEntityRepository;

    @Mock
    private TrustSafetyEvidenceReferenceRepository evidenceReferenceRepository;

    @Mock
    private TrustSafetyAuditService auditService;

    @Mock
    private TrustSafetyNotificationService notificationService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private TrustSafetySecretSanitizer sanitizer;
    private SupportSecurityEvaluator securityEvaluator;
    private TrustSafetyInvestigationServiceImpl investigationService;

    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;
    private UserPrincipal generalAgentUser;

    @BeforeEach
    void setUp() {
        sanitizer = new TrustSafetySecretSanitizer();
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        investigationService = new TrustSafetyInvestigationServiceImpl(
                investigationRepository,
                assignmentRepository,
                noteRepository,
                relatedEntityRepository,
                evidenceReferenceRepository,
                auditService,
                notificationService,
                sanitizer,
                securityEvaluator
        );

        specialistUser = UserPrincipal.builder()
                .id(201L)
                .email("ts.specialist@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_SPECIALIST")))
                .build();

        managerUser = UserPrincipal.builder()
                .id(202L)
                .email("ts.manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(203L)
                .email("quality.auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        generalAgentUser = UserPrincipal.builder()
                .id(204L)
                .email("general.agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        setSecurityContext(specialistUser);
    }

    private void setSecurityContext(UserPrincipal principal) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Test 1: Register investigation creates TSI-YYYY-XXXX reference, initial OPEN status, and audit log")
    void testRegisterInvestigationSuccess() {
        RegisterInvestigationRequest request = RegisterInvestigationRequest.builder()
                .title("Compromised Recruiter Account Investigation")
                .category("IDENTITY_IMPERSONATION")
                .initialSummary("Anomalous rapid login sequence across disjoint IP addresses")
                .severity("HIGH")
                .priority("HIGH")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.count()).thenReturn(5L);
        when(investigationRepository.existsByInvestigationReference(any())).thenReturn(false);
        when(investigationRepository.save(any(TrustSafetyInvestigationEntity.class))).thenAnswer(inv -> {
            TrustSafetyInvestigationEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        TrustSafetyInvestigationResponse response = investigationService.registerInvestigation(request, specialistUser);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertTrue(response.getInvestigationReference().startsWith("TSI-"));
        assertEquals("OPEN", response.getStatus());
        assertEquals("HIGH", response.getSeverity());
        assertEquals("CONFIDENTIAL", response.getConfidentialityLevel());

        verify(auditService, times(1)).recordAuditEvent(
                eq(10L), eq(response.getInvestigationReference()), eq("INVESTIGATION_REGISTERED"),
                isNull(), eq("OPEN"), any(), any(), any(), any()
        );
    }

    @Test
    @DisplayName("Test 2: Assign investigator transitions status to ASSIGNED, logs history and notification")
    void testAssignInvestigatorSuccess() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .title("Test Investigation")
                .category("USER_SAFETY")
                .initialSummary("Summary")
                .status("OPEN")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(relatedEntityRepository.findByInvestigationId(1L)).thenReturn(List.of());
        when(investigationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssignInvestigatorRequest request = AssignInvestigatorRequest.builder()
                .newInvestigatorId("inv-405")
                .newInvestigatorName("Jane Doe")
                .newTeamId("ts-team-alpha")
                .assignmentReason("Workload balance")
                .build();

        TrustSafetyInvestigationResponse response = investigationService.assignInvestigator(1L, request, specialistUser);

        assertNotNull(response);
        assertEquals("ASSIGNED", response.getStatus());
        assertEquals("inv-405", response.getAssignedInvestigatorId());
        assertEquals("Jane Doe", response.getAssignedInvestigatorName());

        verify(assignmentRepository, times(1)).save(any(TrustSafetyInvestigationAssignmentEntity.class));
        verify(notificationService, times(1)).notifyInvestigatorAssigned(any(), any());
    }

    @Test
    @DisplayName("Test 3: Conflict of interest detection blocks investigator assignment when investigator is subject")
    void testConflictOfInterestDetection() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .title("Test Conflict")
                .category("USER_SAFETY")
                .initialSummary("Summary")
                .status("OPEN")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        TrustSafetyRelatedEntity subjectEntity = TrustSafetyRelatedEntity.builder()
                .id(101L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .entityType("USER")
                .entityId("inv-conflicted-99")
                .relationshipRole("SUBJECT")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(relatedEntityRepository.findByInvestigationId(1L)).thenReturn(List.of(subjectEntity));

        AssignInvestigatorRequest request = AssignInvestigatorRequest.builder()
                .newInvestigatorId("inv-conflicted-99")
                .newInvestigatorName("Conflicted Investigator")
                .assignmentReason("Self assignment test")
                .acknowledgeConflictOverride(false)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                investigationService.assignInvestigator(1L, request, specialistUser)
        );

        assertTrue(ex.getMessage().contains("Conflict of interest detected"));
        assertTrue(investigation.getHasConflictOfInterest());
        verify(notificationService, times(1)).notifyConflictFlagged(any(), eq("inv-conflicted-99"), any());
    }

    @Test
    @DisplayName("Test 4: Managerial conflict of interest override successfully approves assignment with audited reason")
    void testConflictOfInterestManagerialOverride() {
        setSecurityContext(managerUser); // Support Manager has override privileges

        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .title("Test Conflict Override")
                .category("USER_SAFETY")
                .initialSummary("Summary")
                .status("OPEN")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        TrustSafetyRelatedEntity subjectEntity = TrustSafetyRelatedEntity.builder()
                .id(101L)
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .entityType("USER")
                .entityId("inv-conflicted-99")
                .relationshipRole("SUBJECT")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(relatedEntityRepository.findByInvestigationId(1L)).thenReturn(List.of(subjectEntity));
        when(investigationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssignInvestigatorRequest request = AssignInvestigatorRequest.builder()
                .newInvestigatorId("inv-conflicted-99")
                .newInvestigatorName("Conflicted Investigator")
                .assignmentReason("Supervised administrative oversight")
                .acknowledgeConflictOverride(true)
                .conflictOverrideReason("Manager reviewed and approved under strict oversight protocol")
                .build();

        TrustSafetyInvestigationResponse response = investigationService.assignInvestigator(1L, request, managerUser);

        assertNotNull(response);
        assertTrue(response.getHasConflictOfInterest());
        assertTrue(response.getConflictOverrideApproved());
        assertEquals("Manager reviewed and approved under strict oversight protocol", response.getConflictOverrideReason());
        assertEquals("inv-conflicted-99", response.getAssignedInvestigatorId());
    }

    @Test
    @DisplayName("Test 5: Status transition matrix permits valid lifecycle progression and rejects invalid leaps")
    void testStatusTransitionLifecycle() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .status("OPEN")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(investigationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Valid: OPEN -> IN_INVESTIGATION
        TransitionInvestigationStatusRequest validReq = TransitionInvestigationStatusRequest.builder()
                .targetStatus("IN_INVESTIGATION")
                .transitionRationale("Triage finished")
                .build();
        TrustSafetyInvestigationResponse r1 = investigationService.transitionStatus(1L, validReq, specialistUser);
        assertEquals("IN_INVESTIGATION", r1.getStatus());

        // Invalid: IN_INVESTIGATION -> REOPENED (Not allowed directly)
        TransitionInvestigationStatusRequest invalidReq = TransitionInvestigationStatusRequest.builder()
                .targetStatus("REOPENED")
                .transitionRationale("Invalid jump")
                .build();
        assertThrows(IllegalArgumentException.class, () ->
                investigationService.transitionStatus(1L, invalidReq, specialistUser)
        );
    }

    @Test
    @DisplayName("Test 6: Case closure enforces mandatory closure reason and resolution summary")
    void testInvestigationClosureRequirements() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .status("IN_INVESTIGATION")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(investigationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Missing resolution summary
        CloseInvestigationRequest missingSummary = CloseInvestigationRequest.builder()
                .closureReason("POLICY_ENFORCED")
                .resolutionSummary("")
                .build();
        assertThrows(IllegalArgumentException.class, () ->
                investigationService.closeInvestigation(1L, missingSummary, specialistUser)
        );

        // Valid close
        CloseInvestigationRequest validClose = CloseInvestigationRequest.builder()
                .closureReason("POLICY_ENFORCED")
                .resolutionSummary("Account suspended permanently following Terms of Service Section 4.2 breach.")
                .build();
        TrustSafetyInvestigationResponse response = investigationService.closeInvestigation(1L, validClose, specialistUser);

        assertEquals("CLOSED", response.getStatus());
        assertEquals("POLICY_ENFORCED", response.getClosureReason());
        assertNotNull(response.getClosedAt());
    }

    @Test
    @DisplayName("Test 7: Reopening a closed case preserves previous closure history and records reopening audit")
    void testInvestigationReopeningPreservesHistory() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .status("CLOSED")
                .closureReason("NO_VIOLATION_FOUND")
                .resolutionSummary("Initial review showed no evidence of tampering.")
                .closedAt(LocalDateTime.now().minusDays(2))
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(investigationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReopenInvestigationRequest reopenReq = ReopenInvestigationRequest.builder()
                .reopeningReason("Newly surfaced external law enforcement request with IP telemetry.")
                .build();

        TrustSafetyInvestigationResponse response = investigationService.reopenInvestigation(1L, reopenReq, specialistUser);

        assertEquals("REOPENED", response.getStatus());
        assertNull(response.getClosedAt());
        assertNull(response.getClosureReason());
        assertEquals("NO_VIOLATION_FOUND", response.getPreviousClosureReason());
        assertEquals("Initial review showed no evidence of tampering.", response.getPreviousResolutionSummary());
        assertEquals("Newly surfaced external law enforcement request with IP telemetry.", response.getReopeningReason());

        verify(auditService, times(1)).recordAuditEvent(
                eq(1L), eq("TSI-2026-0001"), eq("INVESTIGATION_REOPENED"),
                eq("CLOSED"), eq("REOPENED"), any(), any(), any(), any()
        );
    }

    @Test
    @DisplayName("Test 8: Confidential notes automatically redact Bearer tokens and sensitive API keys")
    void testConfidentialNoteSecretSanitization() {
        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .confidentialityLevel("CONFIDENTIAL")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(noteRepository.save(any(TrustSafetyInvestigationNoteEntity.class))).thenAnswer(inv -> {
            TrustSafetyInvestigationNoteEntity note = inv.getArgument(0);
            note.setId(55L);
            return note;
        });

        CreateInvestigationNoteRequest request = CreateInvestigationNoteRequest.builder()
                .noteType("INTERNAL_NOTE")
                .content("Attacker intercepted header Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.secret and api_key='sk_live_994182948192'")
                .build();

        InvestigationNoteResponse response = investigationService.addNote(1L, request, specialistUser);

        assertNotNull(response);
        assertFalse(response.getContent().contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"));
        assertFalse(response.getContent().contains("sk_live_994182948192"));
        assertTrue(response.getContent().contains("Bearer [REDACTED_CREDENTIAL]"));
        assertTrue(response.getContent().contains("api_key=[REDACTED_SECRET]"));
    }

    @Test
    @DisplayName("Test 9: Auditor Zero-Mutation Guard blocks auditor role from creating, assigning, or modifying cases")
    void testAuditorZeroMutationGuard() {
        setSecurityContext(auditorUser);

        RegisterInvestigationRequest regReq = RegisterInvestigationRequest.builder()
                .title("Auditor Attempted Investigation")
                .category("PLATFORM_ABUSE")
                .initialSummary("Summary")
                .build();

        // Register blocked
        assertThrows(AccessDeniedException.class, () ->
                investigationService.registerInvestigation(regReq, auditorUser)
        );

        // Assign blocked
        AssignInvestigatorRequest assignReq = AssignInvestigatorRequest.builder()
                .newInvestigatorId("inv-101")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                investigationService.assignInvestigator(1L, assignReq, auditorUser)
        );

        // Close blocked
        CloseInvestigationRequest closeReq = CloseInvestigationRequest.builder()
                .closureReason("POLICY_ENFORCED")
                .resolutionSummary("Summary")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                investigationService.closeInvestigation(1L, closeReq, auditorUser)
        );
    }

    @Test
    @DisplayName("Test 10: General support agents and regular platform users are strictly blocked from Trust & Safety")
    void testGeneralSupportAndCustomerIsolation() {
        setSecurityContext(generalAgentUser);

        // General support agent cannot view dashboard
        assertFalse(securityEvaluator.canViewTrustSafetyDashboard());

        // General support agent cannot view restricted investigations
        assertFalse(securityEvaluator.canViewTrustSafetyInvestigation(1L, "CONFIDENTIAL", "inv-other"));

        // General support agent cannot create investigations
        assertFalse(securityEvaluator.canCreateTrustSafetyInvestigation());

        // Calling dashboard stats throws AccessDeniedException
        assertThrows(AccessDeniedException.class, () ->
                investigationService.getDashboardStats(generalAgentUser)
        );
    }
}

