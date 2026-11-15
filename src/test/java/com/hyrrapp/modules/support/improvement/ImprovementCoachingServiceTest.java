package com.hyrrapp.modules.support.improvement;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.improvement.dto.*;
import com.hyrrapp.modules.support.improvement.entity.*;
import com.hyrrapp.modules.support.improvement.repository.*;
import com.hyrrapp.modules.support.improvement.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit and Invariant Test Suite for HirrApp Module 90:
 * Quality Improvement Plans, Agent Coaching & Support Process Optimization
 */
@ExtendWith(MockitoExtension.class)
public class ImprovementCoachingServiceTest {

    @Mock private ImprovementPlanRepository planRepository;
    @Mock private ImprovementObjectiveRepository objectiveRepository;
    @Mock private ImprovementActionRepository actionRepository;
    @Mock private CoachingSessionRepository sessionRepository;
    @Mock private EvidenceReferenceRepository evidenceRepository;
    @Mock private FollowUpAssessmentRepository assessmentRepository;
    @Mock private ProcessInitiativeRepository initiativeRepository;
    @Mock private ProcessApprovalRepository approvalRepository;
    @Mock private ProcessRollbackRepository rollbackRepository;
    @Mock private ImprovementAuditEventRepository auditEventRepository;
    @Mock private NotificationService notificationService;
    @Mock private SupportAuthorizationService authorizationService;

    private ImprovementPlanServiceImpl planService;
    private ImprovementObjectiveServiceImpl objectiveService;
    private AgentCoachingServiceImpl coachingService;
    private FollowUpAssessmentServiceImpl assessmentService;
    private ProcessOptimizationServiceImpl processService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal managerPrincipal;
    private UserPrincipal agentPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        planService = new ImprovementPlanServiceImpl(planRepository, auditEventRepository, notificationService);
        objectiveService = new ImprovementObjectiveServiceImpl(planRepository, objectiveRepository, actionRepository, auditEventRepository);
        coachingService = new AgentCoachingServiceImpl(sessionRepository, planRepository, auditEventRepository, notificationService);
        assessmentService = new FollowUpAssessmentServiceImpl(assessmentRepository, planRepository, auditEventRepository);
        processService = new ProcessOptimizationServiceImpl(initiativeRepository, approvalRepository, rollbackRepository, auditEventRepository, notificationService);
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        managerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        agentPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Invariant 1: Plan Creation operates under non-disciplinary principle and defaults to DRAFT")
    void testPlanCreation_NonDisciplinary() {
        CreatePlanRequest req = CreatePlanRequest.builder()
                .companyId("CMP-001")
                .title("Diagnostic Completeness in Escalations")
                .description("Collaborative skill development plan")
                .planType("INDIVIDUAL_AGENT_IMPROVEMENT")
                .businessJustification("Gaps identified in recent technical reviews")
                .targetType("AGENT")
                .targetAgentId(10L)
                .priority("HIGH")
                .responsibleManagerId(2L)
                .targetCompletionDate(LocalDate.now().plusDays(30))
                .build();

        when(planRepository.save(any(ImprovementPlanEntity.class))).thenAnswer(i -> {
            ImprovementPlanEntity e = i.getArgument(0);
            e.setId(100L);
            return e;
        });

        ImprovementPlanDto result = planService.createPlan(req, managerPrincipal);

        assertNotNull(result);
        assertNotNull(result.getPlanId());
        assertTrue(result.getPlanId().startsWith("QIP-"));
        assertEquals("DRAFT", result.getStatus());
        assertEquals("HIGH", result.getPriority());
        assertEquals(10L, result.getTargetAgentId());
        verify(planRepository).save(any(ImprovementPlanEntity.class));
        verify(auditEventRepository).save(any(ImprovementAuditEventEntity.class));
    }

