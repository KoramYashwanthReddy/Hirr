package com.hyrrapp.modules.support.incident;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.department.repository.SupportDepartmentRepository;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.impact.dto.*;
import com.hyrrapp.modules.support.incident.impact.entity.*;
import com.hyrrapp.modules.support.incident.impact.repository.*;
import com.hyrrapp.modules.support.incident.impact.service.impl.CrossDepartmentResponseServiceImpl;
import com.hyrrapp.modules.support.incident.impact.service.impl.CustomerImpactAssessmentServiceImpl;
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
public class CustomerImpactCrossDeptResponseTest {

    @Mock
    private MajorIncidentRepository incidentRepository;

    @Mock
    private IncidentImpactAssessmentRepository assessmentRepository;

    @Mock
    private IncidentImpactDimensionRepository dimensionRepository;

    @Mock
    private IncidentAffectedCompanyRepository affectedCompanyRepository;

    @Mock
    private IncidentImpactEvidenceRepository evidenceRepository;

    @Mock
    private IncidentAssessmentHistoryRepository historyRepository;

    @Mock
    private IncidentDepartmentParticipationRepository participationRepository;

    @Mock
    private IncidentResponseRequestRepository responseRequestRepository;

    @Mock
    private IncidentResponseDependencyRepository dependencyRepository;

    @Mock
    private MajorIncidentTimelineEventRepository timelineEventRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private SupportDepartmentRepository departmentRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private SupportSecurityEvaluator securityEvaluator;
    private CustomerImpactAssessmentServiceImpl assessmentService;
    private CrossDepartmentResponseServiceImpl responseService;

    private UserPrincipal coordinatorPrincipal;
    private UserPrincipal auditorPrincipal;

    private MajorIncidentEntity testIncident;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        assessmentService = new CustomerImpactAssessmentServiceImpl(
                incidentRepository,
                assessmentRepository,
                dimensionRepository,
                affectedCompanyRepository,
                evidenceRepository,
                historyRepository,
                participationRepository,
                responseRequestRepository,
                timelineEventRepository,
                companyRepository,
                securityEvaluator
        );

        responseService = new CrossDepartmentResponseServiceImpl(
                incidentRepository,
                participationRepository,
                responseRequestRepository,
                dependencyRepository,
                timelineEventRepository,
                departmentRepository,
                securityEvaluator
        );

