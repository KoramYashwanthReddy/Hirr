package com.hyrrapp.common.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.workflow.dto.*;
import com.hyrrapp.common.workflow.entity.SupportWorkflowExecutionRecordEntity;
import com.hyrrapp.common.workflow.entity.SupportWorkflowVerificationAuditEntity;
import com.hyrrapp.common.workflow.entity.SupportWorkflowVerificationRunEntity;
import com.hyrrapp.common.workflow.repository.SupportWorkflowExecutionRecordRepository;
import com.hyrrapp.common.workflow.repository.SupportWorkflowRoleMatrixRepository;
import com.hyrrapp.common.workflow.repository.SupportWorkflowVerificationAuditRepository;
import com.hyrrapp.common.workflow.repository.SupportWorkflowVerificationRunRepository;
import com.hyrrapp.common.workflow.service.impl.SupportWorkflowVerificationServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module116WorkflowVerificationTest {

    @Mock
    private SupportWorkflowVerificationRunRepository runRepository;

    @Mock
    private SupportWorkflowRoleMatrixRepository roleMatrixRepository;

    @Mock
    private SupportWorkflowExecutionRecordRepository recordRepository;

    @Mock
    private SupportWorkflowVerificationAuditRepository auditRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportWorkflowVerificationServiceImpl verificationService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() {
        verificationService = new SupportWorkflowVerificationServiceImpl(
                runRepository,
                roleMatrixRepository,
                recordRepository,
                auditRepository,
                meterRegistryProvider,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        agentPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();
    }

    @Test
    @DisplayName("INV-WFV-01 & INV-WFV-04: Customer Role Permission Matrix - Positive & Negative Boundaries")
    void testRolePermissionMatrix_CustomerBoundary_PositiveAndNegative() {
        // Customer permitted actions
        RolePermissionCheckDto createCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "CREATE_TICKET");
        assertTrue(createCheck.isPermitted());

        RolePermissionCheckDto viewOwnCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "VIEW_OWN_TICKET");
        assertTrue(viewOwnCheck.isPermitted());

        RolePermissionCheckDto confirmCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "CONFIRM_RESOLUTION");
        assertTrue(confirmCheck.isPermitted());

        // Customer restricted actions (INV-WFV-01, INV-WFV-04)
        RolePermissionCheckDto notesCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "VIEW_INTERNAL_NOTES");
        assertFalse(notesCheck.isPermitted());
        assertTrue(notesCheck.getReason().contains("INV-WFV-01"));

        RolePermissionCheckDto assignCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "ASSIGN_TICKET");
        assertFalse(assignCheck.isPermitted());

        RolePermissionCheckDto refundCheck = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "APPROVE_REFUND");
        assertFalse(refundCheck.isPermitted());
    }

    @Test
    @DisplayName("INV-WFV-01 & INV-WFV-03: Support Agent Role Permission Matrix - Positive & Negative Boundaries")
    void testRolePermissionMatrix_AgentBoundary_PositiveAndNegative() {
        // Agent permitted actions
        RolePermissionCheckDto claimCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "CLAIM_TICKET");
        assertTrue(claimCheck.isPermitted());

        RolePermissionCheckDto publicReplyCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "ADD_PUBLIC_REPLY");
        assertTrue(publicReplyCheck.isPermitted());

        RolePermissionCheckDto internalNoteCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "ADD_INTERNAL_NOTE");
        assertTrue(internalNoteCheck.isPermitted());

        RolePermissionCheckDto transitionCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "TRANSITION_STATUS");
        assertTrue(transitionCheck.isPermitted());

        // Agent restricted actions (INV-WFV-01, INV-WFV-03)
        RolePermissionCheckDto tenantCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "MODIFY_TENANT_ID");
        assertFalse(tenantCheck.isPermitted());

        RolePermissionCheckDto financeCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "APPROVE_FINANCIAL_REFUND");
        assertFalse(financeCheck.isPermitted());

        RolePermissionCheckDto auditCheck = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "PURGE_AUDIT_LOGS");
        assertFalse(auditCheck.isPermitted());
    }

    @Test
    @DisplayName("INV-WFV-02: Ticket Lifecycle Valid Transitions (Module 24 Gating)")
    void testTicketLifecycleTransitions_ValidTransitions_Module24Gating() {
        // OPEN -> IN_PROGRESS
        TicketLifecycleVerificationDto t1 = verificationService.verifyTicketLifecycleTransition("OPEN", "IN_PROGRESS", "ROLE_SUPPORT_AGENT");
        assertTrue(t1.isValid());
        assertFalse(t1.isRequiresReason());

        // IN_PROGRESS -> WAITING_FOR_CUSTOMER (requires reason)
        TicketLifecycleVerificationDto t2 = verificationService.verifyTicketLifecycleTransition("IN_PROGRESS", "WAITING_FOR_CUSTOMER", "ROLE_SUPPORT_AGENT");
        assertTrue(t2.isValid());
        assertTrue(t2.isRequiresReason());

        // WAITING_FOR_CUSTOMER -> IN_PROGRESS
        TicketLifecycleVerificationDto t3 = verificationService.verifyTicketLifecycleTransition("WAITING_FOR_CUSTOMER", "IN_PROGRESS", "ROLE_CUSTOMER");
        assertTrue(t3.isValid());
        assertFalse(t3.isRequiresReason());

        // IN_PROGRESS -> RESOLVED (requires resolution summary)
        TicketLifecycleVerificationDto t4 = verificationService.verifyTicketLifecycleTransition("IN_PROGRESS", "RESOLVED", "ROLE_SUPPORT_AGENT");
        assertTrue(t4.isValid());
        assertTrue(t4.isRequiresReason());

        // RESOLVED -> CLOSED
        TicketLifecycleVerificationDto t5 = verificationService.verifyTicketLifecycleTransition("RESOLVED", "CLOSED", "ROLE_CUSTOMER");
        assertTrue(t5.isValid());
        assertFalse(t5.isRequiresReason());

        // RESOLVED -> IN_PROGRESS (Reopened by customer with reason)
        TicketLifecycleVerificationDto t6 = verificationService.verifyTicketLifecycleTransition("RESOLVED", "IN_PROGRESS", "ROLE_CUSTOMER");
        assertTrue(t6.isValid());
        assertTrue(t6.isRequiresReason());
    }

    @Test
    @DisplayName("INV-WFV-02: Terminal Closed State Protection & Invalid Transition Blocking")
    void testTicketLifecycleTransitions_TerminalClosedStateProtection_RejectsTransitions() {
        // CLOSED -> IN_PROGRESS (Blocked by terminal closed state protection)
        TicketLifecycleVerificationDto t1 = verificationService.verifyTicketLifecycleTransition("CLOSED", "IN_PROGRESS", "ROLE_SUPPORT_AGENT");
        assertFalse(t1.isValid());
        assertTrue(t1.getMessage().contains("terminal CLOSED state"));

        // CLOSED -> OPEN (Blocked)
        TicketLifecycleVerificationDto t2 = verificationService.verifyTicketLifecycleTransition("CLOSED", "OPEN", "ROLE_SUPPORT_ADMIN");
        assertFalse(t2.isValid());

        // Arbitrary invalid jump: OPEN -> CLOSED (Blocked)
        TicketLifecycleVerificationDto t3 = verificationService.verifyTicketLifecycleTransition("OPEN", "CLOSED", "ROLE_SUPPORT_AGENT");
        assertFalse(t3.isValid());
        assertTrue(t3.getMessage().contains("INV-WFV-02"));
    }

    @Test
    @DisplayName("INV-WFV-08: Complete Verification Suite Execution Records Workflows and Audit Events")
    void testWorkflowVerificationSuiteTrigger_ExecutesAllWorkflowsAndRecordsResults() {
        when(recordRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any(SupportWorkflowVerificationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TriggerVerificationRunRequest request = TriggerVerificationRunRequest.builder()
                .targetEnvironment("STAGING")
                .scope("ALL")
                .notes("Automated full role-by-role test suite execution")
                .build();

        WorkflowVerificationRunDto run = verificationService.triggerVerificationRun(request, "quality-architect");

        assertNotNull(run);
        assertTrue(run.getRunId().startsWith("RUN-WFV-"));
        assertEquals("PASSED", run.getStatus());
        assertEquals("STAGING", run.getTargetEnvironment());
        assertEquals(8, run.getTotalWorkflows());
        assertEquals(8, run.getPassedWorkflows());
        assertEquals(0, run.getFailedWorkflows());
        assertTrue(run.getDurationMs() > 0);

        // Verify audit event logged
        verify(auditRepository, times(1)).save(any(SupportWorkflowVerificationAuditEntity.class));
        verify(recordRepository, times(1)).saveAll(any());
    }

    @Test
    @DisplayName("INV-WFV-05: Cross-Role Assignment & Ticket Handoff Lineage Provenance")
    void testCrossRoleAssignmentAndHandoffProvenance_INV_WFV_05() {
        WorkflowRoleMatrixDto leadRole = verificationService.getRole("ROLE_SUPPORT_TEAM_LEAD");
        assertNotNull(leadRole);
        assertTrue(leadRole.getPermittedActions().contains("REASSIGN_TICKETS"));
        assertTrue(leadRole.getPermittedActions().contains("OVERRIDE_ASSIGNMENT"));

        WorkflowRoleMatrixDto specialistRole = verificationService.getRole("ROLE_SUPPORT_SPECIALIST");
        assertNotNull(specialistRole);
        assertTrue(specialistRole.getPermittedActions().contains("VIEW_SPECIALIST_QUEUE"));
        assertTrue(specialistRole.getPermittedActions().contains("RESOLVE_ESCALATED_TICKET"));
    }

    @Test
    @DisplayName("INV-WFV-06: Billing Support Safeguards & Dual-Control Financial Authorization")
    void testBillingSupportSafeguards_DualControlRefundApproval_INV_WFV_06() {
        WorkflowRoleMatrixDto billingRole = verificationService.getRole("ROLE_BILLING_SUPPORT_SPECIALIST");
        assertNotNull(billingRole);
        assertTrue(billingRole.getPermittedActions().contains("INITIATE_REFUND_REQUEST"));
        assertTrue(billingRole.getPermittedActions().contains("INSPECT_TRANSACTION"));
        assertTrue(billingRole.getRestrictedActions().contains("APPROVE_OWN_REFUND"));
        assertTrue(billingRole.getRestrictedActions().contains("BYPASS_DUAL_CONTROL"));

        WorkflowRoleMatrixDto adminRole = verificationService.getRole("ROLE_SUPPORT_ADMIN");
        assertTrue(adminRole.getPermittedActions().contains("DUAL_CONTROL_APPROVE_REFUND"));
    }

    @Test
    @DisplayName("INV-WFV-04: Internal Notes Confidentiality Isolation from Requesters")
    void testInternalNotesPrivacyIsolation_CustomerExclusion_INV_WFV_04() {
        RolePermissionCheckDto agentNote = verificationService.verifyRoleAccess("ROLE_SUPPORT_AGENT", "ADD_INTERNAL_NOTE");
        assertTrue(agentNote.isPermitted());

        RolePermissionCheckDto customerNote = verificationService.verifyRoleAccess("ROLE_CUSTOMER", "VIEW_INTERNAL_NOTES");
        assertFalse(customerNote.isPermitted());
        assertTrue(customerNote.getReason().contains("INV-WFV-01"));
    }

    @Test
    @DisplayName("INV-WFV-07: Auditor Zero-Mutation Guard Evaluation")
    void testAuditorZeroMutationGuard_INV_WFV_07() {
        // Auditor principal can view workflow verification dashboard
        assertTrue(securityEvaluator.canViewWorkflowVerificationDashboard(auditorPrincipal));

        // Auditor principal CANNOT trigger verification runs or mutate role matrix
        assertFalse(securityEvaluator.canExecuteWorkflowVerification(auditorPrincipal));
        assertFalse(securityEvaluator.canManageWorkflowMatrix(auditorPrincipal));

        // Admin & Agent principals
        assertTrue(securityEvaluator.canExecuteWorkflowVerification(adminPrincipal));
        assertTrue(securityEvaluator.canManageWorkflowMatrix(adminPrincipal));
        assertFalse(securityEvaluator.canManageWorkflowMatrix(agentPrincipal));
    }

    @Test
    @DisplayName("INV-WFV-08: Immutable Verification Audit Trail Retrieval")
    void testVerificationAuditTrail_ImmutableAuditLogging_INV_WFV_08() {
        SupportWorkflowVerificationAuditEntity audit1 = SupportWorkflowVerificationAuditEntity.builder()
                .auditId("AUD-WFV-001")
                .runId("RUN-001")
                .eventType("VERIFICATION_RUN_COMPLETED")
                .actor("quality-architect")
                .details("Suite executed successfully with 8 passed workflows")
                .timestamp(OffsetDateTime.now())
                .build();

        when(auditRepository.findByRunIdOrderByTimestampDesc("RUN-001")).thenReturn(List.of(audit1));

        List<WorkflowVerificationAuditDto> auditTrail = verificationService.getAuditEvents("RUN-001");
        assertNotNull(auditTrail);
        assertEquals(1, auditTrail.size());
        assertEquals("AUD-WFV-001", auditTrail.get(0).getAuditId());
        assertEquals("VERIFICATION_RUN_COMPLETED", auditTrail.get(0).getEventType());
    }
}

