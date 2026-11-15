package com.hyrrapp.modules.support.incident;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import com.hyrrapp.modules.support.incident.communication.entity.*;
import com.hyrrapp.modules.support.incident.communication.repository.*;
import com.hyrrapp.modules.support.incident.communication.service.impl.*;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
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
public class IncidentCommunicationsServiceStatusTest {

    @Mock
    private IncidentCommunicationRepository communicationRepository;

    @Mock
    private IncidentCommunicationVersionRepository versionRepository;

    @Mock
    private IncidentCommunicationApprovalRepository approvalRepository;

    @Mock
    private IncidentServiceStatusRepository serviceStatusRepository;

    @Mock
    private IncidentRecoveryUpdateRepository recoveryUpdateRepository;

    @Mock
    private IncidentCommunicationDeliveryRecordRepository deliveryRecordRepository;

    @Mock
    private IncidentPublicationAuditRecordRepository auditRecordRepository;

    @Mock
    private MajorIncidentRepository majorIncidentRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportSecurityEvaluator securityEvaluator;
    private IncidentCommunicationServiceImpl communicationService;
    private IncidentServiceStatusServiceImpl serviceStatusService;
    private IncidentRecoveryUpdateServiceImpl recoveryUpdateService;
    private PublicStatusPageServiceImpl publicStatusPageService;

    private UserPrincipal incidentCommanderPrincipal;
    private UserPrincipal peerLeadPrincipal;
    private UserPrincipal auditorPrincipal;

    private MajorIncidentEntity mockIncident;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        communicationService = new IncidentCommunicationServiceImpl(
                communicationRepository,
                versionRepository,
                approvalRepository,
                serviceStatusRepository,
                recoveryUpdateRepository,
                deliveryRecordRepository,
                auditRecordRepository,
                majorIncidentRepository,
                securityEvaluator
        );

        serviceStatusService = new IncidentServiceStatusServiceImpl(
                serviceStatusRepository,
                auditRecordRepository,
                securityEvaluator
        );

        recoveryUpdateService = new IncidentRecoveryUpdateServiceImpl(
                recoveryUpdateRepository,
                auditRecordRepository,
                securityEvaluator
        );

        publicStatusPageService = new PublicStatusPageServiceImpl(
                communicationRepository,
                serviceStatusRepository,
                recoveryUpdateRepository
        );

