package com.hyrrapp.common.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.recovery.dto.*;
import com.hyrrapp.common.recovery.entity.*;
import com.hyrrapp.common.recovery.repository.*;
import com.hyrrapp.common.recovery.service.impl.SupportBackupRecoveryServiceImpl;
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
class Module110BackupRecoveryTest {

    @Mock
    private SupportBackupPolicyRepository policyRepository;

    @Mock
    private SupportBackupExecutionRepository executionRepository;

    @Mock
    private SupportRecoveryObjectiveRepository objectiveRepository;

    @Mock
    private SupportRecoveryPlanRepository planRepository;

    @Mock
    private SupportRecoveryDrillRepository drillRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportBackupRecoveryServiceImpl recoveryService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() {
        recoveryService = new SupportBackupRecoveryServiceImpl(
                policyRepository,
                executionRepository,
                objectiveRepository,
                planRepository,
                drillRepository,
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
    @DisplayName("INV-BDR-03: Cron schedule validation rejects expressions with fewer than 6 fields")
    void testScheduleValidation_RejectsInvalidCron() {
        CreateBackupPolicyRequest invalidRequest = CreateBackupPolicyRequest.builder()
                .policyId("POL-TEST-001")
                .name("Invalid Policy")
                .dataCategory("CORE_DATABASE")
                .cronExpression("0 * *") // Invalid: only 3 fields
                .retentionDays(30)
                .build();

        assertThrows(BadRequestException.class, () ->
                recoveryService.createPolicy(invalidRequest, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Backup execution refuses to record a verified artifact without an executor")
    void testBackupExecution_RequiresRealExecutor() {
        SupportBackupPolicyEntity policy = SupportBackupPolicyEntity.builder()
                .id(1L)
                .policyId("POL-PG-CORE")
                .name("PostgreSQL Core Backup")
                .dataCategory("CORE_DATABASE")
                .encryptionRequired(true)
                .enabled(true)
                .build();

        when(policyRepository.findByPolicyId("POL-PG-CORE")).thenReturn(Optional.of(policy));
        when(executionRepository.existsByPolicyIdAndStatus("POL-PG-CORE", "RUNNING")).thenReturn(false);

        TriggerBackupRequest request = TriggerBackupRequest.builder()
                .policyId("POL-PG-CORE")
                .backupType("FULL")
                .build();

        var failure = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> recoveryService.triggerBackup(request, "admin@hyrrapp.com"));
        assertEquals(503, failure.getStatusCode().value());
        verify(executionRepository, never()).save(any(SupportBackupExecutionEntity.class));
        verify(objectiveRepository, never()).save(any(SupportRecoveryObjectiveEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-02: Concurrency check prevents starting duplicate running backup jobs for the same policy")
    void testConcurrency_PreventsDuplicateRunningJobs() {
        SupportBackupPolicyEntity policy = SupportBackupPolicyEntity.builder()
                .id(1L)
                .policyId("POL-RUNNING-001")
                .name("Running Policy")
                .dataCategory("CORE_DATABASE")
                .enabled(true)
                .build();

        when(policyRepository.findByPolicyId("POL-RUNNING-001")).thenReturn(Optional.of(policy));
        when(executionRepository.existsByPolicyIdAndStatus("POL-RUNNING-001", "RUNNING")).thenReturn(true);

        TriggerBackupRequest request = TriggerBackupRequest.builder()
                .policyId("POL-RUNNING-001")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                recoveryService.triggerBackup(request, "sre-engineer"));

        assertTrue(ex.getMessage().contains("already currently RUNNING"));
        verify(executionRepository, never()).save(any(SupportBackupExecutionEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-03: Updating recovery objectives rejects negative durations and updates target RPO/RTO")
    void testRecoveryObjectives_UpdatesAndCalculatesRpoRto() {
        SupportRecoveryObjectiveEntity objective = SupportRecoveryObjectiveEntity.builder()
                .id(1L)
                .objectiveId("OBJ-CORE-DB")
                .dataCategory("CORE_DATABASE")
                .targetRpoMinutes(30)
                .targetRtoMinutes(15)
                .rpoComplianceStatus("COMPLIANT")
                .rtoComplianceStatus("COMPLIANT")
                .build();

        when(objectiveRepository.findByObjectiveId("OBJ-CORE-DB")).thenReturn(Optional.of(objective));
        when(objectiveRepository.save(any(SupportRecoveryObjectiveEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateRecoveryObjectiveRequest invalidRequest = UpdateRecoveryObjectiveRequest.builder()
                .targetRpoMinutes(0) // Invalid <= 0
                .build();

        assertThrows(BadRequestException.class, () ->
                recoveryService.updateObjective("OBJ-CORE-DB", invalidRequest, "admin"));

        UpdateRecoveryObjectiveRequest validRequest = UpdateRecoveryObjectiveRequest.builder()
                .targetRpoMinutes(20)
                .targetRtoMinutes(10)
                .description("Updated tighter objectives")
                .build();

        RecoveryObjectiveDto updated = recoveryService.updateObjective("OBJ-CORE-DB", validRequest, "admin");

        assertNotNull(updated);
        assertEquals(20, updated.getTargetRpoMinutes());
        assertEquals(10, updated.getTargetRtoMinutes());
        verify(objectiveRepository, times(1)).save(objective);
    }

    @Test
    @DisplayName("INV-BDR-04: Separation of duties prevents plan initiator from approving their own recovery plan")
    void testMultiPersonApproval_EnforcesSeparationOfDuties() {
        SupportRecoveryPlanEntity plan = SupportRecoveryPlanEntity.builder()
                .id(1L)
                .planId("PLAN-001")
                .title("Failover Test")
                .targetEnvironment("ISOLATED_SANDBOX")
                .status("PENDING_APPROVAL")
                .initiatedBy("sre-alice@hyrrapp.com")
                .build();

        when(planRepository.findByPlanId("PLAN-001")).thenReturn(Optional.of(plan));

        ApproveRecoveryPlanRequest request = ApproveRecoveryPlanRequest.builder()
                .approved(true)
                .build();

        // Initiator Alice attempts to self-approve: Must be blocked!
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                recoveryService.approveRecoveryPlan("PLAN-001", request, "sre-alice@hyrrapp.com"));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(planRepository, never()).save(any(SupportRecoveryPlanEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-04: Independent approver successfully approves recovery plan")
    void testMultiPersonApproval_IndependentApproverSucceeds() {
        SupportRecoveryPlanEntity plan = SupportRecoveryPlanEntity.builder()
                .id(1L)
                .planId("PLAN-002")
                .title("Database Restore Drill")
                .targetEnvironment("ISOLATED_SANDBOX")
                .status("PENDING_APPROVAL")
                .initiatedBy("sre-alice@hyrrapp.com")
                .build();

        when(planRepository.findByPlanId("PLAN-002")).thenReturn(Optional.of(plan));
        when(planRepository.save(any(SupportRecoveryPlanEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApproveRecoveryPlanRequest request = ApproveRecoveryPlanRequest.builder()
                .approved(true)
                .build();

        // Independent lead Bob approves Alice's plan: Allowed
        RecoveryPlanDto result = recoveryService.approveRecoveryPlan("PLAN-002", request, "sre-bob@hyrrapp.com");

        assertNotNull(result);
        assertEquals("APPROVED", result.getStatus());
        assertEquals("sre-bob@hyrrapp.com", result.getApprovedBy());
        verify(planRepository, times(1)).save(plan);
    }

    @Test
    @DisplayName("INV-BDR-05: Routine recovery drills cannot target PRODUCTION environment")
    void testRecoveryDrill_CannotTargetProduction() {
        ExecuteRecoveryDrillRequest dangerousRequest = ExecuteRecoveryDrillRequest.builder()
                .targetEnvironment("PRODUCTION")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                recoveryService.executeRecoveryDrill(dangerousRequest, "operator"));

        assertTrue(ex.getMessage().contains("cannot target PRODUCTION environment"));
        verify(drillRepository, never()).save(any(SupportRecoveryDrillEntity.class));
    }

    @Test
    void recoveryDrillDoesNotFabricateSuccessfulRestore() {
        ExecuteRecoveryDrillRequest request = ExecuteRecoveryDrillRequest.builder()
                .targetEnvironment("ISOLATED_SANDBOX")
                .build();

        var failure = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> recoveryService.executeRecoveryDrill(request, "operator"));
        assertEquals(503, failure.getStatusCode().value());
        verify(drillRepository, never()).save(any(SupportRecoveryDrillEntity.class));
        verify(objectiveRepository, never()).save(any(SupportRecoveryObjectiveEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-05: Recovery drill requires plan to be in APPROVED status")
    void testRecoveryDrill_RequiresApprovedPlan() {
        SupportRecoveryPlanEntity unapprovedPlan = SupportRecoveryPlanEntity.builder()
                .id(1L)
                .planId("PLAN-UNAPPROVED")
                .status("PENDING_APPROVAL")
                .build();

        when(planRepository.findByPlanId("PLAN-UNAPPROVED")).thenReturn(Optional.of(unapprovedPlan));

        ExecuteRecoveryDrillRequest request = ExecuteRecoveryDrillRequest.builder()
                .planId("PLAN-UNAPPROVED")
                .targetEnvironment("ISOLATED_SANDBOX")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                recoveryService.executeRecoveryDrill(request, "operator"));

        assertTrue(ex.getMessage().contains("Plan must be APPROVED"));
        verify(drillRepository, never()).save(any(SupportRecoveryDrillEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-06: Retention guard refuses deletion of the sole surviving verified recovery point")
    void testSafeRetention_ProtectsSoleSurvivingRecoveryPoint() {
        SupportBackupExecutionEntity soleExecution = SupportBackupExecutionEntity.builder()
                .id(1L)
                .jobId("JOB-SOLE-001")
                .dataCategory("CORE_DATABASE")
                .verificationStatus("VERIFIED")
                .build();

        when(executionRepository.findByJobId("JOB-SOLE-001")).thenReturn(Optional.of(soleExecution));
        when(executionRepository.findByDataCategoryAndVerificationStatusOrderByStartedAtDesc("CORE_DATABASE", "VERIFIED"))
                .thenReturn(List.of(soleExecution)); // Only 1 surviving point!

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                recoveryService.deleteBackupArtifactSafely("JOB-SOLE-001", "cleaner-job"));

        assertTrue(ex.getMessage().contains("Cannot delete the sole surviving verified recovery point"));
        verify(executionRepository, never()).delete(any(SupportBackupExecutionEntity.class));
    }

    @Test
    @DisplayName("INV-BDR-07: Auditor Zero-Mutation Guard allows auditors read-only access but denies all backup/restore mutations")
    void testSecurityEvaluator_AuditorZeroMutationGuard_AndPermissions() {
        // Read Dashboard: Admin, Auditor, and Agent can all read
        assertTrue(securityEvaluator.canViewRecoveryDashboard(adminPrincipal), "Admin can view dashboard");
        assertTrue(securityEvaluator.canViewRecoveryDashboard(auditorPrincipal), "Auditor can view dashboard");
        assertTrue(securityEvaluator.canViewRecoveryDashboard(agentPrincipal), "Agent can view dashboard");

        // Manage Policies: Admin can manage, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canManageBackupPolicies(adminPrincipal), "Admin can manage policies");
        assertFalse(securityEvaluator.canManageBackupPolicies(auditorPrincipal), "Auditor Zero-Mutation Guard denies policy management");
        assertFalse(securityEvaluator.canManageBackupPolicies(agentPrincipal), "Agent cannot manage policies");

        // Execute Backup: Admin can execute, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canExecuteBackup(adminPrincipal), "Admin can execute backup");
        assertFalse(securityEvaluator.canExecuteBackup(auditorPrincipal), "Auditor Zero-Mutation Guard denies backup execution");
        assertFalse(securityEvaluator.canExecuteBackup(agentPrincipal), "Agent cannot execute backup");

        // Approve Recovery Plan: Admin can approve, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canApproveRecoveryPlan(adminPrincipal), "Admin can approve plan");
        assertFalse(securityEvaluator.canApproveRecoveryPlan(auditorPrincipal), "Auditor Zero-Mutation Guard denies plan approval");
        assertFalse(securityEvaluator.canApproveRecoveryPlan(agentPrincipal), "Agent cannot approve plan");

        // Execute Recovery Drill: Admin can execute, but Auditor and Agent are denied
        assertTrue(securityEvaluator.canExecuteRecoveryDrill(adminPrincipal), "Admin can execute drill");
        assertFalse(securityEvaluator.canExecuteRecoveryDrill(auditorPrincipal), "Auditor Zero-Mutation Guard denies drill execution");
        assertFalse(securityEvaluator.canExecuteRecoveryDrill(agentPrincipal), "Agent cannot execute drill");
    }
}

