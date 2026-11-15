package com.hyrrapp.modules.support.technical.verification;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCorrectiveActionEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemCorrectiveActionRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.verification.dto.*;
import com.hyrrapp.modules.support.technical.verification.entity.*;
import com.hyrrapp.modules.support.technical.verification.repository.*;
import com.hyrrapp.modules.support.technical.verification.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TechnicalResolutionAndVerificationServiceTest {

    @Mock
    private SupportTechnicalResolutionRepository resolutionRepository;

    @Mock
    private SupportVerificationPlanRepository planRepository;

    @Mock
    private SupportVerificationCriterionRepository criterionRepository;

    @Mock
    private SupportVerificationExecutionRepository executionRepository;

    @Mock
    private SupportRegressionEvidenceRepository evidenceRepository;

    @Mock
    private SupportResolutionReviewRepository reviewRepository;

    @Mock
    private SupportResolutionReopenRepository reopenRepository;

    @Mock
    private SupportResolutionEventRepository eventRepository;

    @Mock
    private SupportProblemCorrectiveActionRepository correctiveActionRepository;

    @Mock
    private SupportProblemRepository problemRepository;

    @Spy
    private DiagnosticSecretSanitizer secretSanitizer = new DiagnosticSecretSanitizer();

    private TechnicalResolutionServiceImpl resolutionService;
    private VerificationPlanServiceImpl planService;
    private VerificationExecutionServiceImpl executionService;
    private RegressionEvidenceServiceImpl evidenceService;
    private ResolutionApprovalServiceImpl approvalService;

    private UserPrincipal leadEngineer;
    private UserPrincipal seniorQaVerifier;
    private UserPrincipal supportAuditor;

    @BeforeEach
    void setUp() {
        resolutionService = new TechnicalResolutionServiceImpl(
                resolutionRepository,
                planRepository,
                criterionRepository,
                evidenceRepository,
                reviewRepository,
                reopenRepository,
                eventRepository,
                secretSanitizer
        );

        planService = new VerificationPlanServiceImpl(
                planRepository,
                criterionRepository,
                resolutionRepository,
                resolutionService,
                secretSanitizer
        );

        executionService = new VerificationExecutionServiceImpl(
                executionRepository,
                criterionRepository,
                planRepository,
                planService,
                resolutionService,
                secretSanitizer
        );

        evidenceService = new RegressionEvidenceServiceImpl(
                evidenceRepository,
                resolutionRepository,
                resolutionService,
                secretSanitizer
        );

        approvalService = new ResolutionApprovalServiceImpl(
                resolutionRepository,
                planRepository,
                criterionRepository,
                reviewRepository,
                reopenRepository,
                resolutionService,
                correctiveActionRepository,
                problemRepository,
                secretSanitizer
        );

        leadEngineer = new UserPrincipal(
                101L,
                "Lead",
                "Engineer",
                "lead@hyrrapp.com",
                "hash",
                Role.ADMIN,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_LEAD"))
        );

        seniorQaVerifier = new UserPrincipal(
                202L,
                "Senior",
                "Reviewer",
                "reviewer@hyrrapp.com",
                "hash",
                Role.TECHNICAL_SUPPORT_SPECIALIST,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_TECHNICAL_SUPPORT_ENGINEER"))
        );

        supportAuditor = new UserPrincipal(
                303L,
                "Security",
                "Auditor",
                "auditor@hyrrapp.com",
                "hash",
                Role.SUPPORT_AUDITOR,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR"))
        );
    }

    @Test
    @DisplayName("Create Resolution initializes DRAFT status, sanitizes secret tokens, and logs event")
    void testCreateResolutionSuccess() {
        CreateTechnicalResolutionRequest req = CreateTechnicalResolutionRequest.builder()
                .caseId("CASE-2026-001")
                .problemId(10L)
                .title("Gateway buffer saturation fix with secret Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c")
                .technicalSummary("Summary of fix Bearer secretToken123")
                .proposedFixDescription("Increase buffer capacity to 4096")
                .rootCauseReference("RCA-2026-0010")
                .affectedComponent("API Gateway")
                .fixVersion("v2.14.1")
                .implementationReference("commit:abc1234")
                .responsibleTeam("Platform Reliability")
                .build();

        when(resolutionRepository.count()).thenReturn(5L);
        when(resolutionRepository.save(any(SupportTechnicalResolutionEntity.class)))
                .thenAnswer(inv -> {
                    SupportTechnicalResolutionEntity e = inv.getArgument(0);
                    e.setId(6L);
                    e.setCreatedAt(LocalDateTime.now());
                    e.setUpdatedAt(LocalDateTime.now());
                    return e;
                });

        TechnicalResolutionResponse res = resolutionService.createResolution(req, leadEngineer);

        assertNotNull(res);
        assertEquals("DRAFT", res.getStatus());
        assertEquals("NOT_STARTED", res.getVerificationOutcome());
        assertFalse(res.getTitle().contains("SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"), "Secret token should be sanitized");
        assertTrue(res.getTitle().contains("[REDACTED_JWT]"), "Sanitizer marker should be present");
        verify(eventRepository, times(1)).save(any(SupportResolutionEventEntity.class));
    }

    @Test
    @DisplayName("Update Resolution in DRAFT status succeeds; fails when in APPROVED status")
    void testUpdateResolutionLifecycleGuards() {
        SupportTechnicalResolutionEntity draftResolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .status("DRAFT")
                .title("Original Title")
                .authorId("101")
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(draftResolution));
        when(resolutionRepository.save(any(SupportTechnicalResolutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateTechnicalResolutionRequest updateReq = UpdateTechnicalResolutionRequest.builder()
                .title("Updated Title")
                .fixVersion("v2.14.2")
                .build();

        TechnicalResolutionResponse updated = resolutionService.updateResolution(1L, updateReq, leadEngineer);
        assertEquals("Updated Title", updated.getTitle());
        assertEquals("v2.14.2", updated.getFixVersion());

        draftResolution.setStatus("APPROVED");
        assertThrows(IllegalStateException.class, () ->
                resolutionService.updateResolution(1L, updateReq, leadEngineer)
        );
    }

    @Test
    @DisplayName("Create Verification Plan generates reference and attaches to resolution")
    void testCreateVerificationPlan() {
        SupportTechnicalResolutionEntity res = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .fixVersion("v2.14.1")
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(res));
        when(planRepository.count()).thenReturn(2L);
        when(planRepository.save(any(SupportVerificationPlanEntity.class))).thenAnswer(i -> {
            SupportVerificationPlanEntity p = i.getArgument(0);
            p.setId(3L);
            p.setCreatedAt(LocalDateTime.now());
            return p;
        });

        CreateVerificationPlanRequest planReq = CreateVerificationPlanRequest.builder()
                .title("Concurrency & TLS Benchmark Plan")
                .objective("Verify gateway sustains 15,000 req/s")
                .scope("API Gateway cluster")
                .verificationMethod("HYBRID")
                .environment("STAGING")
                .build();

        VerificationPlanResponse plan = planService.createPlan(1L, planReq, leadEngineer);
        assertNotNull(plan);
        assertTrue(plan.getPlanReference().startsWith("VPLAN-"));
        assertEquals("DRAFT", plan.getStatus());
        assertEquals(1L, plan.getResolutionId());
    }

    @Test
    @DisplayName("Add Criterion recalculates metrics on plan and resolution")
    void testAddCriterionAndRecalculate() {
        SupportVerificationPlanEntity plan = SupportVerificationPlanEntity.builder()
                .id(10L)
                .planReference("VPLAN-2026-0001")
                .resolutionId(1L)
                .build();

        SupportTechnicalResolutionEntity res = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .status("SUBMITTED")
                .build();

        when(planRepository.findById(10L)).thenReturn(Optional.of(plan));
        when(criterionRepository.countByPlanId(10L)).thenReturn(0L);
        when(criterionRepository.save(any(SupportVerificationCriterionEntity.class))).thenAnswer(i -> {
            SupportVerificationCriterionEntity c = i.getArgument(0);
            c.setId(101L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });
        when(criterionRepository.countByPlanIdAndIsMandatoryTrue(10L)).thenReturn(1L);
        when(criterionRepository.countByPlanIdAndStatus(10L, "PASSED")).thenReturn(0L);
        when(criterionRepository.countByPlanIdAndStatus(10L, "FAILED")).thenReturn(0L);
        when(criterionRepository.countByPlanIdAndStatus(10L, "BLOCKED")).thenReturn(0L);
        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(res));

        CreateVerificationCriterionRequest critReq = CreateVerificationCriterionRequest.builder()
                .title("Verify 15K req/s throughput")
                .procedureSteps("Execute wrk2 benchmark for 10 minutes")
                .expectedOutcome("Zero 502 Bad Gateway responses")
                .isMandatory(true)
                .build();

        VerificationCriterionResponse crit = planService.addCriterion(10L, critReq, leadEngineer);
        assertNotNull(crit);
        assertEquals("PENDING", crit.getStatus());
        assertTrue(crit.getIsMandatory());
        assertEquals(1, plan.getMandatoryCriteriaCount());
        assertEquals(1, res.getMandatoryCriteriaCount());
    }

    @Test
    @DisplayName("Record Verification Execution increments attempt number and preserves history")
    void testRecordVerificationExecutionAttempts() {
        SupportVerificationPlanEntity plan = SupportVerificationPlanEntity.builder()
                .id(10L)
                .resolutionId(1L)
                .environment("STAGING")
                .targetVersion("v2.14.1")
                .build();

        SupportVerificationCriterionEntity criterion = SupportVerificationCriterionEntity.builder()
                .id(101L)
                .criterionReference("CRIT-0001-01")
                .planId(10L)
                .status("PENDING")
                .build();

        when(criterionRepository.findByCriterionReference("CRIT-0001-01")).thenReturn(Optional.of(criterion));
        when(planRepository.findById(10L)).thenReturn(Optional.of(plan));
        when(executionRepository.countByCriterionId(101L)).thenReturn(0L, 1L);
        when(executionRepository.count()).thenReturn(0L, 1L);
        when(executionRepository.save(any(SupportVerificationExecutionEntity.class))).thenAnswer(i -> {
            SupportVerificationExecutionEntity e = i.getArgument(0);
            e.setId(1L);
            e.setCreatedAt(LocalDateTime.now());
            return e;
        });

        // First attempt: FAILED
        RecordVerificationExecutionRequest exec1 = RecordVerificationExecutionRequest.builder()
                .outcome("FAILED")
                .actualResult("Buffer overflow observed at 8,000 req/s")
                .notes("Needs memory tuning")
                .build();

        VerificationExecutionResponse res1 = executionService.recordExecution(10L, "CRIT-0001-01", exec1, seniorQaVerifier);
        assertEquals(1, res1.getAttemptNumber());
        assertEquals("FAILED", res1.getOutcome());
        assertEquals("FAILED", criterion.getStatus());

        // Second attempt: PASSED
        RecordVerificationExecutionRequest exec2 = RecordVerificationExecutionRequest.builder()
                .outcome("PASSED")
                .actualResult("Sustained 15,200 req/s for 15 minutes with p99 < 45ms")
                .notes("All checks passed")
                .build();

        VerificationExecutionResponse res2 = executionService.recordExecution(10L, "CRIT-0001-01", exec2, seniorQaVerifier);
        assertEquals(2, res2.getAttemptNumber());
        assertEquals("PASSED", res2.getOutcome());
        assertEquals("PASSED", criterion.getStatus());
    }

    @Test
    @DisplayName("Separation of Duties: Author cannot approve their own resolution")
    void testSeparationOfDutiesAuthorCannotApprove() {
        SupportTechnicalResolutionEntity resolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .authorId("101")
                .authorName("Lead Engineer")
                .status("VERIFICATION_PASSED")
                .mandatoryCriteriaCount(1)
                .passedCriteriaCount(1)
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(resolution));

        ApproveResolutionRequest req = ApproveResolutionRequest.builder()
                .rationale("Self-approval attempt")
                .build();

        // Lead Engineer is actorId 101, same as authorId
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                approvalService.approveResolution(1L, req, leadEngineer)
        );
        assertTrue(ex.getMessage().contains("Separation of duties violation"));
    }

    @Test
    @DisplayName("Mandatory Criteria Guard: Approval blocked when mandatory criteria are incomplete or failed")
    void testMandatoryCriteriaApprovalGuard() {
        SupportTechnicalResolutionEntity resolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .authorId("101")
                .authorName("Lead Engineer")
                .status("VERIFICATION_IN_PROGRESS")
                .build();

        SupportVerificationPlanEntity plan = SupportVerificationPlanEntity.builder()
                .id(10L)
                .resolutionId(1L)
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(resolution));
        when(planRepository.findFirstByResolutionIdOrderByCreatedAtDesc(1L)).thenReturn(Optional.of(plan));
        when(criterionRepository.countByPlanIdAndIsMandatoryTrue(10L)).thenReturn(2L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "FAILED")).thenReturn(1L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "BLOCKED")).thenReturn(0L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "PENDING")).thenReturn(0L);

        ApproveResolutionRequest req = ApproveResolutionRequest.builder()
                .rationale("Attempting to approve while 1 mandatory criterion failed")
                .build();

        // Senior QA (id 202) is NOT the author, but criteria guard fails
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                approvalService.approveResolution(1L, req, seniorQaVerifier)
        );
        assertTrue(ex.getMessage().contains("Cannot approve resolution: 1 mandatory criteria failed"));
    }

    @Test
    @DisplayName("Approve Resolution succeeds when valid reviewer and mandatory criteria passed; syncs downstream")
    void testApproveResolutionSuccessAndSync() {
        SupportTechnicalResolutionEntity resolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .authorId("101")
                .authorName("Lead Engineer")
                .status("VERIFICATION_PASSED")
                .correctiveActionId(50L)
                .problemId(10L)
                .build();

        SupportVerificationPlanEntity plan = SupportVerificationPlanEntity.builder()
                .id(10L)
                .resolutionId(1L)
                .build();

        SupportProblemCorrectiveActionEntity correctiveAction = SupportProblemCorrectiveActionEntity.builder()
                .actionId(50L)
                .actionReference("ACT-2026-0050")
                .status("IMPLEMENTED")
                .build();

        SupportProblemEntity problem = SupportProblemEntity.builder()
                .problemId(10L)
                .problemReference("PRB-2026-0010")
                .status("INVESTIGATING")
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(resolution));
        when(planRepository.findFirstByResolutionIdOrderByCreatedAtDesc(1L)).thenReturn(Optional.of(plan));
        when(criterionRepository.countByPlanIdAndIsMandatoryTrue(10L)).thenReturn(2L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "FAILED")).thenReturn(0L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "BLOCKED")).thenReturn(0L);
        when(criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(10L, "PENDING")).thenReturn(0L);
        when(resolutionRepository.save(any(SupportTechnicalResolutionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(reviewRepository.count()).thenReturn(0L);
        when(correctiveActionRepository.findById(50L)).thenReturn(Optional.of(correctiveAction));
        when(problemRepository.findById(10L)).thenReturn(Optional.of(problem));

        ApproveResolutionRequest req = ApproveResolutionRequest.builder()
                .rationale("All functional and performance criteria verified under load")
                .syncProblemAndCase(true)
                .build();

        TechnicalResolutionResponse res = approvalService.approveResolution(1L, req, seniorQaVerifier);

        assertEquals("APPROVED", resolution.getStatus());
        assertEquals("PASSED", resolution.getVerificationOutcome());
        assertEquals("202", resolution.getApprovedById());
        verify(reviewRepository, times(1)).save(any(SupportResolutionReviewEntity.class));
        assertEquals("COMPLETED", correctiveAction.getStatus());
        assertEquals("RESOLVED", problem.getStatus());
    }

    @Test
    @DisplayName("Reopen Resolution creates reopen record and updates status")
    void testReopenResolutionSuccess() {
        SupportTechnicalResolutionEntity resolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .resolutionReference("RES-2026-0001")
                .status("APPROVED")
                .reopenCount(0)
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(resolution));
        when(resolutionRepository.save(any(SupportTechnicalResolutionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(reopenRepository.count()).thenReturn(0L);

        ReopenResolutionRequest reopenReq = ReopenResolutionRequest.builder()
                .triggerType("REGRESSION_DETECTED")
                .reason("Production memory leak re-emerged on node 4")
                .failedCriteriaSummary("CRIT-0001-01 memory stability test failed")
                .build();

        TechnicalResolutionResponse res = approvalService.reopenResolution(1L, reopenReq, seniorQaVerifier);

        assertEquals("REOPENED", resolution.getStatus());
        assertEquals(1, resolution.getReopenCount());
        verify(reopenRepository, times(1)).save(any(SupportResolutionReopenEntity.class));
    }

    @Test
    @DisplayName("Regression Evidence addition and review workflow")
    void testRegressionEvidenceWorkflow() {
        SupportTechnicalResolutionEntity resolution = SupportTechnicalResolutionEntity.builder()
                .id(1L)
                .fixVersion("v2.14.1")
                .build();

        when(resolutionRepository.findById(1L)).thenReturn(Optional.of(resolution));
        when(evidenceRepository.count()).thenReturn(0L);
        when(evidenceRepository.save(any(SupportRegressionEvidenceEntity.class))).thenAnswer(i -> {
            SupportRegressionEvidenceEntity e = i.getArgument(0);
            e.setId(10L);
            e.setCreatedAt(LocalDateTime.now());
            return e;
        });

        AddRegressionEvidenceRequest addReq = AddRegressionEvidenceRequest.builder()
                .title("Gatling 15K Concurrent Users Benchmark")
                .evidenceCategory("BENCHMARK_METRIC")
                .testOutcome("PASSED")
                .payloadOrUrl("https://ci.hyrrapp.internal/build/9871")
                .build();

        RegressionEvidenceResponse evRes = evidenceService.addEvidence(1L, addReq, leadEngineer);
        assertNotNull(evRes);
        assertEquals("PENDING_REVIEW", evRes.getReviewStatus());
        assertTrue(evRes.getEvidenceReference().startsWith("REVID-"));

        // Now review the evidence
        SupportRegressionEvidenceEntity savedEv = SupportRegressionEvidenceEntity.builder()
                .id(10L)
                .evidenceReference(evRes.getEvidenceReference())
                .resolutionId(1L)
                .reviewStatus("PENDING_REVIEW")
                .build();

        when(evidenceRepository.findByEvidenceReference(evRes.getEvidenceReference())).thenReturn(Optional.of(savedEv));
        when(evidenceRepository.save(any(SupportRegressionEvidenceEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReviewRegressionEvidenceRequest revReq = ReviewRegressionEvidenceRequest.builder()
                .reviewStatus("ACCEPTED")
                .reviewNotes("Metrics verified within 99th percentile threshold")
                .build();

        RegressionEvidenceResponse reviewed = evidenceService.reviewEvidence(1L, evRes.getEvidenceReference(), revReq, seniorQaVerifier);
        assertEquals("ACCEPTED", reviewed.getReviewStatus());
        assertEquals("202", reviewed.getReviewedById());
    }
}