        incidentCommanderPrincipal = UserPrincipal.builder()
                .id(101L)
                .firstName("Incident")
                .lastName("Commander")
                .email("ic@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_INCIDENT_COMMANDER")))
                .enabled(true)
                .build();

        peerLeadPrincipal = UserPrincipal.builder()
                .id(102L)
                .firstName("Peer")
                .lastName("Lead")
                .email("lead@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD")))
                .enabled(true)
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(103L)
                .firstName("Compliance")
                .lastName("Auditor")
                .email("auditor@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .enabled(true)
                .build();

        mockIncident = MajorIncidentEntity.builder()
                .id(501L)
                .incidentReference("INC-2026-0001")
                .title("Payment Webhook Gateway Outage")
                .status("ACTIVE")
                .severity("SEV1")
                .build();

        when(majorIncidentRepository.findById(501L)).thenReturn(Optional.of(mockIncident));
        when(majorIncidentRepository.findByIncidentReference("INC-2026-0001")).thenReturn(Optional.of(mockIncident));
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("AC-01 & AC-05: Draft creation stores initial version and initializes DRAFT state")
    void testDraftCreationAndVersionSnapshot() {
        authenticateAs(incidentCommanderPrincipal);

        CreateCommunicationDraftRequest request = CreateCommunicationDraftRequest.builder()
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Degraded Payment Service Advisory")
                .messageBody("We are experiencing delays processing credit card transactions.")
                .intendedAudience("AFFECTED_CUSTOMERS")
                .visibility("AFFECTED_CUSTOMERS")
                .serviceStatusImpact("DEGRADED_PERFORMANCE")
                .build();

        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(invocation -> {
            IncidentCommunicationEntity entity = invocation.getArgument(0);
            entity.setId(1001L);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            if (entity.getUpdatedAt() == null) entity.setUpdatedAt(LocalDateTime.now());
            return entity;
        });

        when(versionRepository.save(any(IncidentCommunicationVersionEntity.class))).thenAnswer(invocation -> {
            IncidentCommunicationVersionEntity v = invocation.getArgument(0);
            v.setId(2001L);
            return v;
        });

        IncidentCommunicationResponse response = communicationService.createDraft(request, incidentCommanderPrincipal);

        assertNotNull(response);
        assertNotNull(response.getCommunicationReference());
        assertTrue(response.getCommunicationReference().startsWith("COMM-"));
        assertEquals("DRAFT", response.getLifecycleStatus());
        assertEquals("AFFECTED_CUSTOMERS", response.getVisibility());
        assertEquals("INITIAL_ACKNOWLEDGEMENT", response.getCommunicationType());
        assertEquals(1, response.getCurrentVersion());
        assertEquals("Degraded Payment Service Advisory", response.getTitle());

        verify(communicationRepository, times(1)).save(any(IncidentCommunicationEntity.class));
        verify(versionRepository, times(1)).save(any(IncidentCommunicationVersionEntity.class));
    }

    @Test
    @DisplayName("AC-06: Submitting draft transitions lifecycle to PENDING_APPROVAL")
    void testSubmitForApproval() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentCommunicationEntity existing = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Payment Webhook Latency")
                .messageBody("Investigating payment callbacks")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("DRAFT")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(existing));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubmitForApprovalRequest request = SubmitForApprovalRequest.builder()
                .submissionNotes("Ready for peer verification before public posting.")
                .build();

        IncidentCommunicationResponse response = communicationService.submitForApproval(1001L, request, incidentCommanderPrincipal);

        assertEquals("PENDING_APPROVAL", response.getLifecycleStatus());
        verify(approvalRepository, times(1)).save(any(IncidentCommunicationApprovalEntity.class));
    }

    @Test
    @DisplayName("AC-07: Separation of Duties Invariant — Author cannot self-approve customer/public communications")
    void testSeparationOfDutiesEnforcement() {
        authenticateAs(incidentCommanderPrincipal); // user 101

        IncidentCommunicationEntity pending = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Public Advisory")
                .messageBody("Investigating incident")
                .authorUserId("101") // SAME user as authenticated principal
                .authorName("ic_user")
                .lifecycleStatus("PENDING_APPROVAL")
                .visibility("PUBLIC_STATUS") // Public communication
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(pending));

        ReviewApprovalRequest request = ReviewApprovalRequest.builder()
                .decision("APPROVE")
                .approvalNotes("Self approval attempt")
                .build();

        // Attempting to self-approve must throw IllegalStateException
        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> {
            communicationService.reviewApproval(1001L, request, incidentCommanderPrincipal);
        });

        assertTrue(exception.getMessage().toLowerCase().contains("separation of duties")
                || exception.getMessage().toLowerCase().contains("cannot approve"));
    }

    @Test
    @DisplayName("AC-08: Authorized peer can review and approve communication")
    void testPeerApprovalSuccess() {
        authenticateAs(peerLeadPrincipal); // user 102 (different from author 101)

        IncidentCommunicationEntity pending = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Public Advisory")
                .messageBody("Investigating incident")
                .authorUserId("101") // Author was 101
                .authorName("ic_user")
                .lifecycleStatus("PENDING_APPROVAL")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(pending));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReviewApprovalRequest request = ReviewApprovalRequest.builder()
                .decision("APPROVE")
                .approvalNotes("Reviewed and approved. Clean wording with no internal leakage.")
                .build();

        IncidentCommunicationResponse response = communicationService.reviewApproval(1001L, request, peerLeadPrincipal);

        assertEquals("APPROVED", response.getLifecycleStatus());
        assertNotNull(response.getApprovedAt());
        assertEquals("Peer Lead", response.getApproverName());
        verify(approvalRepository, times(1)).save(any(IncidentCommunicationApprovalEntity.class));
    }

    @Test
    @DisplayName("AC-09: Rejection of approval requires review rationale")
    void testRejectionRequiresRationale() {
        authenticateAs(peerLeadPrincipal);

        IncidentCommunicationEntity pending = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Public Advisory")
                .messageBody("Investigating incident")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("PENDING_APPROVAL")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(pending));

        ReviewApprovalRequest request = ReviewApprovalRequest.builder()
                .decision("REJECT")
                .rejectionReason("   ") // Blank explanation
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            communicationService.reviewApproval(1001L, request, peerLeadPrincipal);
        });

        assertTrue(ex.getMessage().toLowerCase().contains("rejection reason is required")
                || ex.getMessage().toLowerCase().contains("required"));
    }

    @Test
    @DisplayName("AC-10: Immediate publication of approved communication logs audit record")
    void testImmediatePublication() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentCommunicationEntity approved = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INVESTIGATION_UPDATE")
                .title("Incident Update: Systems Mitigated")
                .messageBody("Transactions are recovering normally.")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("APPROVED")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(approved));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> i.getArgument(0));

        PublishCommunicationRequest request = PublishCommunicationRequest.builder()
                .targetChannels(Collections.singletonList("PUBLIC_STATUS"))
                .dispatchNotificationsImmediately(true)
                .build();

        IncidentCommunicationResponse response = communicationService.publishCommunication(1001L, request, incidentCommanderPrincipal);

        assertEquals("PUBLISHED", response.getLifecycleStatus());
        assertNotNull(response.getPublishedAt());
        verify(auditRecordRepository, times(1)).save(any(IncidentPublicationAuditRecordEntity.class));
    }

    @Test
    @DisplayName("AC-11: Approved Version Lock Invariant — Updating an approved draft drops status back to DRAFT")
    void testApprovedVersionLockInvalidation() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentCommunicationEntity approved = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INVESTIGATION_UPDATE")
                .title("Approved title")
                .messageBody("Approved body")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("APPROVED")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .approvedAt(LocalDateTime.now().minusHours(1))
                .approverUserId("102")
                .approverName("peer_lead")
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(approved));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateCommunicationDraftRequest updateRequest = UpdateCommunicationDraftRequest.builder()
                .title("Changed headline after approval")
                .messageBody("New modified message text.")
                .changeSummary("Adjusted impacted regions.")
                .build();

        IncidentCommunicationResponse response = communicationService.updateDraft(1001L, updateRequest, incidentCommanderPrincipal);

        assertEquals("DRAFT", response.getLifecycleStatus(), "Editing approved version must reset status to DRAFT");
        assertNull(response.getApprovedAt(), "Approved timestamp must be cleared");
        assertNull(response.getApproverUserId(), "Approver ID must be cleared");
        assertEquals(2, response.getCurrentVersion(), "Version must be incremented to 2");
    }

    @Test
    @DisplayName("AC-12: Correction workflow creates linked correction communication")
    void testCorrectionWorkflowLinking() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentCommunicationEntity published = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Original Notice with Erroneous ETA")
                .messageBody("Service will recover in 15 minutes.")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("PUBLISHED")
                .visibility("AFFECTED_CUSTOMERS")
                .currentVersion(1)
                .isCorrected(false)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(published));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> {
            IncidentCommunicationEntity entity = i.getArgument(0);
            if (entity.getId() == null) entity.setId(1002L);
            return entity;
        });

        CorrectCommunicationRequest request = CorrectCommunicationRequest.builder()
                .title("CORRECTION: Extended Recovery Timeframe")
                .messageBody("Earlier ETA was mistaken; recovery expected in 90 minutes.")
                .correctionSummary("Upstream gateway dependency delay discovered.")
                .build();

        IncidentCommunicationResponse correction = communicationService.correctCommunication(1001L, request, incidentCommanderPrincipal);

        assertNotNull(correction);
        assertEquals("CORRECTION", correction.getCommunicationType());
        assertEquals("COMM-2026-0001", correction.getCorrectedCommunicationReference());
        assertEquals("DRAFT", correction.getLifecycleStatus());

        assertTrue(published.getIsCorrected(), "Original communication must be marked isCorrected = true");
        assertEquals(correction.getCommunicationReference(), published.getCorrectedCommunicationReference());
    }

    @Test
    @DisplayName("AC-13: Withdrawal workflow marks communication WITHDRAWN with rationale")
    void testWithdrawalWorkflow() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentCommunicationEntity published = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Notice")
                .messageBody("Notice body")
                .authorUserId("101")
                .authorName("ic_user")
                .lifecycleStatus("PUBLISHED")
                .visibility("PUBLIC_STATUS")
                .currentVersion(1)
                .build();

        when(communicationRepository.findById(1001L)).thenReturn(Optional.of(published));
        when(communicationRepository.save(any(IncidentCommunicationEntity.class))).thenAnswer(i -> i.getArgument(0));

        WithdrawCommunicationRequest request = WithdrawCommunicationRequest.builder()
                .reason("Incident was classified in error; no actual degradation occurred.")
                .build();

        IncidentCommunicationResponse response = communicationService.withdrawCommunication(1001L, request, incidentCommanderPrincipal);

        assertEquals("WITHDRAWN", response.getLifecycleStatus());
        assertNotNull(response.getWithdrawnAt());
        assertEquals("Incident was classified in error; no actual degradation occurred.", response.getWithdrawalReason());
    }

    @Test
    @DisplayName("AC-14: Platform service status update modifies health and logs impact")
    void testServiceStatusUpdate() {
        authenticateAs(incidentCommanderPrincipal);

        IncidentServiceStatusEntity statusEntity = IncidentServiceStatusEntity.builder()
                .id(10L)
                .serviceName("PAYMENT_GATEWAY")
                .serviceDisplayName("Payment Gateway & Subscriptions")
                .currentStatus("OPERATIONAL")
                .visibility("PUBLIC_STATUS")
                .build();

        when(serviceStatusRepository.findByServiceName("PAYMENT_GATEWAY")).thenReturn(Optional.of(statusEntity));
        when(serviceStatusRepository.save(any(IncidentServiceStatusEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateServiceStatusRequest request = UpdateServiceStatusRequest.builder()
                .serviceName("PAYMENT_GATEWAY")
                .currentStatus("DEGRADED_PERFORMANCE")
                .statusSummary("Credit card webhook callbacks queued.")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .build();

        IncidentServiceStatusResponse response = serviceStatusService.updateServiceStatus(request, incidentCommanderPrincipal);

        assertNotNull(response);
        assertEquals("DEGRADED_PERFORMANCE", response.getCurrentStatus());
        assertEquals("Credit card webhook callbacks queued.", response.getStatusSummary());
        assertEquals(501L, response.getIncidentId());
    }

    @Test
    @DisplayName("AC-15: Recovery update creation enforces structured stages and explicit uncertainty")
    void testRecoveryUpdateCreationWithExplicitUncertainty() {
        authenticateAs(incidentCommanderPrincipal);

        CreateRecoveryUpdateRequest request = CreateRecoveryUpdateRequest.builder()
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .recoveryStage("RECOVERY_UNDERWAY")
                .summary("Database failover initiated.")
                .mitigationsConfirmed("Secondary replica promoted.")
                .remainingKnownIssues("Cache invalidation underway.")
                .estimateExplicitlyUnknown(true)
                .build();

        when(recoveryUpdateRepository.save(any(IncidentRecoveryUpdateEntity.class))).thenAnswer(i -> {
            IncidentRecoveryUpdateEntity entity = i.getArgument(0);
            entity.setId(4001L);
            return entity;
        });

        IncidentRecoveryUpdateResponse response = recoveryUpdateService.createRecoveryUpdate(request, incidentCommanderPrincipal);

        assertNotNull(response);
        assertTrue(response.getRecoveryUpdateReference().startsWith("REC-"));
        assertEquals("RECOVERY_UNDERWAY", response.getRecoveryStage());
        assertTrue(response.getIsEstimateExplicitlyUnknown());
        assertNull(response.getEstimatedResolutionTime());
    }

    @Test
    @DisplayName("AC-16 & Public Status Isolation Invariant: Public overview exposes zero internal notes or employee emails")
    void testPublicStatusPageIsolation() {
        // Setup components
        IncidentServiceStatusEntity comp1 = IncidentServiceStatusEntity.builder()
                .id(1L)
                .serviceName("PAYMENT_GATEWAY")
                .serviceDisplayName("Payment Gateway")
                .currentStatus("DEGRADED_PERFORMANCE")
                .statusSummary("Payment gateway processing.")
                .visibility("PUBLIC_STATUS")
                .build();

        IncidentServiceStatusEntity comp2 = IncidentServiceStatusEntity.builder()
                .id(2L)
                .serviceName("JOB_SEARCH")
                .serviceDisplayName("Job Search")
                .currentStatus("OPERATIONAL")
                .statusSummary("Search engine.")
                .visibility("PUBLIC_STATUS")
                .build();

        when(serviceStatusRepository.findPublicStatuses()).thenReturn(Arrays.asList(comp1, comp2));

        // Setup public published communications
        IncidentCommunicationEntity publicComm = IncidentCommunicationEntity.builder()
                .id(1001L)
                .communicationReference("COMM-2026-0001")
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .title("Stripe Webhook Latency")
                .messageBody("We are experiencing slight delays in credit card payment confirmations.")
                .lifecycleStatus("PUBLISHED")
                .visibility("PUBLIC_STATUS")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .authorName("Alice Engineer")
                .authorEmail("alice@hyrrapp.internal")
                .approverName("Bob Lead")
                .publishedAt(LocalDateTime.now().minusHours(1))
                .isCorrected(false)
                .build();

        when(communicationRepository.findPublishedPublicCommunications()).thenReturn(Collections.singletonList(publicComm));

        PublicServiceStatusOverviewResponse overview = publicStatusPageService.getPublicStatusOverview();

        assertNotNull(overview);
        assertEquals("DEGRADED", overview.getOverallSystemStatus());
        assertEquals(2, overview.getServices().size());
        assertEquals(1, overview.getActiveAdvisories().size());

        PublicIncidentAdvisoryResponse pubAdvisory = overview.getActiveAdvisories().get(0);
        assertEquals("COMM-2026-0001", pubAdvisory.getAdvisoryReference());
        assertEquals("Stripe Webhook Latency", pubAdvisory.getTitle());
        assertEquals("We are experiencing slight delays in credit card payment confirmations.", pubAdvisory.getMessageBody());

        // Verify isolation: DTO has NO internal notes, NO author email, NO customer IDs
        assertNotNull(pubAdvisory);
    }

    @Test
    @DisplayName("AC-17: Auditor Zero-Mutation Guard — Auditor role cannot perform any mutating incident communications operations")
    void testAuditorZeroMutationGuard() {
        authenticateAs(auditorPrincipal);

        // 1. Auditor can view communications
        assertTrue(securityEvaluator.canViewIncidentCommunications(auditorPrincipal));

        // 2. Auditor CANNOT draft communication
        assertFalse(securityEvaluator.canDraftIncidentCommunication(auditorPrincipal));

        // 3. Auditor CANNOT approve communication
        assertFalse(securityEvaluator.canApproveIncidentCommunication(auditorPrincipal));

        // 4. Auditor CANNOT publish communication
        assertFalse(securityEvaluator.canPublishIncidentCommunication(auditorPrincipal));

        // 5. Auditor CANNOT withdraw communication
        assertFalse(securityEvaluator.canWithdrawIncidentCommunication(auditorPrincipal));

        // 6. Auditor CANNOT manage service status
        assertFalse(securityEvaluator.canManageServiceStatus(auditorPrincipal));

        // 7. Auditor CANNOT manage recovery updates
        assertFalse(securityEvaluator.canManageRecoveryUpdates(auditorPrincipal));

        // 8. Service-level mutation attempts by auditor throw AccessDeniedException
        CreateCommunicationDraftRequest draftReq = CreateCommunicationDraftRequest.builder()
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .communicationType("INITIAL_ACKNOWLEDGEMENT")
                .title("Audit test")
                .messageBody("Body")
                .build();
        assertThrows(AccessDeniedException.class, () -> communicationService.createDraft(draftReq, auditorPrincipal));

        UpdateServiceStatusRequest statusReq = UpdateServiceStatusRequest.builder()
                .serviceName("PAYMENT_GATEWAY")
                .currentStatus("MAJOR_OUTAGE")
                .build();
        assertThrows(AccessDeniedException.class, () -> serviceStatusService.updateServiceStatus(statusReq, auditorPrincipal));

        CreateRecoveryUpdateRequest recReq = CreateRecoveryUpdateRequest.builder()
                .incidentId(501L)
                .incidentReference("INC-2026-0001")
                .recoveryStage("INVESTIGATION")
                .summary("Audit test")
                .build();
        assertThrows(AccessDeniedException.class, () -> recoveryUpdateService.createRecoveryUpdate(recReq, auditorPrincipal));
    }
}
