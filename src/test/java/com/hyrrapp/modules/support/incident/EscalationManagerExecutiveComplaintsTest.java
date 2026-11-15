package com.hyrrapp.modules.support.incident;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import com.hyrrapp.modules.support.incident.escalation.entity.*;
import com.hyrrapp.modules.support.incident.escalation.repository.*;
import com.hyrrapp.modules.support.incident.escalation.service.impl.*;
import com.hyrrapp.modules.support.incident.impact.repository.IncidentImpactAssessmentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
public class EscalationManagerExecutiveComplaintsTest {

    @Mock
    private SupportEscalationRepository escalationRepository;

    @Mock
    private ExecutiveComplaintRepository complaintRepository;

    @Mock
    private EscalationOwnershipHistoryRepository ownershipHistoryRepository;

    @Mock
    private EscalationManagerialDecisionRepository decisionRepository;

    @Mock
    private EscalationInternalNoteRepository noteRepository;

    @Mock
    private EscalationTimelineEventRepository timelineEventRepository;

    @Mock
    private EscalationDeadlineRepository deadlineRepository;

    @Mock
    private MajorIncidentRepository majorIncidentRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportSecurityEvaluator securityEvaluator;
    private EscalationManagementServiceImpl escalationService;
    private ExecutiveComplaintServiceImpl complaintService;
    private EscalationDecisionServiceImpl decisionService;

    private UserPrincipal escalationManagerPrincipal;
    private UserPrincipal auditorPrincipal;

    private SupportEscalationEntity testEscalation;
    private ExecutiveComplaintEntity testComplaint;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        escalationService = new EscalationManagementServiceImpl(
                escalationRepository,
                complaintRepository,
                ownershipHistoryRepository,
                decisionRepository,
                noteRepository,
                timelineEventRepository,
                deadlineRepository,
                majorIncidentRepository,
                securityEvaluator
        );

        complaintService = new ExecutiveComplaintServiceImpl(
                complaintRepository,
                noteRepository,
                securityEvaluator
        );

        decisionService = new EscalationDecisionServiceImpl(
                decisionRepository,
                timelineEventRepository,
                securityEvaluator
        );

