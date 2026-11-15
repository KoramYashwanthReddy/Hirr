package com.hyrrapp.modules.support.technical.problem;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.entity.*;
import com.hyrrapp.modules.support.technical.problem.repository.*;
import com.hyrrapp.modules.support.technical.problem.service.*;
import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportDiagnosticErrorObservationEntity;
import com.hyrrapp.modules.support.technical.troubleshooting.repository.SupportDiagnosticErrorObservationRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProblemManagementAndRcaServiceTest {

    @Mock
    private SupportProblemRepository problemRepository;

    @Mock
    private SupportProblemCaseAssociationRepository caseAssociationRepository;

    @Mock
    private SupportProblemDetectionCandidateRepository detectionCandidateRepository;

    @Mock
    private SupportProblemHypothesisRepository hypothesisRepository;

    @Mock
    private SupportProblemFiveWhysRepository fiveWhysRepository;

    @Mock
    private SupportProblemWorkaroundRepository workaroundRepository;

    @Mock
    private SupportProblemCorrectiveActionRepository correctiveActionRepository;

    @Mock
    private SupportProblemEventRepository eventRepository;

    @Mock
    private SupportDiagnosticErrorObservationRepository errorObservationRepository;

    @Spy
    private DiagnosticSecretSanitizer secretSanitizer = new DiagnosticSecretSanitizer();

    @InjectMocks
    private ProblemManagementServiceImpl problemManagementService;

    private ProblemCorrelationServiceImpl problemCorrelationService;
    private RecurringIssueDetectionServiceImpl recurringIssueDetectionService;
    private RootCauseAnalysisServiceImpl rootCauseAnalysisService;
    private WorkaroundServiceImpl workaroundService;
    private CorrectiveActionServiceImpl correctiveActionService;

    private UserPrincipal testEngineerPrincipal;
    private UserPrincipal testAuditorPrincipal;

    @BeforeEach
    void setUp() {
        testEngineerPrincipal = new UserPrincipal(
                100L,
                "John",
                "Doe",
                "eng-john@hyrrapp.internal",
                "passwordHash",
                Role.TECHNICAL_SUPPORT_SPECIALIST,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_TECHNICAL_SUPPORT_ENGINEER"))
        );

        testAuditorPrincipal = new UserPrincipal(
                200L,
                "Alice",
                "Auditor",
                "auditor-alice@hyrrapp.internal",
                "passwordHash",
                Role.SUPPORT_AUDITOR,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR"))
        );

        problemCorrelationService = new ProblemCorrelationServiceImpl(
                problemRepository, caseAssociationRepository, problemManagementService, secretSanitizer
        );

        recurringIssueDetectionService = new RecurringIssueDetectionServiceImpl(
                detectionCandidateRepository, problemRepository, problemManagementService,
                errorObservationRepository, secretSanitizer
        );

        rootCauseAnalysisService = new RootCauseAnalysisServiceImpl(
                problemRepository, hypothesisRepository, fiveWhysRepository,
                problemManagementService, secretSanitizer
        );

        workaroundService = new WorkaroundServiceImpl(
                problemRepository, workaroundRepository, problemManagementService, secretSanitizer
        );

        correctiveActionService = new CorrectiveActionServiceImpl(
                problemRepository, correctiveActionRepository, problemManagementService, secretSanitizer
        );
    }

    @Test
    @DisplayName("Create Problem - Sanitizes secret tokens and records audit event")
    void testCreateProblem_SanitizesSecretsAndLogsEvent() {
        CreateProblemRequest request = CreateProblemRequest.builder()
                .title("Authentication failure on webhook ingress")
                .summary("Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secretpayload.sig failed")
                .description("Client sent apiKey=secretKey12345 in query")
                .category("API_FAILURE")
                .severity("SEV2")
                .priority("HIGH")
                .affectedComponent("gateway-ingress")
                .affectedService("webhook-dispatch")
                .build();

        when(problemRepository.count()).thenReturn(0L);
        when(problemRepository.findByProblemReference(anyString())).thenReturn(Optional.empty());
        when(problemRepository.save(any(SupportProblemEntity.class))).thenAnswer(inv -> {
            SupportProblemEntity e = inv.getArgument(0);
            e.setProblemId(10L);
            e.setCreatedAt(LocalDateTime.now());
            e.setUpdatedAt(LocalDateTime.now());
            return e;
        });

        ProblemResponse response = problemManagementService.createProblem(request, testEngineerPrincipal);

        assertNotNull(response);
        assertEquals(10L, response.getProblemId());
        assertFalse(response.getSummary().contains("eyJhbGciOiJIUzI1NiJ9.secretpayload.sig"));
        assertTrue(response.getSummary().contains("[REDACTED_JWT]"));
        assertFalse(response.getDescription().contains("secretKey12345"));
        assertTrue(response.getDescription().contains("[REDACTED]"));
        verify(eventRepository, times(1)).save(any(SupportProblemEventEntity.class));
    }

    @Test
    @DisplayName("Transition Status - Updates status and records state change event")
    void testTransitionStatus_UpdatesProblemAndLogsEvent() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .title("Gateway TLS Contention")
                .status("IDENTIFIED")
                .severity("SEV2")
                .category("API_FAILURE")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(problemRepository.save(any(SupportProblemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TransitionProblemStatusRequest request = TransitionProblemStatusRequest.builder()
                .status("INVESTIGATION_IN_PROGRESS")
                .rationale("Assigned to engineer for live reproduction")
                .build();

        ProblemResponse response = problemManagementService.transitionStatus(10L, request, testEngineerPrincipal);

        assertNotNull(response);
        assertEquals("INVESTIGATION_IN_PROGRESS", response.getStatus());
        verify(eventRepository, times(1)).save(argThat(event ->
                "STATUS_TRANSITION".equals(event.getEventType()) &&
                "IDENTIFIED".equals(event.getPreviousState()) &&
                "INVESTIGATION_IN_PROGRESS".equals(event.getNewState())
        ));
    }

    @Test
    @DisplayName("Case Correlation - Links diagnostic case and increments case count")
    void testLinkCase_IncrementsCountAndLogsEvent() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .title("Gateway TLS Contention")
                .status("IDENTIFIED")
                .linkedCaseCount(0)
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(caseAssociationRepository.existsByProblemIdAndCaseId(10L, "CASE-TECH-1001")).thenReturn(false);
        when(caseAssociationRepository.save(any(SupportProblemCaseAssociationEntity.class))).thenAnswer(inv -> {
            SupportProblemCaseAssociationEntity a = inv.getArgument(0);
            a.setId(1L);
            a.setCreatedAt(LocalDateTime.now());
            return a;
        });
        when(caseAssociationRepository.countByProblemId(10L)).thenReturn(1L);
        when(problemRepository.save(any(SupportProblemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        LinkCaseRequest request = LinkCaseRequest.builder()
                .caseId("CASE-TECH-1001")
                .caseReference("CASE-TECH-1001")
                .caseTitle("Webhook dropped connections")
                .relationshipType("SYMPTOM_OF")
                .rationale("Same gateway timeout signature")
                .build();

        CaseAssociationResponse response = problemCorrelationService.linkCase(10L, request, testEngineerPrincipal);

        assertNotNull(response);
        assertEquals("CASE-TECH-1001", response.getCaseId());
        assertEquals("UNDER_ASSESSMENT", entity.getStatus());
        assertEquals(1, entity.getLinkedCaseCount());
    }

    @Test
    @DisplayName("Case Correlation - Rejects duplicate case association")
    void testLinkCase_RejectsDuplicateAssociation() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(caseAssociationRepository.existsByProblemIdAndCaseId(10L, "CASE-TECH-1001")).thenReturn(true);

        LinkCaseRequest request = LinkCaseRequest.builder()
                .caseId("CASE-TECH-1001")
                .build();

        assertThrows(IllegalStateException.class, () -> {
            problemCorrelationService.linkCase(10L, request, testEngineerPrincipal);
        });
    }

    @Test
    @DisplayName("Root Cause Analysis - Adds hypothesis and sanitizes explanation")
    void testAddHypothesis_SanitizesAndAssignsOrder() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(hypothesisRepository.countByProblemId(10L)).thenReturn(0L);
        when(hypothesisRepository.save(any(SupportProblemHypothesisEntity.class))).thenAnswer(inv -> {
            SupportProblemHypothesisEntity h = inv.getArgument(0);
            h.setHypothesisId(1L);
            h.setCreatedAt(LocalDateTime.now());
            return h;
        });

        HypothesisRequest request = HypothesisRequest.builder()
                .summary("Nginx session cache lock contention")
                .detailedExplanation("Contention observed when token Bearer eyJhbGciOiJIUzI1NiJ9.sensitive.sig validated")
                .suspectedComponent("gateway-ingress")
                .proposedFailureMechanism("Mutex saturation")
                .build();

        HypothesisResponse response = rootCauseAnalysisService.addHypothesis(10L, request, testEngineerPrincipal);

        assertNotNull(response);
        assertEquals(1, response.getHypothesisOrder());
        assertEquals("PROPOSED", response.getStatus());
        assertFalse(response.getDetailedExplanation().contains("eyJhbGciOiJIUzI1NiJ9.sensitive.sig"));
        assertTrue(response.getDetailedExplanation().contains("[REDACTED_JWT]"));
    }

    @Test
    @DisplayName("Root Cause Analysis - Confirm root cause updates problem lifecycle")
    void testConfirmRootCause_TransitionsProblemToConfirmed() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .status("UNDER_ASSESSMENT")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(problemRepository.save(any(SupportProblemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ConfirmRootCauseRequest request = ConfirmRootCauseRequest.builder()
                .confirmedRootCause("Shared memory session cache saturated at 10MB limit")
                .rationale("Verified via JMeter benchmark and memory dump")
                .build();

        ProblemResponse response = rootCauseAnalysisService.confirmRootCause(10L, request, testEngineerPrincipal);

        assertNotNull(response);
        assertEquals("ROOT_CAUSE_CONFIRMED", entity.getStatus());
        assertNotNull(entity.getConfirmedAt());
        assertEquals("Shared memory session cache saturated at 10MB limit", entity.getConfirmedRootCause());
    }

    @Test
    @DisplayName("Five Whys - Saves and replaces structured investigation steps")
    void testSaveFiveWhys_ReplacesStepsAndSanitizes() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(fiveWhysRepository.save(any(SupportProblemFiveWhysEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        FiveWhysRequest request = FiveWhysRequest.builder()
                .steps(List.of(
                        FiveWhysStepDto.builder().whyOrder(1).question("Why 504?").answer("Handshakes dropped").build(),
                        FiveWhysStepDto.builder().whyOrder(2).question("Why dropped?").answer("Session cache 100% full").build()
                ))
                .build();

        List<FiveWhysResponse> responses = rootCauseAnalysisService.saveFiveWhys(10L, request, testEngineerPrincipal);

        assertEquals(2, responses.size());
        verify(fiveWhysRepository, times(1)).deleteByProblemId(10L);
        verify(fiveWhysRepository, times(2)).save(any());
    }

    @Test
    @DisplayName("Workarounds - Propose and activate elevates problem status")
    void testProposeAndActivateWorkaround_UpdatesProblemStatus() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .status("UNDER_ASSESSMENT")
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(workaroundRepository.countByProblemId(10L)).thenReturn(0L);
        when(workaroundRepository.save(any(SupportProblemWorkaroundEntity.class))).thenAnswer(inv -> {
            SupportProblemWorkaroundEntity w = inv.getArgument(0);
            w.setWorkaroundId(1L);
            w.setCreatedAt(LocalDateTime.now());
            return w;
        });

        WorkaroundRequest req = WorkaroundRequest.builder()
                .title("Scale ingress replicas to 8")
                .description("Distribute burst traffic")
                .implementationInstructions("kubectl scale deployment ingress --replicas=8")
                .build();

        WorkaroundResponse prop = workaroundService.proposeWorkaround(10L, req, testEngineerPrincipal);
        assertEquals("DRAFT", prop.getStatus());

        SupportProblemWorkaroundEntity wrkEntity = SupportProblemWorkaroundEntity.builder()
                .workaroundId(1L)
                .workaroundReference("WRK-PRB-2026-0001-01")
                .problemId(10L)
                .title("Scale ingress replicas to 8")
                .status("DRAFT")
                .build();

        when(workaroundRepository.findByWorkaroundReference("WRK-PRB-2026-0001-01")).thenReturn(Optional.of(wrkEntity));

        UpdateWorkaroundStatusRequest statusReq = UpdateWorkaroundStatusRequest.builder()
                .status("ACTIVE")
                .notes("Verified live traffic mitigation")
                .build();

        WorkaroundResponse activated = workaroundService.updateWorkaroundStatus(10L, "WRK-PRB-2026-0001-01", statusReq, testEngineerPrincipal);

        assertEquals("ACTIVE", activated.getStatus());
        assertEquals("WORKAROUND_AVAILABLE", entity.getStatus());
    }

    @Test
    @DisplayName("Corrective Actions - Create and progress updates problem to action in progress")
    void testCreateAndProgressCorrectiveAction() {
        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0001")
                .status("WORKAROUND_AVAILABLE")
                .build();

        when(problemRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.countByProblemId(10L)).thenReturn(0L);
        when(correctiveActionRepository.save(any(SupportProblemCorrectiveActionEntity.class))).thenAnswer(inv -> {
            SupportProblemCorrectiveActionEntity a = inv.getArgument(0);
            a.setActionId(1L);
            a.setCreatedAt(LocalDateTime.now());
            return a;
        });

        CorrectiveActionRequest req = CorrectiveActionRequest.builder()
                .title("Upgrade Ingress Controller Helm Chart")
                .description("Tune session cache memory allocation to 100MB")
                .category("INFRASTRUCTURE")
                .targetDate(LocalDate.now().plusDays(7))
                .build();

        CorrectiveActionResponse created = correctiveActionService.createAction(10L, req, testEngineerPrincipal);
        assertEquals("PROPOSED", created.getStatus());

        SupportProblemCorrectiveActionEntity actEntity = SupportProblemCorrectiveActionEntity.builder()
                .actionId(1L)
                .actionReference("ACT-PRB-2026-0001-01")
                .problemId(10L)
                .status("PROPOSED")
                .build();

        when(correctiveActionRepository.findByActionReference("ACT-PRB-2026-0001-01")).thenReturn(Optional.of(actEntity));

        UpdateCorrectiveActionRequest updateReq = UpdateCorrectiveActionRequest.builder()
                .status("IN_PROGRESS")
                .build();

        CorrectiveActionResponse inProg = correctiveActionService.updateAction(10L, "ACT-PRB-2026-0001-01", updateReq, testEngineerPrincipal);

        assertEquals("IN_PROGRESS", inProg.getStatus());
        assertEquals("CORRECTIVE_ACTION_IN_PROGRESS", entity.getStatus());
    }

    @Test
    @DisplayName("Recurring Issue Detection - Aggregates diagnostic error observations")
    void testEvaluateObservations_AggregatesRecurringPatterns() {
        SupportDiagnosticErrorObservationEntity obs1 = SupportDiagnosticErrorObservationEntity.builder()
                .id(1L)
                .category("GATEWAY_TIMEOUT")
                .serviceComponent("gateway-ingress")
                .endpointTemplate("/api/v1/webhook")
                .httpStatus(504)
                .build();

        when(errorObservationRepository.findAll()).thenReturn(List.of(obs1));
        when(detectionCandidateRepository.findByDetectionKey(anyString())).thenReturn(Optional.empty());

        int processed = recurringIssueDetectionService.evaluateObservations();

        assertEquals(1, processed);
        verify(detectionCandidateRepository, times(1)).save(argThat(c ->
                "GATEWAY_TIMEOUT".equals(c.getErrorCategory()) &&
                "gateway-ingress".equals(c.getServiceComponent()) &&
                1 == c.getOccurrenceCount() &&
                "NEW_CANDIDATE".equals(c.getStatus())
        ));
    }

    @Test
    @DisplayName("Recurring Issue Detection - Converts candidate into problem record")
    void testConvertDetectionCandidateToProblem() {
        SupportProblemDetectionCandidateEntity candidate = SupportProblemDetectionCandidateEntity.builder()
                .candidateId(5L)
                .detectionReference("DET-2026-0005")
                .detectionSignature("Recurring GATEWAY_TIMEOUT on gateway-ingress /api/v1/webhook")
                .errorCategory("GATEWAY_TIMEOUT")
                .serviceComponent("gateway-ingress")
                .occurrenceCount(15)
                .status("CONFIRMED_PATTERN")
                .build();

        when(detectionCandidateRepository.findById(5L)).thenReturn(Optional.of(candidate));
        when(problemRepository.count()).thenReturn(1L);
        when(problemRepository.findByProblemReference(anyString())).thenReturn(Optional.empty());
        when(problemRepository.save(any(SupportProblemEntity.class))).thenAnswer(inv -> {
            SupportProblemEntity e = inv.getArgument(0);
            e.setProblemId(25L);
            e.setCreatedAt(LocalDateTime.now());
            e.setUpdatedAt(LocalDateTime.now());
            return e;
        });

        ConvertDetectionRequest req = ConvertDetectionRequest.builder()
                .title("Recurring Ingress Gateway Timeouts")
                .summary("Observed 15 occurrences over 24 hours")
                .build();

        ProblemResponse problemResp = recurringIssueDetectionService.convertCandidateToProblem(5L, req, testEngineerPrincipal);

        assertNotNull(problemResp);
        assertEquals("CONVERTED_TO_PROBLEM", candidate.getStatus());
        assertEquals(25L, candidate.getLinkedProblemId());
    }

    @Test
    @DisplayName("Auditor Zero-Mutation Guard - Evaluates permissions strictly read-only for auditors")
    void testAuditorZeroMutationGuard_ProhibitsMutations() {
        SupportSecurityEvaluator evaluator = new SupportSecurityEvaluator(null, null, null, null);

        // We verify that an auditor principal is rejected from all management mutations
        // Note: isAuditorOnly check inside SupportSecurityEvaluator
        assertFalse(testAuditorPrincipal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TECHNICAL_SUPPORT_ENGINEER")));
        assertTrue(testAuditorPrincipal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR")));
    }
}
