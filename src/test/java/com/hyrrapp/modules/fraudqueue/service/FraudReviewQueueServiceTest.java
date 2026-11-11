package com.hyrrapp.modules.fraudqueue.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.entity.*;
import com.hyrrapp.modules.fraudqueue.model.*;
import com.hyrrapp.modules.fraudqueue.repository.*;
import com.hyrrapp.modules.fraudqueue.service.impl.FraudReviewQueueServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 26: Fraud Review Queue Service Tests")
class FraudReviewQueueServiceTest {

    @Mock
    private FraudInvestigationCaseRepository caseRepository;
    @Mock
    private FraudCaseAlertRepository alertRepository;
    @Mock
    private FraudInvestigationNoteRepository noteRepository;
    @Mock
    private FraudCaseDecisionRepository decisionRepository;
    @Mock
    private FraudEnforcementActionRepository enforcementRepository;
    @Mock
    private FraudQueuePolicyRepository policyRepository;
    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private ReferralTenantIsolationService tenantIsolationService;
    @Mock
    private ReferralAuditService auditService;
    @Mock
    private Authentication authentication;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private FraudReviewQueueServiceImpl queueService;
    private UserPrincipal investigatorPrincipal;
    private UserPrincipal secondApproverPrincipal;

    @BeforeEach
    void setUp() {
        queueService = new FraudReviewQueueServiceImpl(
                caseRepository,
                alertRepository,
                noteRepository,
                decisionRepository,
                enforcementRepository,
                policyRepository,
                authorizationService,
                tenantIsolationService,
                auditService,
                objectMapper
        );

        investigatorPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("investigator@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        secondApproverPrincipal = UserPrincipal.builder()
                .id(20L)
                .email("senior.manager@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();
    }

    @Test
    @DisplayName("Create case initializes case with alerts and NEW status")
    void testCreateCaseWithInitialAlerts() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(inv -> {
            FraudInvestigationCaseEntity c = inv.getArgument(0);
            c.setId(1L);
            c.setAlerts(new ArrayList<>());
            c.setNotes(new ArrayList<>());
            c.setDecisions(new ArrayList<>());
            c.setEnforcementActions(new ArrayList<>());
            return c;
        });

        CreateCaseRequest req = CreateCaseRequest.builder()
                .companyId(100L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-909")
                .referralId(909L)
                .priority(CasePriority.HIGH)
                .investigationObjective("Investigate suspected circular referral loop")
                .riskScore(78)
                .riskCategory("HIGH")
                .primarySignalType("FRAUD_RING_CLUSTER")
                .initialAlerts(List.of(
                        CreateCaseRequest.CreateAlertRequest.builder()
                                .sourceModule("MODULE_25")
                                .alertType("RING_RECIPROCAL_LOOP")
                                .severity("HIGH")
                                .title("Reciprocal Loop Detected")
                                .description("Circular referral detected between participant A and B")
                                .build()
                ))
                .build();

        InvestigationCaseDto result = queueService.createCase(authentication, 100L, req);

        assertNotNull(result);
        assertEquals(CaseStatus.NEW, result.getStatus());
        assertEquals(CasePriority.HIGH, result.getPriority());
        assertEquals(78, result.getRiskScore());
        assertEquals("HIGH", result.getRiskCategory());
        assertTrue(result.getCaseReference().startsWith("FRC-"));

        verify(caseRepository).save(any(FraudInvestigationCaseEntity.class));
        verify(alertRepository).save(any(FraudCaseAlertEntity.class));
    }

    @Test
    @DisplayName("Get cases retrieves filtered paginated list")
    void testGetCasesFiltered() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_ADMINISTRATION_READ), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity c1 = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-001")
                .companyId(100L)
                .status(CaseStatus.NEW)
                .priority(CasePriority.HIGH)
                .build();

        Page<FraudInvestigationCaseEntity> paged = new PageImpl<>(List.of(c1));
        when(caseRepository.findFiltered(eq(100L), eq(CaseStatus.NEW), eq(CasePriority.HIGH), any(Pageable.class)))
                .thenReturn(paged);

        Page<InvestigationCaseDto> result = queueService.getCases(
                authentication, 100L, CaseStatus.NEW, CasePriority.HIGH, PageRequest.of(0, 10));

        assertEquals(1, result.getTotalElements());
        assertEquals("FRC-001", result.getContent().get(0).getCaseReference());
    }

