package com.hyrrapp.common.iam.remediation;

import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.risk.AccessRiskFindingEntity;
import com.hyrrapp.common.iam.risk.AccessRiskFindingRepository;
import com.hyrrapp.common.iam.risk.AccessRiskModels.FindingStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RemediationGovernanceServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T20:00:00Z");

    @Mock private RemediationCaseRepository cases;
    @Mock private GovernanceExceptionRepository exceptions;
    @Mock private RiskAcceptanceRepository acceptances;
    @Mock private RemediationHistoryRepository history;
    @Mock private AccessRiskFindingRepository riskFindings;
    @Mock private UserRepository users;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository assignmentAudit;
    @Mock private TemporalAccessRequestRepository temporalRequests;
    @Mock private PrivilegedSessionRepository pamSessions;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private RemediationGovernanceService service;
    private UserPrincipal secAdmin1;
    private UserPrincipal secAdmin2;
    private UserPrincipal auditAdmin;

    @BeforeEach
    void setUp() {
        service = new RemediationGovernanceService(
                cases, exceptions, acceptances, history, riskFindings, users,
                roleAssignments, permissionGrants, assignmentAudit, temporalRequests,
                pamSessions, permissionRegistry, roleRegistry, outboxEvents,
                scheduledLocks, tenantAuthorization, Clock.fixed(NOW, ZoneOffset.UTC));
        secAdmin1 = UserPrincipal.builder().id(10L).email("sec1@hyrr.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        secAdmin2 = UserPrincipal.builder().id(11L).email("sec2@hyrr.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(12L).email("audit@hyrr.local").role(Role.AUDIT_ADMIN).enabled(true).build();
    }

    @Test
    void remediationLifecycleEnforcesPlanApprovalMakerCheckerExecutionAndIndependentVerification() {
        RemediationCaseEntity remCase = RemediationCaseEntity.builder()
                .id(1L).caseCode("REM-1").sourceType(RemediationSourceType.ACCESS_RISK_M48)
                .principalId(99L).tenantId(42L).scopeType(GovernanceScopeType.COMPANY)
                .targetType(TargetType.ROLE_ASSIGNMENT).targetRecordId(500L)
                .canonicalIdentifier("COMPANY:RECRUITER").severity(SeverityLevel.HIGH)
                .ownerId(10L).dueAt(NOW.plusSeconds(86400)).status(RemediationCaseStatus.PLAN_SUBMITTED)
                .version(1L).build();
        RoleAssignmentEntity ra = RoleAssignmentEntity.builder()
                .id(500L).principalId(99L).tenantId(42L).canonicalRole("COMPANY:RECRUITER")
                .status(AssignmentStatus.ACTIVE).build();

        when(cases.findByIdForUpdate(1L)).thenReturn(Optional.of(remCase));
        when(cases.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roleAssignments.findById(500L)).thenReturn(Optional.of(ra));

        // Owner cannot approve own plan
        assertThrows(AccessDeniedException.class, () -> service.approvePlan(
                1L, new RemediationCaseActionRequest("self approve", null, 1L), secAdmin1));

        RemediationCaseResponse approved = service.approvePlan(
                1L, new RemediationCaseActionRequest("approved", null, 1L), secAdmin2);
        assertEquals(RemediationCaseStatus.PLAN_APPROVED, approved.status());

        // Approver cannot execute (maker-checker)
        assertThrows(AccessDeniedException.class, () -> service.executeRemediation(
                1L, new RemediationCaseActionRequest("self exec", null, 1L), secAdmin2));

        RemediationCaseResponse executed = service.executeRemediation(
                1L, new RemediationCaseActionRequest("revoked", null, 1L), secAdmin1);
        assertEquals(RemediationCaseStatus.EXECUTED, executed.status());
        assertEquals(AssignmentStatus.REVOKED, ra.getStatus());

        // Executor cannot verify own execution
        assertThrows(AccessDeniedException.class, () -> service.verifyRemediation(
                1L, new RemediationCaseActionRequest("self verify", null, 1L), secAdmin1));

        RemediationCaseResponse verified = service.verifyRemediation(
                1L, new RemediationCaseActionRequest("verified revoked", null, 1L), secAdmin2);
        assertEquals(RemediationCaseStatus.VERIFIED_CLOSED, verified.status());
        verify(assignmentAudit).save(any());
        verify(outboxEvents).save(any());
    }

    @Test
    void protectedPermissionExceptionRejectedAndRenewalRequiresFreshApproval() {
        when(permissionRegistry.definitions()).thenReturn(List.of(
                new PermissionRegistryModels.PermissionDefinition(
                        "SYSTEM:ROOT_OVERRIDE", "SYSTEM", "ROOT_OVERRIDE", "Root override",
                        "SYSTEM", "OVERRIDE", "Root",
                        PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM),
                        List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.PROTECTED,
                        true, true, PermissionRegistryModels.Status.REGISTERED, "test")));

        assertThrows(AccessDeniedException.class, () -> service.requestException(
                new RequestExceptionRequest(null, "POL-1", 99L, GovernanceScopeType.PLATFORM, null,
                        TargetType.PERMISSION_GRANT, "SYSTEM:ROOT_OVERRIDE", "GLOBAL",
                        "Need root", "MFA", "evd://1", SeverityLevel.CRITICAL,
                        NOW, NOW.plusSeconds(3600), null, "exc-prot"),
                secAdmin1));

        GovernanceExceptionEntity ex = GovernanceExceptionEntity.builder()
                .id(20L).exceptionCode("EXC-20").policyReference("POL-2").principalId(99L)
                .scopeType(GovernanceScopeType.PLATFORM).targetType(TargetType.ROLE_ASSIGNMENT)
                .canonicalIdentifier("COMPANY:RECRUITER").resourceScope("GLOBAL").requesterId(10L)
                .businessJustification("Temp").compensatingControl("Audit").evidenceReference("evd://2")
                .riskLevel(SeverityLevel.MEDIUM).status(ExceptionStatus.ACTIVE)
                .approvedBy(11L).approvedAt(NOW.minusSeconds(100))
                .effectiveFrom(NOW.minusSeconds(100)).expiresAt(NOW.plusSeconds(3600)).version(2L).build();
        when(exceptions.findByIdForUpdate(20L)).thenReturn(Optional.of(ex));
        when(exceptions.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GovernanceExceptionResponse renewed = service.renewException(
                20L, new RenewExceptionRequest(NOW.plusSeconds(86400), "Extended need", 2L), secAdmin1);
        assertEquals(ExceptionStatus.REQUESTED, renewed.status());
        assertNull(renewed.approvedBy());
        assertEquals(1, renewed.renewalCount());
    }

    @Test
    void unverifiedFindingRejectedAndScheduledExpirationAndEscalationWork() {
        AccessRiskFindingEntity suspected = AccessRiskFindingEntity.builder()
                .id(55L).status(FindingStatus.SUSPECTED).build();
        when(riskFindings.findById(55L)).thenReturn(Optional.of(suspected));
        assertThrows(BadRequestException.class, () -> service.createCaseFromRiskFinding(55L, NOW.plusSeconds(3600), secAdmin1));

        assertThrows(AccessDeniedException.class, () -> service.revokeException(
                1L, new RemediationCaseActionRequest("audit", null, 0L), auditAdmin));

        GovernanceExceptionEntity expiredEx = GovernanceExceptionEntity.builder()
                .id(30L).exceptionCode("EXC-30").principalId(99L).status(ExceptionStatus.ACTIVE)
                .expiresAt(NOW.minusSeconds(60)).build();
        RemediationCaseEntity overdueCase = RemediationCaseEntity.builder()
                .id(31L).caseCode("REM-31").principalId(99L).status(RemediationCaseStatus.OPEN)
                .dueAt(NOW.minusSeconds(60)).build();

        when(scheduledLocks.findByLockKey(any())).thenReturn(Optional.empty());
        when(scheduledLocks.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(exceptions.findByStatusInAndExpiresAtBefore(any(), eq(NOW))).thenReturn(List.of(expiredEx));
        when(cases.findByStatusInAndDueAtBefore(any(), eq(NOW))).thenReturn(List.of(overdueCase));

        int processed = service.processScheduledExpirationsAndEscalations(NOW);
        assertEquals(2, processed);
        assertEquals(ExceptionStatus.EXPIRED, expiredEx.getStatus());
        assertEquals(RemediationCaseStatus.ESCALATED, overdueCase.getStatus());
    }
}