        escalationManagerPrincipal = UserPrincipal.builder()
                .id(100L)
                .firstName("Sarah")
                .lastName("Connor")
                .email("sarah.connor@hyrrapp.com")
                .password("hash")
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER"),
                        new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")
                ))
                .enabled(true)
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(200L)
                .firstName("Audit")
                .lastName("Officer")
                .email("auditor@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .enabled(true)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(escalationManagerPrincipal, null, escalationManagerPrincipal.getAuthorities())
        );

        testEscalation = SupportEscalationEntity.builder()
                .id(1L)
                .escalationReference("ESC-2026-0001")
                .caseId("CASE-501")
                .caseReference("TICK-2026-0501")
                .caseTitle("Critical Payment Gateway Timeout for Enterprise Tier")
                .category("CUSTOMER_IMPACT")
                .reason("Payment failures causing enterprise customer churn risk.")
                .priority("P1_CRITICAL")
                .status("SUBMITTED")
                .companyId(10L)
                .companyName("ACME Corporation")
                .currentOwnerId("100")
                .currentOwnerName("Sarah Connor")
                .currentOwnerEmail("sarah.connor@hyrrapp.com")
                .acknowledgementStatus("ASSIGNED")
                .slaPaused(false)
                .isDeadlineBreached(false)
                .version(0L)
                .build();

        testComplaint = ExecutiveComplaintEntity.builder()
                .id(1L)
                .complaintReference("CMP-2026-0001")
                .caseId("CASE-501")
                .caseReference("TICK-2026-0501")
                .escalationId(1L)
                .companyId(10L)
                .companyName("ACME Corporation")
                .customerContactName("Alice Smith")
                .customerContactEmail("asmith@acme.com")
                .customerContactTitle("VP of Engineering")
                .category("SERVICE_QUALITY")
                .intakeSource("EXECUTIVE_OUTREACH")
                .subject("Critical Platform Outage During Demo")
                .summary("Platform outage caused SLA breach during critical shareholder demo.")
                .detailedDescription("Payment service was down for over 45 minutes impacting active evaluation.")
                .confidentialityLevel("HIGHLY_CONFIDENTIAL")
                .status("UNDER_REVIEW")
                .assignedManagerId("100")
                .assignedManagerName("Sarah Connor")
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("AC-03: Create Escalation successfully initializes submitted state and defaults")
    void testCreateEscalation_Success() {
        CreateEscalationRequest request = CreateEscalationRequest.builder()
                .caseId("CASE-501")
                .caseReference("TICK-2026-0501")
                .caseTitle("Critical Payment Gateway Timeout")
                .category("CUSTOMER_IMPACT")
                .reason("Customer threat of contract termination due to billing outages.")
                .priority("P1_CRITICAL")
                .companyId(10L)
                .companyName("ACME Corporation")
                .build();

        when(escalationRepository.findActiveByCaseIdAndCategory("CASE-501", "CUSTOMER_IMPACT")).thenReturn(Collections.emptyList());
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> {
            SupportEscalationEntity e = i.getArgument(0);
            e.setId(1L);
            return e;
        });

        SupportEscalationResponse response = escalationService.createEscalation(request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("CASE-501", response.getCaseId());
        assertEquals("SUBMITTED", response.getStatus());
        assertEquals("P1_CRITICAL", response.getPriority());
        verify(escalationRepository, atLeastOnce()).save(any(SupportEscalationEntity.class));
        verify(timelineEventRepository, atLeastOnce()).save(any(EscalationTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-03: Duplicate Active Escalation on same case and category is prevented")
    void testCreateEscalation_PreventDuplicateActive() {
        CreateEscalationRequest request = CreateEscalationRequest.builder()
                .caseId("CASE-501")
                .caseReference("TICK-2026-0501")
                .category("CUSTOMER_IMPACT")
                .reason("Duplicate attempt")
                .companyId(10L)
                .build();

        when(escalationRepository.findActiveByCaseIdAndCategory("CASE-501", "CUSTOMER_IMPACT")).thenReturn(List.of(testEscalation));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                escalationService.createEscalation(request, escalationManagerPrincipal)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("active escalation already exists"));
    }

    @Test
    @DisplayName("AC-04: Accept Escalation transitions status to ACCEPTED")
    void testAcceptEscalation_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        AcceptRejectEscalationRequest request = AcceptRejectEscalationRequest.builder()
                .action("ACCEPT")
                .reason("Verified high-risk enterprise account churn probability.")
                .build();

        SupportEscalationResponse response = escalationService.acceptOrRejectEscalation(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("ACCEPTED", response.getStatus());
        verify(timelineEventRepository, atLeastOnce()).save(any(EscalationTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-04: Reject Escalation transitions status to REJECTED and records justification")
    void testRejectEscalation_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        AcceptRejectEscalationRequest request = AcceptRejectEscalationRequest.builder()
                .action("REJECT")
                .reason("Non-critical cosmetic report that does not meet escalation criteria.")
                .build();

        SupportEscalationResponse response = escalationService.acceptOrRejectEscalation(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
        assertEquals("Non-critical cosmetic report that does not meet escalation criteria.", response.getRejectionReason());
    }

    @Test
    @DisplayName("AC-05: Assign Owner updates escalation and creates ownership history record")
    void testAssignOwner_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        AssignEscalationOwnerRequest request = AssignEscalationOwnerRequest.builder()
                .ownerId("102")
                .ownerName("John Doe")
                .ownerEmail("jdoe@hyrrapp.com")
                .reason("Assigned based on enterprise support rota.")
                .build();

        SupportEscalationResponse response = escalationService.assignOwner(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("102", response.getCurrentOwnerId());
        assertEquals("John Doe", response.getCurrentOwnerName());
        assertEquals("ASSIGNED", response.getAcknowledgementStatus());
        verify(ownershipHistoryRepository, atLeastOnce()).save(any(EscalationOwnershipHistoryEntity.class));
    }

    @Test
    @DisplayName("AC-05: Acknowledge Escalation updates ownership state to ACKNOWLEDGED")
    void testAcknowledgeEscalation_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        AcknowledgeEscalationRequest request = AcknowledgeEscalationRequest.builder()
                .acknowledgementNote("Understood severity, engaging payments lead immediately.")
                .build();

        SupportEscalationResponse response = escalationService.acknowledgeEscalation(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("ACKNOWLEDGED", response.getAcknowledgementStatus());
        assertNotNull(response.getAcknowledgedAt());
        verify(timelineEventRepository, atLeastOnce()).save(any(EscalationTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-05: Transfer Owner closes previous ownership record and sets handover reason")
    void testTransferOwner_Success() {
        testEscalation.setCurrentOwnerId("100");
        testEscalation.setCurrentOwnerName("Sarah Connor");
        testEscalation.setAcknowledgementStatus("ACKNOWLEDGED");

        EscalationOwnershipHistoryEntity existingRecord = EscalationOwnershipHistoryEntity.builder()
                .id(10L)
                .escalationId(1L)
                .newOwnerId("100")
                .newOwnerName("Sarah Connor")
                .assignedAt(LocalDateTime.now().minusHours(2))
                .isAcknowledged(true)
                .build();

        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(ownershipHistoryRepository.findByEscalationIdOrderByAssignedAtDesc(1L)).thenReturn(List.of(existingRecord));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        TransferEscalationOwnerRequest request = TransferEscalationOwnerRequest.builder()
                .newOwnerId("105")
                .newOwnerName("Bob Vance")
                .newOwnerEmail("bvance@hyrrapp.com")
                .transferReason("Shift handover: APAC hours beginning.")
                .pendingTasks("Verify database connection pool metric at 02:00 UTC.")
                .build();

        SupportEscalationResponse response = escalationService.transferOwner(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("105", response.getCurrentOwnerId());
        assertEquals("Bob Vance", response.getCurrentOwnerName());
        verify(ownershipHistoryRepository, atLeastOnce()).save(any(EscalationOwnershipHistoryEntity.class));
    }

    @Test
    @DisplayName("AC-06: Update Priority logs timeline justification and updates escalation")
    void testUpdatePriority_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateEscalationPriorityRequest request = UpdateEscalationPriorityRequest.builder()
                .priority("P2_HIGH")
                .justification("Workaround deployed: secondary payment rail handling traffic successfully.")
                .build();

        SupportEscalationResponse response = escalationService.updatePriority(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("P2_HIGH", response.getPriority());
        verify(timelineEventRepository, atLeastOnce()).save(any(EscalationTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-07: Pause and Resume SLA adjusts deadlines and records pause state")
    void testPauseAndResumeSla_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. Pause SLA
        PauseSlaRequest pauseReq = PauseSlaRequest.builder()
                .paused(true)
                .reason("Awaiting customer response on private network configuration.")
                .build();

        SupportEscalationResponse paused = escalationService.pauseOrResumeSla(1L, pauseReq, escalationManagerPrincipal);
        assertTrue(paused.getSlaPaused());
        assertEquals("Awaiting customer response on private network configuration.", paused.getSlaPauseReason());

        // 2. Resume SLA
        PauseSlaRequest resumeReq = PauseSlaRequest.builder()
                .paused(false)
                .reason("Customer provided network logs.")
                .build();

        SupportEscalationResponse resumed = escalationService.pauseOrResumeSla(1L, resumeReq, escalationManagerPrincipal);
        assertFalse(resumed.getSlaPaused());
    }

    @Test
    @DisplayName("AC-08: Resolve and Close Escalation updates lifecycle state")
    void testResolveAndCloseEscalation_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(escalationRepository.save(any(SupportEscalationEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Resolve
        ResolveEscalationRequest resolveReq = ResolveEscalationRequest.builder()
                .resolutionSummary("Fixed upstream webhook TLS handshake issue.")
                .rootCauseSummary("TLS certificate mismatch on partner webhook receiver.")
                .preventiveActionNotes("Added automated certificate renewal monitoring alert.")
                .build();

        SupportEscalationResponse resolved = escalationService.resolveEscalation(1L, resolveReq, escalationManagerPrincipal);
        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("Fixed upstream webhook TLS handshake issue.", resolved.getResolutionSummary());

        // Close
        CloseEscalationRequest closeReq = CloseEscalationRequest.builder()
                .closureSummary("Customer confirmed successful billing processing over 24h period.")
                .build();

        SupportEscalationResponse closed = escalationService.closeEscalation(1L, closeReq, escalationManagerPrincipal);
        assertEquals("CLOSED", closed.getStatus());
        assertEquals("Customer confirmed successful billing processing over 24h period.", closed.getClosureSummary());
    }

    @Test
    @DisplayName("AC-09: Create Executive Complaint generates complaint record with correct confidentiality")
    void testCreateExecutiveComplaint_Success() {
        CreateExecutiveComplaintRequest request = CreateExecutiveComplaintRequest.builder()
                .caseId("CASE-501")
                .caseReference("TICK-2026-0501")
                .companyId(10L)
                .companyName("ACME Corporation")
                .customerContactName("Alice Smith")
                .customerContactEmail("asmith@acme.com")
                .customerContactTitle("VP Engineering")
                .category("SERVICE_QUALITY")
                .intakeSource("EXECUTIVE_OUTREACH")
                .subject("Critical Platform Outage During Demo")
                .summary("Platform outage caused SLA breach during critical shareholder demo.")
                .detailedDescription("Payment service was down for over 45 minutes impacting active evaluation.")
                .confidentialityLevel("HIGHLY_CONFIDENTIAL")
                .build();

        when(complaintRepository.save(any(ExecutiveComplaintEntity.class))).thenAnswer(i -> {
            ExecutiveComplaintEntity c = i.getArgument(0);
            c.setId(1L);
            return c;
        });

        ExecutiveComplaintResponse response = complaintService.createComplaint(request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("HIGHLY_CONFIDENTIAL", response.getConfidentialityLevel());
        assertEquals("Alice Smith", response.getCustomerContactName());
        verify(complaintRepository, atLeastOnce()).save(any(ExecutiveComplaintEntity.class));
    }

    @Test
    @DisplayName("AC-10: Record Complaint Outcome updates resolution fields and status")
    void testRecordComplaintOutcome_Success() {
        when(complaintRepository.findById(1L)).thenReturn(Optional.of(testComplaint));
        when(complaintRepository.save(any(ExecutiveComplaintEntity.class))).thenAnswer(i -> i.getArgument(0));

        RecordComplaintOutcomeRequest request = RecordComplaintOutcomeRequest.builder()
                .outcomeType("CORRECTIVE_ACTION_TAKEN")
                .outcomeSummary("Executive briefing conducted, credit memo issued, stability patch deployed.")
                .resolutionSummary("Detailed timeline shared with ACME executive sponsor.")
                .build();

        ExecutiveComplaintResponse response = complaintService.recordOutcome(1L, request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("RESOLVED", response.getStatus());
        assertEquals("CORRECTIVE_ACTION_TAKEN", response.getOutcomeType());
    }

    @Test
    @DisplayName("AC-11: Record Managerial Decision stores rationale and links to escalation")
    void testRecordManagerialDecision_Success() {
        when(escalationRepository.findById(1L)).thenReturn(Optional.of(testEscalation));
        when(decisionRepository.save(any(EscalationManagerialDecisionEntity.class))).thenAnswer(i -> {
            EscalationManagerialDecisionEntity d = i.getArgument(0);
            d.setId(1L);
            return d;
        });

        RecordManagerialDecisionRequest request = RecordManagerialDecisionRequest.builder()
                .escalationId(1L)
                .decisionType("WORKAROUND_AUTHORIZED")
                .title("Authorized manual bypass of webhook rate limits for ACME tier")
                .rationale("Critical business impact overrides standard rate limiter until Redis patch.")
                .followUpRequirements("Review Redis capacity on Monday.")
                .evidenceReferences("INC-2026-0001, CASE-501")
                .build();

        EscalationDecisionResponse response = decisionService.recordDecision(request, escalationManagerPrincipal);

        assertNotNull(response);
        assertEquals("WORKAROUND_AUTHORIZED", response.getDecisionType());
        assertEquals("Authorized manual bypass of webhook rate limits for ACME tier", response.getTitle());
        verify(timelineEventRepository, atLeastOnce()).save(any(EscalationTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-12: Auditor Zero-Mutation Guard prevents mutation actions for ROLE_SUPPORT_AUDITOR")
    void testAuditorZeroMutationGuard_PreventMutations() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(auditorPrincipal, null, auditorPrincipal.getAuthorities())
        );

        CreateEscalationRequest createReq = CreateEscalationRequest.builder().caseId("CASE-501").reason("Audit test").build();
        assertThrows(AccessDeniedException.class, () ->
                escalationService.createEscalation(createReq, auditorPrincipal)
        );

        TransferEscalationOwnerRequest transferReq = TransferEscalationOwnerRequest.builder().newOwnerId("102").build();
        assertThrows(AccessDeniedException.class, () ->
                escalationService.transferOwner(1L, transferReq, auditorPrincipal)
        );

        CreateExecutiveComplaintRequest complaintReq = CreateExecutiveComplaintRequest.builder().subject("Audit test").build();
        assertThrows(AccessDeniedException.class, () ->
                complaintService.createComplaint(complaintReq, auditorPrincipal)
        );

        RecordManagerialDecisionRequest decisionReq = RecordManagerialDecisionRequest.builder().title("Audit decision").build();
        assertThrows(AccessDeniedException.class, () ->
                decisionService.recordDecision(decisionReq, auditorPrincipal)
        );

        PauseSlaRequest pauseReq = PauseSlaRequest.builder().paused(true).reason("Audit pause").build();
        assertThrows(AccessDeniedException.class, () ->
                escalationService.pauseOrResumeSla(1L, pauseReq, auditorPrincipal)
        );
    }
}