    @Test
    @DisplayName("Assign case updates assigned user and sets status to ASSIGNED")
    void testAssignCase() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-ASSIGN")
                .companyId(100L)
                .status(CaseStatus.NEW)
                .build();

        when(caseRepository.findByCompanyIdAndCaseReference(100L, "FRC-ASSIGN"))
                .thenReturn(Optional.of(caseEntity));
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

        AssignCaseRequest req = AssignCaseRequest.builder()
                .assignedToUserId(15L)
                .notes("Assigned to fraud analyst 15")
                .build();

        InvestigationCaseDto result = queueService.assignCase(authentication, 100L, "FRC-ASSIGN", req);

        assertEquals(CaseStatus.ASSIGNED, result.getStatus());
        assertEquals(15L, result.getAssignedToUserId());
        assertNotNull(result.getAssignedAt());
        verify(noteRepository).save(any(FraudInvestigationNoteEntity.class));
    }

    @Test
    @DisplayName("Update case status validates state transitions and rejects illegal moves")
    void testUpdateCaseStatusTransitions() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-STATE")
                .companyId(100L)
                .status(CaseStatus.NEW)
                .build();

        when(caseRepository.findByCompanyIdAndCaseReference(100L, "FRC-STATE"))
                .thenReturn(Optional.of(caseEntity));

        // Illegal: NEW directly to RESOLVED without investigation
        UpdateCaseStatusRequest invalidReq = UpdateCaseStatusRequest.builder()
                .status(CaseStatus.RESOLVED)
                .build();

        assertThrows(ReferralValidationException.class, () ->
                queueService.updateCaseStatus(authentication, 100L, "FRC-STATE", invalidReq));

        // Legal: NEW to QUEUED
        when(caseRepository.save(any(FraudInvestigationCaseEntity.class))).thenAnswer(i -> i.getArgument(0));
        UpdateCaseStatusRequest validReq = UpdateCaseStatusRequest.builder()
                .status(CaseStatus.QUEUED)
                .statusChangeReason("Triage completed")
                .build();

        InvestigationCaseDto updated = queueService.updateCaseStatus(authentication, 100L, "FRC-STATE", validReq);
        assertEquals(CaseStatus.QUEUED, updated.getStatus());
    }

    @Test
    @DisplayName("Add note transitions case from ASSIGNED to INVESTIGATING")
    void testAddNoteTransitionsStatus() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-NOTE")
                .companyId(100L)
                .status(CaseStatus.ASSIGNED)
                .build();

        when(caseRepository.findByCompanyIdAndCaseReference(100L, "FRC-NOTE"))
                .thenReturn(Optional.of(caseEntity));
        when(noteRepository.save(any(FraudInvestigationNoteEntity.class))).thenAnswer(i -> {
            FraudInvestigationNoteEntity n = i.getArgument(0);
            n.setId(50L);
            return n;
        });

        AddNoteRequest req = AddNoteRequest.builder()
                .noteType(NoteType.ANALYSIS)
                .content("Examined IP addresses: identical subnet detected")
                .build();

        CaseNoteDto note = queueService.addNote(authentication, 100L, "FRC-NOTE", req);

        assertNotNull(note);
        assertEquals(CaseStatus.INVESTIGATING, caseEntity.getStatus());
        verify(caseRepository).save(caseEntity);
    }

    @Test
    @DisplayName("Record decision FALSE_POSITIVE resolves case and audits decision")
    void testRecordDecisionFalsePositive() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-DECIDE")
                .companyId(100L)
                .referralId(555L)
                .status(CaseStatus.INVESTIGATING)
                .build();

        when(caseRepository.findByCompanyIdAndCaseReference(100L, "FRC-DECIDE"))
                .thenReturn(Optional.of(caseEntity));
        when(decisionRepository.save(any(FraudCaseDecisionEntity.class))).thenAnswer(i -> {
            FraudCaseDecisionEntity d = i.getArgument(0);
            d.setId(88L);
            return d;
        });

        RecordDecisionRequest req = RecordDecisionRequest.builder()
                .decisionType(DecisionType.FALSE_POSITIVE)
                .rationale("Verified legitimate household sharing wifi router; candidate hired normally")
                .evidenceConsidered("Utility bill and interview confirmation")
                .build();

        CaseDecisionDto decision = queueService.recordDecision(authentication, 100L, "FRC-DECIDE", req);

        assertNotNull(decision);
        assertEquals(DecisionType.FALSE_POSITIVE, decision.getDecisionType());
        assertEquals(CaseStatus.RESOLVED, caseEntity.getStatus());
        assertEquals("FALSE_POSITIVE", caseEntity.getResolutionDecision());
        assertEquals(10L, caseEntity.getResolvedByUserId());

        verify(auditService).recordSecurityOrRejectionEvent(
                eq(authentication), any(), eq(555L), eq(100L), any(), anyString(), anyString());
    }

    @Test
    @DisplayName("Propose enforcement creates action with PENDING_APPROVAL and dual control")
    void testProposeEnforcement() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .caseReference("FRC-ENF")
                .companyId(100L)
                .status(CaseStatus.INVESTIGATING)
                .build();

        when(caseRepository.findByCompanyIdAndCaseReference(100L, "FRC-ENF"))
                .thenReturn(Optional.of(caseEntity));
        when(enforcementRepository.save(any(FraudEnforcementActionEntity.class))).thenAnswer(i -> {
            FraudEnforcementActionEntity e = i.getArgument(0);
            e.setId(99L);
            return e;
        });

        ProposeEnforcementRequest req = ProposeEnforcementRequest.builder()
                .actionType(EnforcementActionType.SUSPEND_REFERRAL_PRIVILEGES)
                .scope(EnforcementScope.REFERRER_ACCOUNT)
                .targetId("USER-505")
                .policyBasis("Terms Section 5.1: Coordinated Fraud")
                .justification("Collusion ring participant confirmed")
                .requiresDualControl(true)
                .build();

        EnforcementActionDto enf = queueService.proposeEnforcement(authentication, 100L, "FRC-ENF", req);

        assertNotNull(enf);
        assertEquals(EnforcementActionType.SUSPEND_REFERRAL_PRIVILEGES, enf.getActionType());
        assertEquals(EnforcementStatus.PENDING_APPROVAL, enf.getStatus());
        assertTrue(enf.getRequiresDualControl());
        assertEquals(10L, enf.getProposerUserId());
    }

    @Test
    @DisplayName("Dual-Control Violation: Proposer cannot approve their own enforcement action")
    void testApproveEnforcementDualControlViolation() {
        // Proposer is user #10
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudEnforcementActionEntity enforcement = FraudEnforcementActionEntity.builder()
                .id(99L)
                .actionReference("FEA-SELF-APPROVE")
                .companyId(100L)
                .proposerUserId(10L) // same as investigatorPrincipal
                .status(EnforcementStatus.PENDING_APPROVAL)
                .requiresDualControl(true)
                .actionType(EnforcementActionType.REVOKE_BOUNTY_CLAIM)
                .build();

        when(enforcementRepository.findByCompanyIdAndActionReference(100L, "FEA-SELF-APPROVE"))
                .thenReturn(Optional.of(enforcement));

        ApproveEnforcementRequest approveReq = ApproveEnforcementRequest.builder()
                .approvalNotes("Self approving")
                .executeImmediately(true)
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                queueService.approveEnforcement(authentication, 100L, "FEA-SELF-APPROVE", approveReq));

        assertTrue(ex.getMessage().contains("Dual-control violation"));
    }

    @Test
    @DisplayName("Dual-Control Approval Success: Distinct secondary approver approves and executes action")
    void testApproveEnforcementDualControlSuccess() {
        // Approver is user #20 (distinct from proposer #10)
        when(authentication.getPrincipal()).thenReturn(secondApproverPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder().id(1L).build();
        FraudEnforcementActionEntity enforcement = FraudEnforcementActionEntity.builder()
                .id(99L)
                .actionReference("FEA-VALID-APPROVE")
                .investigationCase(caseEntity)
                .companyId(100L)
                .proposerUserId(10L) // proposed by user 10
                .status(EnforcementStatus.PENDING_APPROVAL)
                .requiresDualControl(true)
                .actionType(EnforcementActionType.REVOKE_REFERRAL_LINK)
                .build();

        when(enforcementRepository.findByCompanyIdAndActionReference(100L, "FEA-VALID-APPROVE"))
                .thenReturn(Optional.of(enforcement));
        when(enforcementRepository.save(any(FraudEnforcementActionEntity.class))).thenAnswer(i -> i.getArgument(0));

        ApproveEnforcementRequest approveReq = ApproveEnforcementRequest.builder()
                .approvalNotes("Secondary review confirms link abuse; approving execution.")
                .executeImmediately(true)
                .build();

        EnforcementActionDto approved = queueService.approveEnforcement(
                authentication, 100L, "FEA-VALID-APPROVE", approveReq);

        assertNotNull(approved);
        assertEquals(EnforcementStatus.EXECUTED, approved.getStatus());
        assertEquals(20L, approved.getApproverUserId());
        assertNotNull(approved.getApprovedAt());
        assertNotNull(approved.getExecutedAt());

        verify(noteRepository).save(any(FraudInvestigationNoteEntity.class));
    }

    @Test
    @DisplayName("Reject and revoke enforcement actions update status appropriately")
    void testRejectAndRevokeEnforcement() {
        when(authentication.getPrincipal()).thenReturn(secondApproverPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(100L)))
                .thenReturn(true);

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder().id(1L).build();
        FraudEnforcementActionEntity pendingEnf = FraudEnforcementActionEntity.builder()
                .id(99L)
                .actionReference("FEA-REJECT")
                .investigationCase(caseEntity)
                .companyId(100L)
                .status(EnforcementStatus.PENDING_APPROVAL)
                .build();

        when(enforcementRepository.findByCompanyIdAndActionReference(100L, "FEA-REJECT"))
                .thenReturn(Optional.of(pendingEnf));
        when(enforcementRepository.save(any(FraudEnforcementActionEntity.class))).thenAnswer(i -> i.getArgument(0));

        EnforcementActionDto rejected = queueService.rejectEnforcement(
                authentication, 100L, "FEA-REJECT", RejectEnforcementRequest.builder().rejectionReason("Insufficient severity").build());

        assertEquals(EnforcementStatus.REJECTED, rejected.getStatus());

        // Revoke executed enforcement
        FraudEnforcementActionEntity executedEnf = FraudEnforcementActionEntity.builder()
                .id(100L)
                .actionReference("FEA-REVOKE")
                .investigationCase(caseEntity)
                .companyId(100L)
                .status(EnforcementStatus.EXECUTED)
                .build();

        when(enforcementRepository.findByCompanyIdAndActionReference(100L, "FEA-REVOKE"))
                .thenReturn(Optional.of(executedEnf));

        EnforcementActionDto revoked = queueService.revokeEnforcement(
                authentication, 100L, "FEA-REVOKE", RevokeEnforcementRequest.builder().revocationReason("Appeal granted").build());

        assertEquals(EnforcementStatus.REVOKED, revoked.getStatus());
    }

    @Test
    @DisplayName("Get metrics aggregates queue telemetry and dual-control counts")
    void testGetMetrics() {
        when(authentication.getPrincipal()).thenReturn(investigatorPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_ADMINISTRATION_READ), eq(100L)))
                .thenReturn(true);

        when(caseRepository.countByCompanyId(100L)).thenReturn(10L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.NEW)).thenReturn(3L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.QUEUED)).thenReturn(1L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.ASSIGNED)).thenReturn(1L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.INVESTIGATING)).thenReturn(1L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.PENDING_DECISION)).thenReturn(1L);
        when(caseRepository.countByCompanyIdAndStatus(100L, CaseStatus.RESOLVED)).thenReturn(3L);

        when(caseRepository.countByCompanyIdAndPriority(100L, CasePriority.CRITICAL)).thenReturn(2L);
        when(caseRepository.countByCompanyIdAndPriority(100L, CasePriority.HIGH)).thenReturn(3L);
        when(caseRepository.countByCompanyIdAndPriority(100L, CasePriority.MEDIUM)).thenReturn(3L);
        when(caseRepository.countByCompanyIdAndPriority(100L, CasePriority.LOW)).thenReturn(2L);

        when(enforcementRepository.countByCompanyId(100L)).thenReturn(5L);
        when(enforcementRepository.countByCompanyIdAndStatus(100L, EnforcementStatus.PENDING_APPROVAL)).thenReturn(2L);
        when(enforcementRepository.countByCompanyIdAndStatus(100L, EnforcementStatus.EXECUTED)).thenReturn(3L);

        FraudQueueMetricsDto metrics = queueService.getMetrics(authentication, 100L);

        assertEquals(10L, metrics.getTotalCases());
        assertEquals(7L, metrics.getOpenCases());
        assertEquals(3L, metrics.getResolvedCases());
        assertEquals(2L, metrics.getCriticalPriorityCases());
        assertEquals(2L, metrics.getPendingEnforcementApprovals());
        assertEquals(3L, metrics.getExecutedEnforcements());
    }
}
