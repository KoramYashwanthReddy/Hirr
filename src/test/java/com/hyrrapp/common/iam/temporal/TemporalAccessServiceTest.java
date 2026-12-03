package com.hyrrapp.common.iam.temporal;

import com.hyrrapp.common.contract.accessassignment.*;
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
import com.hyrrapp.common.iam.accessrequest.AccessRequestRepository;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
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
import java.util.concurrent.atomic.AtomicReference;

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TemporalAccessServiceTest {
    private static final Instant FIXED_NOW = Instant.parse("2026-12-02T12:00:00Z");

    @Mock private TemporalAccessRequestRepository requests;
    @Mock private TemporalAccessHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private PermissionConstraintService permissionConstraints;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository assignmentAudit;
    @Mock private AccessRequestRepository accessRequests;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private NotificationService notificationService;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private AtomicReference<Instant> clockNow;
    private TemporalAccessService service;
    private UserPrincipal requester;
    private UserPrincipal approver;

    @BeforeEach
    void setUp() {
        clockNow = new AtomicReference<>(FIXED_NOW);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clockNow.get(); }
        };
        service = new TemporalAccessService(
                requests, history, new TemporalAccessPolicy(), users, companyMembers,
                governanceEnrollments, grantAuthority, roleRegistry, permissionRegistry,
                permissionConstraints, roleAssignments, permissionGrants, assignmentAudit,
                accessRequests, outboxEvents, scheduledLocks, notificationService,
                tenantAuthorization, mutableClock);
        requester = UserPrincipal.builder().id(10L).email("req@test.local").role(Role.ADMIN).enabled(true).build();
        approver = UserPrincipal.builder().id(20L).email("approver@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
    }

    @Test
    void enforcesApprovedPolicyMaxDurationsPerTier() {
        TemporalAccessPolicy policy = new TemporalAccessPolicy();
        assertDoesNotThrow(() -> policy.validateWindow(AccessTier.STANDARD, FIXED_NOW, FIXED_NOW.plusSeconds(7 * 86400), FIXED_NOW));
        assertThrows(BadRequestException.class, () -> policy.validateWindow(AccessTier.STANDARD, FIXED_NOW, FIXED_NOW.plusSeconds(7 * 86400 + 1), FIXED_NOW));

        assertDoesNotThrow(() -> policy.validateWindow(AccessTier.SENSITIVE, FIXED_NOW, FIXED_NOW.plusSeconds(24 * 3600), FIXED_NOW));
        assertThrows(BadRequestException.class, () -> policy.validateWindow(AccessTier.SENSITIVE, FIXED_NOW, FIXED_NOW.plusSeconds(24 * 3600 + 1), FIXED_NOW));

        assertDoesNotThrow(() -> policy.validateWindow(AccessTier.JIT_PROTECTED, FIXED_NOW, FIXED_NOW.plusSeconds(4 * 3600), FIXED_NOW));
        assertThrows(BadRequestException.class, () -> policy.validateWindow(AccessTier.JIT_PROTECTED, FIXED_NOW, FIXED_NOW.plusSeconds(4 * 3600 + 1), FIXED_NOW));

        assertDoesNotThrow(() -> policy.validateWindow(AccessTier.BREAK_GLASS, FIXED_NOW, FIXED_NOW.plusSeconds(3600), FIXED_NOW));
        assertThrows(BadRequestException.class, () -> policy.validateWindow(AccessTier.BREAK_GLASS, FIXED_NOW, FIXED_NOW.plusSeconds(3601), FIXED_NOW));
    }

    @Test
    void failClosedBlocksActivationWhenCanonicalAuthorityUnavailable() {
        TemporalAccessRequestEntity entity = TemporalAccessRequestEntity.builder()
                .id(101L).principalId(30L).requesterId(10L).tenantId(42L)
                .scopeType(TemporalScopeType.COMPANY).targetType(TargetType.ROLE)
                .canonicalIdentifier("COMPANY:RECRUITER").grantEffect(GrantEffect.ALLOW)
                .accessTier(AccessTier.STANDARD).requestKind(RequestKind.NEW)
                .status(TemporalStatus.PENDING_APPROVAL).effectiveFrom(FIXED_NOW)
                .expiresAt(FIXED_NOW.plusSeconds(3600)).justification("Coverage").version(0L).build();
        when(requests.findByIdForUpdate(101L)).thenReturn(Optional.of(entity));
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
        activeUser(30L);
        activeMember(42L, 30L);
        when(roleRegistry.policy()).thenReturn(new RoleRegistryService().policy());
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", false, false, false, List.of(), List.of()));
        when(governanceEnrollments.findAll()).thenReturn(List.of());
        when(grantAuthority.evaluate(any(), eq(approver))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.DENY, "GRANT_AUTHORITY_UNAVAILABLE",
                List.of("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE"), FIXED_NOW));

        TemporalAccessResponse res = service.approve(101L, new ApproveTemporalAccessRequest("CHG-1", 0L, "Approve"), approver);
        assertEquals(TemporalStatus.ACTIVATION_BLOCKED, res.status());
        verifyNoInteractions(roleAssignments, permissionGrants);
        verify(outboxEvents).save(any());
    }

    @Test
    void legitimateVerifiedApprovalActivatesAndEnforcesExactUtcBoundariesIndependentOfScheduler() {
        Instant start = FIXED_NOW.plusSeconds(60);
        Instant end = start.plusSeconds(3600);
        TemporalAccessRequestEntity entity = TemporalAccessRequestEntity.builder()
                .id(102L).principalId(30L).requesterId(10L).tenantId(42L)
                .scopeType(TemporalScopeType.COMPANY).targetType(TargetType.ROLE)
                .canonicalIdentifier("COMPANY:RECRUITER").grantEffect(GrantEffect.ALLOW)
                .accessTier(AccessTier.STANDARD).requestKind(RequestKind.NEW)
                .status(TemporalStatus.PENDING_APPROVAL).effectiveFrom(start)
                .expiresAt(end).justification("Coverage").version(0L).build();
        when(requests.findByIdForUpdate(102L)).thenReturn(Optional.of(entity));
        when(requests.findById(102L)).thenReturn(Optional.of(entity));
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roleAssignments.save(any())).thenAnswer(inv -> {
            RoleAssignmentEntity a = inv.getArgument(0);
            a.setId(500L);
            return a;
        });
        activeUser(30L);
        activeMember(42L, 30L);
        mockVerifiedAuthorities(20L, 42L);

        TemporalAccessResponse scheduled = service.approve(102L, new ApproveTemporalAccessRequest("CHG-2", 0L, "OK"), approver);
        assertEquals(TemporalStatus.SCHEDULED, scheduled.status());

        // Before effectiveFrom -> DENY
        clockNow.set(start.minusNanos(1));
        assertFalse(service.evaluateAtDecisionTime(102L, approver).allowed());

        // At exact effectiveFrom -> ALLOW (even before scheduler runs!)
        clockNow.set(start);
        assertTrue(service.evaluateAtDecisionTime(102L, approver).allowed());

        // At exact expiresAt -> DENY (scheduler failure simulation!)
        clockNow.set(end);
        TemporalDecisionResponse expiredDecision = service.evaluateAtDecisionTime(102L, approver);
        assertFalse(expiredDecision.allowed());
        assertEquals("EXPIRED_AT_DECISION_TIME", expiredDecision.reasonCode());
    }

    @Test
    void rejectsSelfApprovalAndStaleVersionAndCrossTenant() {
        TemporalAccessRequestEntity entity = TemporalAccessRequestEntity.builder()
                .id(103L).principalId(30L).requesterId(10L).tenantId(42L)
                .scopeType(TemporalScopeType.COMPANY).targetType(TargetType.ROLE)
                .canonicalIdentifier("COMPANY:RECRUITER").grantEffect(GrantEffect.ALLOW)
                .accessTier(AccessTier.STANDARD).requestKind(RequestKind.NEW)
                .status(TemporalStatus.PENDING_APPROVAL).effectiveFrom(FIXED_NOW)
                .expiresAt(FIXED_NOW.plusSeconds(3600)).justification("Coverage").version(2L).build();
        when(requests.findByIdForUpdate(103L)).thenReturn(Optional.of(entity));

        assertThrows(BadRequestException.class, () ->
                service.approve(103L, new ApproveTemporalAccessRequest("CHG-3", 1L, "Stale"), approver));
        assertThrows(AccessDeniedException.class, () ->
                service.approve(103L, new ApproveTemporalAccessRequest("CHG-3", 2L, "Self"), requester));

        doThrow(new AccessDeniedException("Cross-tenant denied")).when(tenantAuthorization)
                .requireTenantRole(eq(42L), eq(approver), any(com.hyrrapp.modules.company.entity.CompanyRole[].class));
        assertThrows(AccessDeniedException.class, () ->
                service.approve(103L, new ApproveTemporalAccessRequest("CHG-3", 2L, "Cross-tenant"), approver));
    }

    @Test
    void revocationBumpsRevisionAndInvalidatesLinkedAssignment() {
        RoleAssignmentEntity linked = RoleAssignmentEntity.builder().id(88L).principalId(30L).tenantId(42L)
                .status(AccessAssignmentModels.AssignmentStatus.ACTIVE).securityRevision(1L).build();
        TemporalAccessRequestEntity entity = TemporalAccessRequestEntity.builder()
                .id(104L).principalId(30L).requesterId(10L).tenantId(42L)
                .scopeType(TemporalScopeType.COMPANY).targetType(TargetType.ROLE)
                .canonicalIdentifier("COMPANY:RECRUITER").grantEffect(GrantEffect.ALLOW)
                .accessTier(AccessTier.SENSITIVE).requestKind(RequestKind.NEW)
                .linkedRoleAssignmentId(88L).status(TemporalStatus.ACTIVE)
                .effectiveFrom(FIXED_NOW.minusSeconds(60)).expiresAt(FIXED_NOW.plusSeconds(3600))
                .justification("Incident").securityRevision(1L).version(1L).build();
        when(requests.findByIdForUpdate(104L)).thenReturn(Optional.of(entity));
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roleAssignments.findById(88L)).thenReturn(Optional.of(linked));

        TemporalAccessResponse revoked = service.revoke(104L, new RevokeTemporalAccessRequest("Incident resolved", 1L), approver);
        assertEquals(TemporalStatus.REVOKED, revoked.status());
        assertEquals(2L, revoked.securityRevision());
        assertEquals(AccessAssignmentModels.AssignmentStatus.REVOKED, linked.getStatus());
        verify(assignmentAudit).save(any());
        verify(outboxEvents).save(any());
    }

    @Test
    void idempotencyKeyPreventsDuplicateCreation() {
        TemporalAccessRequestEntity existing = TemporalAccessRequestEntity.builder()
                .id(105L).principalId(30L).requesterId(10L).tenantId(42L)
                .scopeType(TemporalScopeType.COMPANY).targetType(TargetType.ROLE)
                .canonicalIdentifier("COMPANY:RECRUITER").grantEffect(GrantEffect.ALLOW)
                .accessTier(AccessTier.STANDARD).requestKind(RequestKind.NEW)
                .status(TemporalStatus.PENDING_APPROVAL).effectiveFrom(FIXED_NOW)
                .expiresAt(FIXED_NOW.plusSeconds(3600)).justification("Coverage").idempotencyKey("idem-1").build();
        when(requests.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        TemporalAccessResponse res = service.createRequest(new CreateTemporalAccessRequest(
                30L, TemporalScopeType.COMPANY, 42L, null, null, null, TargetType.ROLE,
                "COMPANY:RECRUITER", GrantEffect.ALLOW, AccessTier.STANDARD, FIXED_NOW,
                FIXED_NOW.plusSeconds(3600), "Coverage", null, "idem-1", true), requester);
        assertEquals(105L, res.id());
        verify(requests, never()).save(any());
    }

    @Test
    void schedulerSkipsWhenActiveLeaseHeldByAnotherInstance() {
        ProcessingScheduledLockEntity activeLock = ProcessingScheduledLockEntity.builder()
                .lockKey("IAM_TEMPORAL_ACCESS_LIFECYCLE").lastExecutionStatus("RUNNING")
                .lockedBy("other-instance").lockExpiresAt(FIXED_NOW.plusSeconds(30)).build();
        when(scheduledLocks.findByLockKey("IAM_TEMPORAL_ACCESS_LIFECYCLE")).thenReturn(Optional.of(activeLock));

        LifecycleBatchResult result = service.processScheduledLifecycle(FIXED_NOW);
        assertFalse(result.lockAcquired());
        verifyNoInteractions(requests);
    }

    private void activeUser(Long id) {
        when(users.findById(id)).thenReturn(Optional.of(User.builder().id(id).enabled(true).active(true).deleted(false).build()));
    }

    private void activeMember(Long tenantId, Long userId) {
        when(companyMembers.findByCompanyIdAndUserId(tenantId, userId)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(tenantId).userId(userId).status(CompanyMemberStatus.ACTIVE).build()));
    }

    private void mockVerifiedAuthorities(Long actorId, Long tenantId) {
        when(roleRegistry.policy()).thenReturn(new RoleRegistryDtos.Policy("1.0", "ENFORCED", List.of(), List.of(), true, "VERIFIED"));
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", true, true, true, List.of(), List.of()));
        when(governanceEnrollments.findAll()).thenReturn(List.of(GovernanceEnrollmentEntity.builder()
                .principalId(actorId).tenantId(tenantId).scopeType(GovernanceEnrollmentEntity.ScopeType.COMPANY)
                .status(GovernanceEnrollmentEntity.Status.ACTIVE)
                .validFrom(FIXED_NOW.minusSeconds(3600)).validUntil(FIXED_NOW.plusSeconds(86400)).build()));
        when(grantAuthority.evaluate(any(), eq(approver))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.ALLOW, "VERIFIED", List.of(), FIXED_NOW));
    }
}