        coordinatorPrincipal = UserPrincipal.builder()
                .id(1L)
                .firstName("Incident")
                .lastName("Coordinator")
                .email("coordinator@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .enabled(true)
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .firstName("Compliance")
                .lastName("Auditor")
                .email("auditor@hyrrapp.com")
                .password("hash")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .enabled(true)
                .build();

        testIncident = MajorIncidentEntity.builder()
                .id(100L)
                .incidentReference("INC-2026-0100")
                .title("Production API Degradation")
                .status("ACTIVE")
                .severity("SEV2")
                .priority("P2_HIGH")
                .version(0L)
                .build();

        when(incidentRepository.findById(100L)).thenReturn(Optional.of(testIncident));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(coordinatorPrincipal, "token", coordinatorPrincipal.getAuthorities())
        );
    }

    @Test
    @DisplayName("AC-03: Create & Retrieve Customer Impact Assessment for Major Incident")
    void testCreateAndRetrieveImpactAssessment() {
        when(assessmentRepository.existsByIncidentId(100L)).thenReturn(false);
        when(assessmentRepository.save(any(IncidentImpactAssessmentEntity.class))).thenAnswer(i -> {
            IncidentImpactAssessmentEntity e = i.getArgument(0);
            e.setId(1L);
            e.setCreatedAt(LocalDateTime.now());
            e.setUpdatedAt(LocalDateTime.now());
            return e;
        });

        CreateImpactAssessmentRequest req = CreateImpactAssessmentRequest.builder()
                .summary("Payment Gateway Timeout affecting corporate invoices")
                .confidenceLevel("MEDIUM")
                .confirmedUserCount(50L)
                .estimatedUserCount(2500L)
                .countEstimationMethod("GATEWAY_TELEMETRY")
                .isUserCountUnknown(false)
                .limitationsNotes("Telemetry available only for edge cluster")
                .build();

        ImpactAssessmentResponse created = assessmentService.createAssessment(100L, req, coordinatorPrincipal);

        assertNotNull(created);
        assertEquals(100L, created.getIncidentId());
        assertEquals("INC-2026-0100", created.getIncidentReference());
        assertEquals("PRELIMINARY", created.getStatus());
        assertEquals(50L, created.getConfirmedUserCount());
        assertEquals(2500L, created.getEstimatedUserCount());
        assertFalse(created.getIsUserCountUnknown());

        // Verify history & timeline integration
        verify(historyRepository, times(1)).save(any(IncidentAssessmentHistoryEntity.class));
        verify(timelineEventRepository, times(1)).save(any(MajorIncidentTimelineEventEntity.class));
    }

    @Test
    @DisplayName("AC-04 & AC-06: Verification & Reassessment with Explicit Uncertainty Flag")
    void testVerifyAndReopenImpactAssessment() {
        IncidentImpactAssessmentEntity assessment = IncidentImpactAssessmentEntity.builder()
                .id(10L)
                .assessmentReference("IMP-2026-0010")
                .incidentId(100L)
                .incidentReference("INC-2026-0100")
                .status("PRELIMINARY")
                .confidenceLevel("MEDIUM")
                .confirmedUserCount(0L)
                .estimatedUserCount(0L)
                .isUserCountUnknown(true)
                .assessmentSummary("Preliminary scope unknown due to upstream network issue")
                .version(1L)
                .build();

        when(assessmentRepository.findByIncidentId(100L)).thenReturn(Optional.of(assessment));
        when(assessmentRepository.save(any(IncidentImpactAssessmentEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Verify assessment
        VerifyImpactAssessmentRequest verifyReq = VerifyImpactAssessmentRequest.builder()
                .confidenceLevel("HIGH")
                .verificationNotes("Corroborated by Redis trace logs")
                .expectedVersion(1L)
                .build();

        ImpactAssessmentResponse verified = assessmentService.verifyAssessment(100L, verifyReq, coordinatorPrincipal);
        assertEquals("VERIFIED", verified.getStatus());
        assertEquals("HIGH", verified.getConfidenceLevel());

        // Reopen assessment
        ReopenImpactAssessmentRequest reopenReq = ReopenImpactAssessmentRequest.builder()
                .reassessmentReason("Secondary cluster failover revealed additional 1000 affected candidates")
                .expectedVersion(1L)
                .build();

        ImpactAssessmentResponse reopened = assessmentService.reopenAssessment(100L, reopenReq, coordinatorPrincipal);
        assertEquals("REQUIRES_REASSESSMENT", reopened.getStatus());
        assertEquals("Secondary cluster failover revealed additional 1000 affected candidates", reopened.getReassessmentReason());
    }

    @Test
    @DisplayName("AC-05: Add and Remove Impact Dimensions (Platform, Customer Segment, Business Function)")
    void testImpactDimensionsLifecycle() {
        IncidentImpactAssessmentEntity assessment = IncidentImpactAssessmentEntity.builder()
                .id(20L)
                .incidentId(100L)
                .status("PRELIMINARY")
                .build();
        when(assessmentRepository.findByIncidentId(100L)).thenReturn(Optional.of(assessment));

        when(dimensionRepository.save(any(IncidentImpactDimensionEntity.class))).thenAnswer(i -> {
            IncidentImpactDimensionEntity d = i.getArgument(0);
            d.setId(500L);
            d.setCreatedAt(LocalDateTime.now());
            return d;
        });

        AddImpactDimensionRequest dimReq = AddImpactDimensionRequest.builder()
                .dimensionType("PLATFORM_CAPABILITY")
                .scopeName("ATS Resume Processing")
                .impactLevel("CONFIRMED")
                .severityImpact("HIGH")
                .description("Worker queue thread starvation")
                .build();

        ImpactDimensionResponse dimResp = assessmentService.addDimension(100L, dimReq, coordinatorPrincipal);
        assertNotNull(dimResp);
        assertEquals("PLATFORM_CAPABILITY", dimResp.getDimensionType());
        assertEquals("CONFIRMED", dimResp.getImpactLevel());

        // Remove dimension
        IncidentImpactDimensionEntity savedDim = IncidentImpactDimensionEntity.builder()
                .id(500L)
                .assessmentId(20L)
                .dimensionType("PLATFORM_CAPABILITY")
                .scopeName("ATS Resume Processing")
                .build();
        when(dimensionRepository.findById(500L)).thenReturn(Optional.of(savedDim));

        assessmentService.removeDimension(100L, 500L, coordinatorPrincipal);
        verify(dimensionRepository, times(1)).delete(savedDim);
    }

    @Test
    @DisplayName("AC-07: Associate Affected Company and Remove with Mandatory Reason")
    void testAssociateAndRemoveAffectedCompany() {
        IncidentImpactAssessmentEntity assessment = IncidentImpactAssessmentEntity.builder()
                .id(30L)
                .incidentId(100L)
                .incidentReference("INC-2026-0100")
                .status("PRELIMINARY")
                .build();
        when(assessmentRepository.findByIncidentId(100L)).thenReturn(Optional.of(assessment));

        Company company = Company.builder()
                .id(99L)
                .name("Stark Industries")
                .domain("stark.com")
                .build();
        when(companyRepository.findById(99L)).thenReturn(Optional.of(company));
        when(affectedCompanyRepository.findByAssessmentIdAndCompanyIdAndIsRemovedFalse(30L, 99L)).thenReturn(Optional.empty());

        when(affectedCompanyRepository.save(any(IncidentAffectedCompanyEntity.class))).thenAnswer(i -> {
            IncidentAffectedCompanyEntity c = i.getArgument(0);
            c.setId(777L);
            c.setCreatedAt(LocalDateTime.now());
            c.setUpdatedAt(LocalDateTime.now());
            return c;
        });

        AssociateAffectedCompanyRequest assocReq = AssociateAffectedCompanyRequest.builder()
                .companyId(99L)
                .associationStatus("PROVISIONAL")
                .inclusionBasis("Detected 42 webhook timeouts in candidate ATS push")
                .assessmentSource("INTERNAL_TELEMETRY")
                .build();

        AffectedCompanyResponse assocResp = assessmentService.associateCompany(100L, assocReq, coordinatorPrincipal);
        assertNotNull(assocResp);
        assertEquals("Stark Industries", assocResp.getCompanyName());
        assertEquals("PROVISIONAL", assocResp.getAssociationStatus());

        // Remove company with mandatory reason
        IncidentAffectedCompanyEntity savedAssoc = IncidentAffectedCompanyEntity.builder()
                .id(777L)
                .assessmentId(30L)
                .companyId(99L)
                .companyName("Stark Industries")
                .isRemoved(false)
                .build();
        when(affectedCompanyRepository.findById(777L)).thenReturn(Optional.of(savedAssoc));

        RemoveAffectedCompanyRequest removeReq = RemoveAffectedCompanyRequest.builder()
                .removalReason("Telemetry verified that webhooks retried successfully and delivered without data loss")
                .build();

        assessmentService.removeCompany(100L, 777L, removeReq, coordinatorPrincipal);
        assertTrue(savedAssoc.getIsRemoved());
        assertEquals("Telemetry verified that webhooks retried successfully and delivered without data loss", savedAssoc.getRemovalReason());
        assertNotNull(savedAssoc.getRemovedAt());
    }

    @Test
    @DisplayName("AC-10 & AC-11: Department Participation Request & Lifecycle")
    void testDepartmentParticipationLifecycle() {
        when(participationRepository.findByIncidentIdAndDepartmentName(100L, "Technical Operations")).thenReturn(Optional.empty());
        when(participationRepository.save(any(IncidentDepartmentParticipationEntity.class))).thenAnswer(i -> {
            IncidentDepartmentParticipationEntity p = i.getArgument(0);
            p.setId(40L);
            p.setRequestedAt(LocalDateTime.now());
            return p;
        });

        RequestDepartmentParticipationRequest req = RequestDepartmentParticipationRequest.builder()
                .departmentName("Technical Operations")
                .assignedResponsibilities("Perform thread dump analysis on API Gateway clusters")
                .coordinatorEmail("specialist.tech@hyrrapp.com")
                .requestedContribution("Provide diagnostic logs within 45 minutes")
                .build();

        DepartmentParticipationResponse partResp = responseService.requestParticipation(100L, req, coordinatorPrincipal);
        assertNotNull(partResp);
        assertEquals("Technical Operations", partResp.getDepartmentName());
        assertEquals("REQUESTED", partResp.getStatus());

        // Update status to ACKNOWLEDGED
        IncidentDepartmentParticipationEntity savedEntity = IncidentDepartmentParticipationEntity.builder()
                .id(40L)
                .incidentId(100L)
                .departmentName("Technical Operations")
                .status("REQUESTED")
                .build();
        when(participationRepository.findById(40L)).thenReturn(Optional.of(savedEntity));

        UpdateDepartmentParticipationRequest updateReq = UpdateDepartmentParticipationRequest.builder()
                .status("ACKNOWLEDGED")
                .coordinatorName("Alex Chen")
                .build();

        DepartmentParticipationResponse updatedResp = responseService.updateParticipationStatus(100L, 40L, updateReq, coordinatorPrincipal);
        assertEquals("ACKNOWLEDGED", updatedResp.getStatus());
        assertEquals("Alex Chen", updatedResp.getCoordinatorName());
        assertNotNull(savedEntity.getAcknowledgedAt());
    }

    @Test
    @DisplayName("AC-12: Response Request Lifecycle (Create, Assign, Block, and Submit)")
    void testResponseRequestLifecycle() {
        when(responseRequestRepository.save(any(IncidentResponseRequestEntity.class))).thenAnswer(i -> {
            IncidentResponseRequestEntity r = i.getArgument(0);
            r.setId(55L);
            r.setVersion(0L);
            return r;
        });

        CreateResponseRequestDto createReq = CreateResponseRequestDto.builder()
                .departmentName("Billing Operations")
                .title("Audit Failed Invoices")
                .description("Identify duplicate card authorizations during gateway outage")
                .priority("P1_CRITICAL")
                .build();

        IncidentResponseRequestResponse reqResp = responseService.createResponseRequest(100L, createReq, coordinatorPrincipal);
        assertNotNull(reqResp);
        assertEquals("PENDING", reqResp.getStatus());
        assertEquals("P1_CRITICAL", reqResp.getPriority());

        // Assign responder
        IncidentResponseRequestEntity entity = IncidentResponseRequestEntity.builder()
                .id(55L)
                .incidentId(100L)
                .incidentReference("INC-2026-0100")
                .requestReference("REQ-2026-0055")
                .status("PENDING")
                .priority("P1_CRITICAL")
                .version(0L)
                .build();
        when(responseRequestRepository.findById(55L)).thenReturn(Optional.of(entity));

        AssignResponseRequestDto assignDto = AssignResponseRequestDto.builder()
                .assignedToId("spec-101")
                .assignedToName("Sarah Jenkins")
                .assignedToEmail("sarah@hyrrapp.com")
                .build();

        IncidentResponseRequestResponse assigned = responseService.assignResponseRequest(100L, 55L, assignDto, coordinatorPrincipal);
        assertEquals("ACKNOWLEDGED", assigned.getStatus());
        assertEquals("Sarah Jenkins", assigned.getAssignedToName());

        // Record blocker
        RecordRequestBlockerDto blockerDto = RecordRequestBlockerDto.builder()
                .blockerReason("Waiting for payment gateway audit logs export from stripe portal")
                .build();

        IncidentResponseRequestResponse blocked = responseService.recordBlocker(100L, 55L, blockerDto, coordinatorPrincipal);
        assertEquals("BLOCKED", blocked.getStatus());
        assertEquals("Waiting for payment gateway audit logs export from stripe portal", blocked.getBlockerReason());

        // Submit response and complete
        SubmitResponseRequestDto submitDto = SubmitResponseRequestDto.builder()
                .responseSummary("Audit complete: 0 duplicate charges detected. All failed transactions were safely rolled back.")
                .markCompleted(true)
                .build();

        IncidentResponseRequestResponse completed = responseService.submitResponse(100L, 55L, submitDto, coordinatorPrincipal);
        assertEquals("COMPLETED", completed.getStatus());
        assertNotNull(entity.getCompletedAt());
    }

    @Test
    @DisplayName("AC-13: Response Request Dependencies with DAG Cycle Detection")
    void testResponseDependencyCycleDetection() {
        IncidentResponseRequestEntity req1 = IncidentResponseRequestEntity.builder()
                .id(101L)
                .incidentId(100L)
                .requestReference("REQ-2026-0101")
                .build();
        IncidentResponseRequestEntity req2 = IncidentResponseRequestEntity.builder()
                .id(102L)
                .incidentId(100L)
                .requestReference("REQ-2026-0102")
                .build();
        IncidentResponseRequestEntity req3 = IncidentResponseRequestEntity.builder()
                .id(103L)
                .incidentId(100L)
                .requestReference("REQ-2026-0103")
                .build();

        when(responseRequestRepository.findById(101L)).thenReturn(Optional.of(req1));
        when(responseRequestRepository.findById(102L)).thenReturn(Optional.of(req2));
        when(responseRequestRepository.findById(103L)).thenReturn(Optional.of(req3));

        // Self-dependency must fail
        assertThrows(IllegalArgumentException.class, () ->
                responseService.addDependency(100L, new AddResponseDependencyRequest(101L, 101L), coordinatorPrincipal));

        // Setup: 102 depends on 101 (101 must complete before 102)
        when(dependencyRepository.findByRequestId(102L)).thenReturn(List.of(
                IncidentResponseDependencyEntity.builder().requestId(102L).dependsOnRequestId(101L).build()
        ));

        // Setup: 103 depends on 102 (102 must complete before 103)
        when(dependencyRepository.findByRequestId(103L)).thenReturn(List.of(
                IncidentResponseDependencyEntity.builder().requestId(103L).dependsOnRequestId(102L).build()
        ));

        // Attempting to make 101 depend on 103 would create cycle: 101 -> 103 -> 102 -> 101!
        // Should throw IllegalStateException: Circular dependency detected
        assertThrows(IllegalStateException.class, () ->
                responseService.addDependency(100L, new AddResponseDependencyRequest(101L, 103L), coordinatorPrincipal));
    }

    @Test
    @DisplayName("AC-14: Incident Coordination Summary aggregates live metrics accurately")
    void testCoordinationSummary() {
        when(participationRepository.findByIncidentIdOrderByRequestedAtAsc(100L)).thenReturn(List.of(
                IncidentDepartmentParticipationEntity.builder().status("REQUESTED").build(),
                IncidentDepartmentParticipationEntity.builder().status("IN_PROGRESS").build()
        ));
        when(responseRequestRepository.countActiveByIncidentId(100L)).thenReturn(3L);
        when(responseRequestRepository.countBlockedByIncidentId(100L)).thenReturn(1L);
        when(responseRequestRepository.countOverdueByIncidentId(eq(100L), any(LocalDateTime.class))).thenReturn(0L);
        when(responseRequestRepository.countByIncidentIdAndStatus(100L, "COMPLETED")).thenReturn(2L);
        when(responseRequestRepository.countByIncidentId(100L)).thenReturn(6L);

        IncidentCoordinationSummaryResponse summary = responseService.getCoordinationSummary(100L, coordinatorPrincipal);
        assertNotNull(summary);
        assertEquals(2L, summary.getTotalParticipatingDepartments());
        assertEquals(1L, summary.getUnacknowledgedDepartmentRequests());
        assertEquals(3L, summary.getActiveResponseRequests());
        assertEquals(1L, summary.getBlockedResponseRequests());
        assertEquals(2L, summary.getCompletedResponseRequests());
        assertEquals(6L, summary.getTotalResponseRequests());
    }

    @Test
    @DisplayName("AC-16: Auditor Zero-Mutation Guard blocks all mutations for ROLE_SUPPORT_AUDITOR")
    void testAuditorZeroMutationGuard() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(auditorPrincipal, "token", auditorPrincipal.getAuthorities())
        );

        assertFalse(securityEvaluator.canCreateImpactAssessment(100L));
        assertFalse(securityEvaluator.canUpdateImpactAssessment(100L));
        assertFalse(securityEvaluator.canVerifyImpactAssessment(100L));
        assertFalse(securityEvaluator.canReopenImpactAssessment(100L));
        assertFalse(securityEvaluator.canAssociateAffectedCompany(100L));
        assertFalse(securityEvaluator.canAttachImpactEvidence(100L));
        assertFalse(securityEvaluator.canRequestDepartmentParticipation(100L));
        assertFalse(securityEvaluator.canManageResponseRequests(100L));

        // Read is allowed for auditor
        assertTrue(securityEvaluator.canViewImpactAssessment(100L));

        // Service operations throw AccessDeniedException
        assertThrows(AccessDeniedException.class, () ->
                assessmentService.createAssessment(100L, new CreateImpactAssessmentRequest(), auditorPrincipal));

        assertThrows(AccessDeniedException.class, () ->
                responseService.requestParticipation(100L, new RequestDepartmentParticipationRequest(), auditorPrincipal));
    }
}

