package com.hyrrapp.common.iam.jml;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintModels;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.pam.PrivilegedSessionEntity;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodModels.EnforcementMode;
import com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;
import com.hyrrapp.common.iam.sod.SodRuleEntity;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestEntity;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static com.hyrrapp.common.iam.jml.JmlModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JmlLifecycleServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T16:00:00Z");

    @Mock private JmlCaseRepository cases;
    @Mock private JmlTaskRepository tasks;
    @Mock private JmlHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository assignmentAudit;
    @Mock private TemporalAccessRequestRepository temporalRequests;
    @Mock private PrivilegedSessionRepository pamSessions;
    @Mock private SodRuleRepository sodRules;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private PermissionConstraintService permissionConstraints;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private AtomicReference<Instant> clockNow;
    private JmlLifecycleService service;
    private UserPrincipal requester;
    private UserPrincipal approver;
    private UserPrincipal verifier;

    @BeforeEach
    void setUp() {
        clockNow = new AtomicReference<>(NOW);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clockNow.get(); }
        };
        service = new JmlLifecycleService(
                cases, tasks, history, users, companyMembers, roleAssignments, permissionGrants,
                assignmentAudit, temporalRequests, pamSessions, sodRules, governanceEnrollments,
                grantAuthority, roleRegistry, permissionRegistry, permissionConstraints,
                refreshTokenService, outboxEvents, scheduledLocks, tenantAuthorization,
                new ObjectMapper(), mutableClock);
        requester = UserPrincipal.builder().id(10L).email("hr@test.local").role(Role.ADMIN).enabled(true).build();
        approver = UserPrincipal.builder().id(20L).email("app@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        verifier = UserPrincipal.builder().id(30L).email("ver@test.local").role(Role.AUDIT_ADMIN).enabled(true).build();
    }

    @Test
    void joinerFailClosedWhenCanonicalAuthorityUnavailableAndSucceedsWhenVerified() {
        User target = User.builder().id(99L).enabled(true).active(true).deleted(false).build();
        when(users.findById(99L)).thenReturn(Optional.of(target));
        when(companyMembers.findByCompanyIdAndUserId(42L, 99L)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(42L).userId(99L).status(CompanyMemberStatus.ACTIVE).build()));
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of());
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of());
        when(sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, 42L)).thenReturn(List.of());
        when(cases.save(any())).thenAnswer(inv -> {
            JmlCaseEntity c = inv.getArgument(0);
            if (c.getId() == null) c.setId(100L);
            return c;
        });
        when(tasks.save(any())).thenAnswer(inv -> inv.getArgument(0));

        JmlCaseResponse created = service.createCase(new CreateJmlCaseRequest(
                JmlCaseType.JOINER, 99L, JmlScopeType.COMPANY, 42L, IdentityCategory.RECRUITER,
                "Talent", "EMEA", "ws-1", List.of("COMPANY:RECRUITER"), List.of(),
                NOW, null, "New recruiter onboarding", "idem-j1", 1L), requester);
        assertEquals(JmlCaseStatus.PENDING_APPROVAL, created.status());

        JmlCaseEntity entity = JmlCaseEntity.builder()
                .id(100L).caseType(JmlCaseType.JOINER).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(JmlScopeType.COMPANY).identityCategory(IdentityCategory.RECRUITER)
                .proposedRolesJson("[\"COMPANY:RECRUITER\"]").status(JmlCaseStatus.APPROVED)
                .effectiveAt(NOW).justification("New recruiter").version(0L).build();
        when(cases.findByIdForUpdate(100L)).thenReturn(Optional.of(entity));
        JmlTaskEntity provTask = JmlTaskEntity.builder().id(1L).caseId(100L).taskOrder(1)
                .taskType(JmlTaskType.PROVISION_ACCESS).targetIdentifier("ROLE:COMPANY:RECRUITER")
                .status(JmlTaskStatus.PENDING).attemptCount(0).maxAttempts(3).build();
        when(tasks.findByCaseIdOrderByTaskOrderAscIdAsc(100L)).thenReturn(List.of(provTask));

        // Fail-closed NO_GO
        when(roleRegistry.policy()).thenReturn(new RoleRegistryService().policy());
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "READ_ONLY", false, false, List.of(), List.of()));
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", false, false, false, List.of(), List.of()));
        when(governanceEnrollments.findAll()).thenReturn(List.of());
        when(grantAuthority.evaluate(any(), eq(approver))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.DENY, "UNAVAILABLE", List.of("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE"), NOW));

        JmlCaseResponse blocked = service.executeCase(100L, approver);
        assertEquals(JmlCaseStatus.PROVISIONING_BLOCKED, blocked.status());
        verify(roleAssignments, never()).save(any());

        // Verified authorities -> COMPLETED
        when(roleRegistry.policy()).thenReturn(new RoleRegistryDtos.Policy("1.0", "ENFORCED", List.of(), List.of(), true, "VERIFIED"));
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "ENFORCED", true, true, List.of(), List.of()));
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", true, true, true, List.of(), List.of()));
        when(governanceEnrollments.findAll()).thenReturn(List.of(GovernanceEnrollmentEntity.builder()
                .principalId(20L).status(GovernanceEnrollmentEntity.Status.ACTIVE).validFrom(NOW.minusSeconds(60)).build()));
        when(grantAuthority.evaluate(any(), eq(approver))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.ALLOW, "VERIFIED", List.of(), NOW));

        JmlCaseResponse completed = service.executeCase(100L, approver);
        assertEquals(JmlCaseStatus.COMPLETED, completed.status());
        verify(roleAssignments).save(any());
    }

    @Test
    void moverRevokesObsoleteRolesBeforeProvisioningAndLeaverDeprovisionsAll() {
        RoleAssignmentEntity oldRole = RoleAssignmentEntity.builder().id(55L).principalId(99L).tenantId(42L)
                .canonicalRole("COMPANY:RECRUITER").status(AssignmentStatus.ACTIVE).securityRevision(1L).build();
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of(oldRole));
        when(cases.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tasks.save(any())).thenAnswer(inv -> inv.getArgument(0));

        JmlCaseEntity mover = JmlCaseEntity.builder()
                .id(101L).caseType(JmlCaseType.MOVER).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(JmlScopeType.COMPANY).identityCategory(IdentityCategory.COMPANY_MEMBER)
                .currentRolesJson("[\"COMPANY:RECRUITER\"]").proposedRolesJson("[\"COMPANY:HIRING_MANAGER\"]")
                .removedRolesJson("[\"COMPANY:RECRUITER\"]").status(JmlCaseStatus.APPROVED)
                .effectiveAt(NOW).justification("Transfer").version(0L).build();
        when(cases.findByIdForUpdate(101L)).thenReturn(Optional.of(mover));
        when(tasks.findByCaseIdOrderByTaskOrderAscIdAsc(101L)).thenReturn(List.of(
                JmlTaskEntity.builder().id(10L).caseId(101L).taskOrder(1).taskType(JmlTaskType.REVOKE_OBSOLETE_ACCESS).targetIdentifier("ROLE:COMPANY:RECRUITER").status(JmlTaskStatus.PENDING).maxAttempts(3).build()
        ));

        JmlCaseResponse moverDone = service.executeCase(101L, approver);
        assertEquals(JmlCaseStatus.COMPLETED, moverDone.status());
        assertEquals(AssignmentStatus.REVOKED, oldRole.getStatus());

        // Leaver deprovisioning
        TemporalAccessRequestEntity temp = TemporalAccessRequestEntity.builder().id(71L).principalId(99L).status(com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus.ACTIVE).securityRevision(0L).build();
        PrivilegedSessionEntity pam = PrivilegedSessionEntity.builder().id(72L).principalId(99L).status(com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus.ACTIVE).securityRevision(0L).build();
        when(temporalRequests.findFiltered(eq(42L), any(), any(), eq(99L), any())).thenReturn(new PageImpl<>(List.of(temp)));
        when(pamSessions.findFiltered(eq(42L), any(), any(), eq(99L), any())).thenReturn(new PageImpl<>(List.of(pam)));

        JmlCaseEntity leaver = JmlCaseEntity.builder()
                .id(102L).caseType(JmlCaseType.LEAVER).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(JmlScopeType.COMPANY).identityCategory(IdentityCategory.COMPANY_MEMBER)
                .status(JmlCaseStatus.APPROVED).effectiveAt(NOW).justification("Termination").version(0L).build();
        when(cases.findByIdForUpdate(102L)).thenReturn(Optional.of(leaver));
        when(tasks.findByCaseIdOrderByTaskOrderAscIdAsc(102L)).thenReturn(List.of(
                JmlTaskEntity.builder().id(20L).caseId(102L).taskOrder(1).taskType(JmlTaskType.REVOKE_TEMPORAL_ACCESS).targetIdentifier("TEMPORAL_ALL").status(JmlTaskStatus.PENDING).maxAttempts(3).build(),
                JmlTaskEntity.builder().id(21L).caseId(102L).taskOrder(2).taskType(JmlTaskType.REVOKE_PRIVILEGED_SESSIONS).targetIdentifier("PAM_ALL").status(JmlTaskStatus.PENDING).maxAttempts(3).build(),
                JmlTaskEntity.builder().id(22L).caseId(102L).taskOrder(3).taskType(JmlTaskType.INVALIDATE_TOKENS).targetIdentifier("TOKENS_ALL").status(JmlTaskStatus.PENDING).maxAttempts(3).build()
        ));

        JmlCaseResponse leaverDone = service.executeCase(102L, approver);
        assertEquals(JmlCaseStatus.COMPLETED, leaverDone.status());
        assertEquals(com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus.REVOKED, temp.getStatus());
        assertEquals(com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus.REVOKED, pam.getStatus());
        verify(refreshTokenService).revokeAllUserTokens(eq(99L), anyString());
    }

    @Test
    void rejectsOutOfOrderSequenceSodConflictAndSelfApproval() {
        User target = User.builder().id(99L).enabled(true).active(true).deleted(false).build();
        when(users.findById(99L)).thenReturn(Optional.of(target));
        when(companyMembers.findByCompanyIdAndUserId(42L, 99L)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(42L).userId(99L).status(CompanyMemberStatus.ACTIVE).build()));

        when(cases.findTopByPrincipalIdOrderByEventSequenceDescIdDesc(99L))
                .thenReturn(Optional.of(JmlCaseEntity.builder().eventSequence(5L).build()));
        assertThrows(BadRequestException.class, () -> service.createCase(new CreateJmlCaseRequest(
                JmlCaseType.MOVER, 99L, JmlScopeType.COMPANY, 42L, IdentityCategory.EMPLOYEE,
                null, null, null, List.of("COMPANY:RECRUITER"), List.of(), NOW, null, "Stale event", null, 4L), requester));

        when(cases.findTopByPrincipalIdOrderByEventSequenceDescIdDesc(99L)).thenReturn(Optional.empty());
        when(sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, 42L)).thenReturn(List.of(
                SodRuleEntity.builder().ruleCode("SOD-1").subjectA("COMPANY:ADMIN").subjectB("COMPANY:AUDITOR").enforcementMode(EnforcementMode.BLOCK).build()));
        assertThrows(BadRequestException.class, () -> service.createCase(new CreateJmlCaseRequest(
                JmlCaseType.JOINER, 99L, JmlScopeType.COMPANY, 42L, IdentityCategory.ADMINISTRATOR,
                null, null, null, List.of("COMPANY:ADMIN", "COMPANY:AUDITOR"), List.of(), NOW, null, "SoD violation", null, 1L), requester));

        JmlCaseEntity pending = JmlCaseEntity.builder().id(103L).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(JmlScopeType.COMPANY).status(JmlCaseStatus.PENDING_APPROVAL).version(0L).build();
        when(cases.findByIdForUpdate(103L)).thenReturn(Optional.of(pending));
        assertThrows(AccessDeniedException.class, () -> service.approveCase(103L, new ApproveJmlCaseRequest("CHG", 0L), requester));
    }
}
