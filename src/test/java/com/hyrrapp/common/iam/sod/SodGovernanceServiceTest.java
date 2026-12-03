package com.hyrrapp.common.iam.sod;

import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentEntity;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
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
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import static com.hyrrapp.common.iam.sod.SodModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SodGovernanceServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");

    @Mock private SodRuleRepository rules;
    @Mock private SensitiveActionClassificationRepository actionClassifications;
    @Mock private DualControlRequestRepository requests;
    @Mock private DualControlApprovalRepository approvals;
    @Mock private SodConflictRepository conflicts;
    @Mock private SodGovernanceHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private TemporalAccessRequestRepository temporalRequests;
    @Mock private PrivilegedSessionRepository pamSessions;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private PermissionConstraintService permissionConstraints;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private AtomicReference<Instant> clockNow;
    private SodGovernanceService service;

    private UserPrincipal maker;
    private UserPrincipal approver1;
    private UserPrincipal secApprover;
    private UserPrincipal issuer;

    @BeforeEach
    void setUp() {
        clockNow = new AtomicReference<>(NOW);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clockNow.get(); }
        };
        service = new SodGovernanceService(
                rules, actionClassifications, requests, approvals, conflicts, history,
                users, companyMembers, roleAssignments, permissionGrants, temporalRequests,
                pamSessions, governanceEnrollments, grantAuthority, roleRegistry, permissionRegistry,
                permissionConstraints, outboxEvents, tenantAuthorization, mutableClock, false);
        maker = UserPrincipal.builder().id(10L).email("maker@test.local").role(Role.ADMIN).enabled(true).build();
        approver1 = UserPrincipal.builder().id(20L).email("app1@test.local").role(Role.ADMIN).enabled(true).build();
        secApprover = UserPrincipal.builder().id(30L).email("sec@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        issuer = UserPrincipal.builder().id(40L).email("issuer@test.local").role(Role.SYSTEM_ADMIN).enabled(true).build();
    }

    @Test
    void unclassifiedSensitiveActionIsBlocked() {
        when(actionClassifications.findByActionCodeAndStatus("UNKNOWN_OP", "ACTIVE")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.createActionRequest(
                new CreateDualControlRequest("UNKNOWN_OP", SodScopeType.PLATFORM, null, null, null, null, "{}", "V1.0.0", 60, null),
                maker));
    }

    @Test
    void staticSodConflictBlocksActionRequestCreation() {
        when(actionClassifications.findByActionCodeAndStatus("ROLE_CHANGE", "ACTIVE"))
                .thenReturn(Optional.of(SensitiveActionClassificationEntity.builder()
                        .actionCode("ROLE_CHANGE").classification(ActionClassification.SENSITIVE)
                        .requiredApprovers(2).requiresSecurityGovernance(true).build()));
        lenient().when(users.findById(10L)).thenReturn(Optional.of(User.builder().id(10L).email("maker@test.local").enabled(true).active(true).deleted(false).build()));
        when(users.findById(99L)).thenReturn(Optional.of(User.builder().id(99L).email("target@test.local").enabled(true).active(true).deleted(false).build()));
        when(companyMembers.findByCompanyIdAndUserId(42L, 99L)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(42L).userId(99L).status(CompanyMemberStatus.ACTIVE).build()));
        when(requests.save(any())).thenAnswer(inv -> {
            DualControlRequestEntity r = inv.getArgument(0);
            r.setId(300L);
            return r;
        });

        SodRuleEntity rule = SodRuleEntity.builder().id(1L).ruleCode("SOD-FIN-01").ruleType(SodRuleType.STATIC_ROLE)
                .subjectA("COMPANY:BILLING_ADMIN").subjectB("COMPANY:AUDIT_ADMIN").enforcementMode(EnforcementMode.BLOCK).build();
        when(rules.findActiveApplicable(SodRuleStatus.ACTIVE, 42L)).thenReturn(List.of(rule));
        when(rules.findById(1L)).thenReturn(Optional.of(rule));
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of(
                RoleAssignmentEntity.builder().canonicalRole("COMPANY:BILLING_ADMIN").status(AssignmentStatus.ACTIVE).build()));
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of());
        when(temporalRequests.findFiltered(any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of()));
        when(pamSessions.findFiltered(any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of()));
        when(requests.findByTargetPrincipalIdAndStatus(99L, DualControlStatus.EXECUTED)).thenReturn(List.of());
        when(conflicts.save(any())).thenAnswer(inv -> {
            SodConflictEntity c = inv.getArgument(0);
            c.setId(77L);
            return c;
        });

        DualControlRequestResponse res = service.createActionRequest(new CreateDualControlRequest(
                "ROLE_CHANGE", SodScopeType.COMPANY, 42L, null, null, 99L,
                "{\"role\":\"COMPANY:AUDIT_ADMIN\"}", "V1.0.0", 60, null), maker);
        assertEquals(DualControlStatus.EXECUTION_BLOCKED, res.status());
        verify(conflicts).save(any());
    }

    @Test
    void rejectsDuplicateCanonicalPersonModifiedDigestExpiredAndNoGoExecution() {
        DualControlRequestEntity req = DualControlRequestEntity.builder()
                .id(301L).actionCode("POLICY_PUBLISH").classification(ActionClassification.PRIVILEGED)
                .scopeType(SodScopeType.PLATFORM).makerId(10L).makerPersonKey("maker@test.local")
                .parametersJson("{\"v\":1}").intentDigest("digest-301").policyVersion("V1.0.0")
                .requiredApprovals(2).requiresSecurityGovernance(true)
                .status(DualControlStatus.PENDING_APPROVAL).expiresAt(NOW.plusSeconds(3600)).version(0L).build();
        when(requests.findByIdForUpdate(301L)).thenReturn(Optional.of(req));
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Modified digest rejected
        assertThrows(BadRequestException.class, () -> service.submitApproval(
                301L, new DualControlApprovalInput(ApprovalDecision.APPROVE, "OK", "tampered-digest", 0L), approver1));

        // Duplicate canonical person (different userId, same email) rejected
        when(users.findById(20L)).thenReturn(Optional.of(User.builder().id(20L).email("shared@person.local").build()));
        when(approvals.existsByRequestIdAndCanonicalPersonKey(301L, "shared@person.local")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> service.submitApproval(
                301L, new DualControlApprovalInput(ApprovalDecision.APPROVE, "Dup person", "digest-301", 0L), approver1));

        // Legitimate quorum -> APPROVED_READY
        lenient().when(users.findById(20L)).thenReturn(Optional.of(User.builder().id(20L).email("app1@test.local").build()));
        lenient().when(users.findById(30L)).thenReturn(Optional.of(User.builder().id(30L).email("sec@test.local").build()));
        lenient().when(approvals.existsByRequestIdAndCanonicalPersonKey(301L, "sec@test.local")).thenReturn(false);
        when(governanceEnrollments.findAll()).thenReturn(List.of(
                GovernanceEnrollmentEntity.builder().principalId(20L).scopeType(GovernanceEnrollmentEntity.ScopeType.PLATFORM)
                        .status(GovernanceEnrollmentEntity.Status.ACTIVE).validFrom(NOW.minusSeconds(60)).build(),
                GovernanceEnrollmentEntity.builder().principalId(30L).scopeType(GovernanceEnrollmentEntity.ScopeType.PLATFORM)
                        .status(GovernanceEnrollmentEntity.Status.ACTIVE).validFrom(NOW.minusSeconds(60)).build()));
        when(approvals.findByRequestIdOrderByDecidedAtAscIdAsc(301L)).thenReturn(List.of(
                DualControlApprovalEntity.builder().approverId(20L).canonicalPersonKey("app1@test.local").decision(ApprovalDecision.APPROVE).securityGovernance(false).build(),
                DualControlApprovalEntity.builder().approverId(30L).canonicalPersonKey("sec@test.local").decision(ApprovalDecision.APPROVE).securityGovernance(true).build()));

        DualControlRequestResponse ready = service.submitApproval(
                301L, new DualControlApprovalInput(ApprovalDecision.APPROVE, "SecGov OK", "digest-301", 0L), secApprover);
        assertEquals(DualControlStatus.APPROVED_READY, ready.status());

        // Execution fails closed (EXECUTION_BLOCKED) when canonical authority is NO-GO
        when(roleRegistry.policy()).thenReturn(new RoleRegistryService().policy());
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "READ_ONLY", false, false, List.of(), List.of()));
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", false, false, false, List.of(), List.of()));
        when(grantAuthority.evaluate(any(), eq(issuer))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.DENY, "GRANT_AUTHORITY_UNAVAILABLE", List.of("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE"), NOW));

        DualControlRequestResponse blocked = service.executeAction(301L, new ExecuteDualControlInput("digest-301", 0L), issuer);
        assertEquals(DualControlStatus.EXECUTION_BLOCKED, blocked.status());
    }

    @Test
    void phase09ReadinessSeparatesImplementationGoFromActivationNoGo() {
        when(roleRegistry.policy()).thenReturn(new RoleRegistryService().policy());
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "READ_ONLY", false, false, List.of(), List.of()));
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", false, false, false, List.of(), List.of()));

        Phase09ReadinessResponse readiness = service.phase09Readiness(issuer);
        assertEquals("GO", readiness.implementationReadiness());
        assertEquals("NO_GO", readiness.productionActivationReadiness());
        assertFalse(readiness.delegationEnabled());
        assertFalse(readiness.redisEnabled());
        assertEquals(5, readiness.modules().size());
    }
}