    @Test
    @DisplayName("Invariant 2: Separation of Duties — Creator/author cannot approve their own improvement plan")
    void testPlanApproval_SeparationOfDuties_CreatorCannotApprove() {
        ImprovementPlanEntity draftPlan = ImprovementPlanEntity.builder()
                .planId("QIP-100")
                .status("PENDING_APPROVAL")
                .createdById(2L) // Manager 2 created it
                .planOwnerId(2L)
                .title("Test Plan")
                .build();

        when(planRepository.findByPlanId("QIP-100")).thenReturn(Optional.of(draftPlan));

        // Manager 2 attempts to approve their own plan
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                planService.approvePlan("QIP-100", managerPrincipal));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(planRepository, never()).save(any());
    }

    @Test
    @DisplayName("Invariant 3: Plan Approval succeeds when approver is an independent manager")
    void testPlanApproval_Success_DifferentManager() {
        ImprovementPlanEntity draftPlan = ImprovementPlanEntity.builder()
                .planId("QIP-100")
                .status("PENDING_APPROVAL")
                .createdById(2L) // Manager 2 created it
                .planOwnerId(2L)
                .title("Test Plan")
                .build();

        when(planRepository.findByPlanId("QIP-100")).thenReturn(Optional.of(draftPlan));
        when(planRepository.save(any(ImprovementPlanEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Admin 1 (different user) approves it
        ImprovementPlanDto approved = planService.approvePlan("QIP-100", adminPrincipal);

        assertNotNull(approved);
        assertEquals("APPROVED", approved.getStatus());
        verify(planRepository).save(draftPlan);
    }

    @Test
    @DisplayName("Invariant 4: Outcome required to complete an improvement plan (inconclusive results never ungrounded)")
    void testPlanCompletion_OutcomeRequired() {
        ImprovementPlanEntity activePlan = ImprovementPlanEntity.builder()
                .planId("QIP-100")
                .status("ACTIVE")
                .title("Test Plan")
                .build();

        when(planRepository.findByPlanId("QIP-100")).thenReturn(Optional.of(activePlan));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                planService.completePlan("QIP-100", "Summary", null, adminPrincipal));

        assertTrue(ex.getMessage().contains("Overall outcome assessment is required"));
    }

    @Test
    @DisplayName("Invariant 5: Plan Completion records outcome and summary")
    void testPlanCompletion_Success() {
        ImprovementPlanEntity activePlan = ImprovementPlanEntity.builder()
                .planId("QIP-100")
                .status("ACTIVE")
                .title("Test Plan")
                .build();

        when(planRepository.findByPlanId("QIP-100")).thenReturn(Optional.of(activePlan));
        when(planRepository.save(any(ImprovementPlanEntity.class))).thenAnswer(i -> i.getArgument(0));

        ImprovementPlanDto completed = planService.completePlan("QIP-100", "All objectives met", "ACHIEVED", adminPrincipal);

        assertNotNull(completed);
        assertEquals("COMPLETED", completed.getStatus());
        assertEquals("ACHIEVED", completed.getOverallOutcome());
        assertEquals("All objectives met", completed.getCompletionSummary());
        assertNotNull(completed.getActualCompletionDate());
    }

    @Test
    @DisplayName("Invariant 6: Action item status change to BLOCKED requires explicit blockReason")
    void testActionItem_BlockedRequiresReason() {
        ImprovementActionEntity action = ImprovementActionEntity.builder()
                .actionId("ACT-100")
                .status("IN_PROGRESS")
                .title("Attend training")
                .build();

        when(actionRepository.findByActionId("ACT-100")).thenReturn(Optional.of(action));

        UpdateActionStatusRequest req = UpdateActionStatusRequest.builder()
                .newStatus("BLOCKED")
                .blockReason(null) // Missing block reason
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                objectiveService.updateActionStatus("ACT-100", req, agentPrincipal));

        assertTrue(ex.getMessage().contains("blockReason is required"));
    }

    @Test
    @DisplayName("Invariant 7: Action item status change to COMPLETED requires completion evidence or notes")
    void testActionItem_CompletionRequiresEvidence() {
        ImprovementActionEntity action = ImprovementActionEntity.builder()
                .actionId("ACT-100")
                .status("IN_PROGRESS")
                .title("Attend training")
                .build();

        when(actionRepository.findByActionId("ACT-100")).thenReturn(Optional.of(action));

        UpdateActionStatusRequest req = UpdateActionStatusRequest.builder()
                .newStatus("COMPLETED")
                .completionEvidence(null)
                .completionNotes(null)
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                objectiveService.updateActionStatus("ACT-100", req, agentPrincipal));

        assertTrue(ex.getMessage().contains("Completion evidence or completion notes required"));
    }

    @Test
    @DisplayName("Invariant 8: Private Coaching Notes Isolation — Redacted for agent, visible to coach")
    void testCoachingSession_PrivateNotesIsolation() {
        CoachingSessionEntity session = CoachingSessionEntity.builder()
                .sessionId("CS-100")
                .coachId(2L) // Manager 2 is coach
                .agentId(10L) // Agent 10 is participant
                .sessionTitle("Technical Escalation Review")
                .sessionType("QUALITY_REVIEW_COACHING")
                .status("SCHEDULED")
                .agenda("Review last week's escalation logs")
                .agentVisibleNotes("Focus on diagnostic reproducibility")
                .privateNotes("Strictly confidential coach assessment: Agent needs more confidence with DB queries")
                .build();

        when(sessionRepository.findBySessionId("CS-100")).thenReturn(Optional.of(session));

        // When Agent (ID 10) queries the session
        CoachingSessionDto agentView = coachingService.getSession("CS-100", agentPrincipal);
        assertNotNull(agentView);
        assertEquals("Focus on diagnostic reproducibility", agentView.getAgentVisibleNotes());
        assertNull(agentView.getPrivateNotes(), "Private manager coaching notes must be redacted for participating agent");

        // When Coach (ID 2) queries the session
        CoachingSessionDto coachView = coachingService.getSession("CS-100", managerPrincipal);
        assertNotNull(coachView);
        assertEquals("Strictly confidential coach assessment: Agent needs more confidence with DB queries", coachView.getPrivateNotes());
    }

    @Test
    @DisplayName("Invariant 9: Separation of Duties — Target agent cannot verify their own outcome assessment")
    void testFollowUpAssessment_TargetAgentCannotVerifyOwn() {
        ImprovementPlanEntity plan = ImprovementPlanEntity.builder()
                .planId("QIP-100")
                .targetAgentId(10L) // Agent 10 is the target
                .build();

        FollowUpAssessmentEntity assessment = FollowUpAssessmentEntity.builder()
                .assessmentId("FUA-100")
                .plan(plan)
                .overallOutcome("ACHIEVED")
                .verificationStatus("UNVERIFIED")
                .build();

        when(assessmentRepository.findByAssessmentId("FUA-100")).thenReturn(Optional.of(assessment));

        VerifyAssessmentRequest req = VerifyAssessmentRequest.builder()
                .verificationDecision("VERIFIED")
                .notes("Self-validation")
                .build();

        // Agent 10 attempts to verify their own assessment
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                assessmentService.verifyAssessment("FUA-100", req, agentPrincipal));

        assertTrue(ex.getMessage().contains("Separation of duties violation: Participating agent cannot verify"));
    }

    @Test
    @DisplayName("Invariant 10: Separation of Duties — Proposer cannot approve their own process change proposal")
    void testProcessProposal_ProposerCannotApprove() {
        ProcessInitiativeEntity initiative = ProcessInitiativeEntity.builder()
                .initiativeId("QPI-100")
                .proposerId(2L) // Manager 2 proposed it
                .status("SUBMITTED")
                .title("Standardize Error Diagnostics")
                .build();

        when(initiativeRepository.findByInitiativeId("QPI-100")).thenReturn(Optional.of(initiative));

        ReviewProcessProposalRequest req = ReviewProcessProposalRequest.builder()
                .decision("APPROVED")
                .decisionReason("Looks great")
                .build();

        // Manager 2 attempts to approve their own proposal
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                processService.reviewProposal("QPI-100", req, managerPrincipal));

        assertTrue(ex.getMessage().contains("Separation of duties violation: Proposer cannot approve"));
    }

    @Test
    @DisplayName("Invariant 11: Process Rollback creates audit record and transitions status to ROLLED_BACK")
    void testProcessRollback_AuditPreserved() {
        ProcessInitiativeEntity initiative = ProcessInitiativeEntity.builder()
                .initiativeId("QPI-100")
                .proposerId(2L)
                .status("PILOT")
                .title("Standardize Error Diagnostics")
                .build();

        when(initiativeRepository.findByInitiativeId("QPI-100")).thenReturn(Optional.of(initiative));
        when(initiativeRepository.save(any(ProcessInitiativeEntity.class))).thenAnswer(i -> i.getArgument(0));

        RollbackProcessRequest req = RollbackProcessRequest.builder()
                .rollbackReason("Unintended latency increase in Tier 2 escalations")
                .outcomeNotes("Reverted to previous escalation template")
                .build();

        ProcessInitiativeDto rolledBack = processService.rollbackInitiative("QPI-100", req, adminPrincipal);

        assertNotNull(rolledBack);
        assertEquals("ROLLED_BACK", rolledBack.getStatus());
        assertTrue(rolledBack.getOutcomeSummary().contains("latency increase"));
        verify(rollbackRepository).save(any(ProcessRollbackEntity.class));
        verify(auditEventRepository).save(any(ImprovementAuditEventEntity.class));
    }

    @Test
    @DisplayName("Invariant 12: Auditor Zero-Mutation Guard — Auditor has read access but zero mutation authority")
    void testAuditorZeroMutationGuard() {
        // Read access is permitted for Auditor
        assertTrue(securityEvaluator.canViewImprovementPlans(auditorPrincipal));

        // All mutating actions are strictly blocked for Auditor
        assertFalse(securityEvaluator.canCreateImprovementPlan(auditorPrincipal));
        assertFalse(securityEvaluator.canApproveImprovementPlan(auditorPrincipal));
        assertFalse(securityEvaluator.canManageObjectives(auditorPrincipal));
        assertFalse(securityEvaluator.canAssignActions(auditorPrincipal));
        assertFalse(securityEvaluator.canScheduleCoaching(auditorPrincipal));
        assertFalse(securityEvaluator.canRecordAssessment(auditorPrincipal));
        assertFalse(securityEvaluator.canVerifyOutcome(auditorPrincipal));
        assertFalse(securityEvaluator.canManageProcessInitiatives(auditorPrincipal));
        assertFalse(securityEvaluator.canApproveProcessInitiative(auditorPrincipal));
    }
}
