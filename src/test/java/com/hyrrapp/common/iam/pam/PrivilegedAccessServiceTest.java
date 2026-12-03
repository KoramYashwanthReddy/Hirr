package com.hyrrapp.common.iam.pam;

import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintModels;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.entity.StepUpAuthorizationEntity;
import com.hyrrapp.common.iam.repository.StepUpAuthorizationRepository;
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

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PrivilegedAccessServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T14:00:00Z");

    @Mock private PrivilegedEligibilityRepository eligibilities;
    @Mock private PrivilegedSessionRepository sessions;
    @Mock private PrivilegedApprovalRepository approvals;
    @Mock private PrivilegedActivityHistoryRepository history;
    @Mock private StepUpAuthorizationRepository stepUpRepo;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private PermissionConstraintService permissionConstraints;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private NotificationService notificationService;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private AtomicReference<Instant> clockNow;
    private PrivilegedAccessService service;

    private UserPrincipal requester;
    private UserPrincipal approver1;
    private UserPrincipal secApprover;
    private UserPrincipal issuer;
    private UserPrincipal reviewer;

    @BeforeEach
    void setUp() {
        clockNow = new AtomicReference<>(NOW);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clockNow.get(); }
        };
        service = new PrivilegedAccessService(
                eligibilities, sessions, approvals, history, new PrivilegedAccessPolicy(),
                stepUpRepo, users, companyMembers, governanceEnrollments, grantAuthority,
                roleRegistry, permissionRegistry, permissionConstraints, refreshTokenService,
                outboxEvents, scheduledLocks, notificationService, tenantAuthorization, mutableClock);
        requester = UserPrincipal.builder().id(10L).email("req@test.local").role(Role.ADMIN).enabled(true).build();
        approver1 = UserPrincipal.builder().id(20L).email("app1@test.local").role(Role.ADMIN).enabled(true).build();
        secApprover = UserPrincipal.builder().id(30L).email("sec@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        issuer = UserPrincipal.builder().id(40L).email("issuer@test.local").role(Role.SYSTEM_ADMIN).enabled(true).build();
        reviewer = UserPrincipal.builder().id(50L).email("rev@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
    }

    @Test
    void enforcesMaxDurationAndBreakGlassIncidentRequirement() {
        PrivilegedAccessPolicy policy = new PrivilegedAccessPolicy();
        PrivilegedEligibilityEntity elig = PrivilegedEligibilityEntity.builder()
                .id(1L).principalId(99L).allowedMode(AllowedMode.BOTH).maxDurationMinutes(240)
                .status(EligibilityStatus.ACTIVE).validFrom(NOW.minusSeconds(60)).build();

        assertDoesNotThrow(() -> policy.validateSessionRequest(AccessMode.JIT_ELEVATION, 240, null, elig, NOW));
        assertThrows(BadRequestException.class, () -> policy.validateSessionRequest(AccessMode.JIT_ELEVATION, 241, null, elig, NOW));
        assertThrows(BadRequestException.class, () -> policy.validateSessionRequest(AccessMode.BREAK_GLASS, 61, "INC-1", elig, NOW));
        assertThrows(BadRequestException.class, () -> policy.validateSessionRequest(AccessMode.BREAK_GLASS, 30, "  ", elig, NOW));
        assertDoesNotThrow(() -> policy.validateSessionRequest(AccessMode.BREAK_GLASS, 60, "INC-1", elig, NOW));
    }

    @Test
    void legitimateJitElevationWithQuorumAndBoundStepUpActivatesAndExpiresAtExactUtcBoundary() {
        PrivilegedSessionEntity session = PrivilegedSessionEntity.builder()
                .id(200L).eligibilityId(1L).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(PamScopeType.COMPANY).targetType(PamTargetType.ROLE)
                .canonicalIdentifier("COMPANY:COMPANY_ADMIN").accessMode(AccessMode.JIT_ELEVATION)
                .status(PamSessionStatus.PENDING_APPROVAL).requestedDurationMinutes(60)
                .justification("DB maintenance").intentDigest("digest-200").requiredApprovals(2)
                .version(0L).build();
        PrivilegedEligibilityEntity elig = PrivilegedEligibilityEntity.builder()
                .id(1L).requiresSecurityGovernance(true).build();

        when(sessions.findByIdForUpdate(200L)).thenReturn(Optional.of(session));
        when(sessions.findById(200L)).thenReturn(Optional.of(session));
        when(sessions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eligibilities.findById(1L)).thenReturn(Optional.of(elig));

        // 1st approval (non-security governance) -> still PENDING_APPROVAL
        when(approvals.findBySessionIdOrderByDecidedAtAscIdAsc(200L)).thenReturn(List.of(
                PrivilegedApprovalEntity.builder().approverId(20L).decision(ApprovalDecision.APPROVE).securityGovernance(false).build()));
        PrivilegedSessionResponse after1 = service.submitApproval(200L, new ApprovalDecisionRequest(ApprovalDecision.APPROVE, "OK 1", 0L), approver1);
        assertEquals(PamSessionStatus.PENDING_APPROVAL, after1.status());

        // 2nd approval (SECURITY_ADMIN) -> APPROVED_AWAITING_STEP_UP
        when(approvals.findBySessionIdOrderByDecidedAtAscIdAsc(200L)).thenReturn(List.of(
                PrivilegedApprovalEntity.builder().approverId(20L).decision(ApprovalDecision.APPROVE).securityGovernance(false).build(),
                PrivilegedApprovalEntity.builder().approverId(30L).decision(ApprovalDecision.APPROVE).securityGovernance(true).build()));
        PrivilegedSessionResponse after2 = service.submitApproval(200L, new ApprovalDecisionRequest(ApprovalDecision.APPROVE, "SecGov OK", 0L), secApprover);
        assertEquals(PamSessionStatus.APPROVED_AWAITING_STEP_UP, after2.status());

        // Step-up bound to PAM_SESSION:200:digest-200
        StepUpAuthorizationEntity stepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-VERIFIED-200").userId(40L).userEmail("issuer@test.local")
                .operationScope("PAM_SESSION:200:digest-200").verifiedAt(NOW).expiresAt(NOW.plusSeconds(300)).consumed(false).build();
        when(stepUpRepo.findById("STEPUP-VERIFIED-200")).thenReturn(Optional.of(stepUp));
        activeUser(99L);
        activeMember(42L, 99L);
        mockVerifiedAuthorities(40L, 42L);

        PrivilegedSessionResponse active = service.activateWithStepUp(200L, new ActivatePrivilegedSessionRequest("STEPUP-VERIFIED-200", 0L), issuer);
        assertEquals(PamSessionStatus.ACTIVE, active.status());
        assertTrue(stepUp.getConsumed());
        assertTrue(service.evaluateAtDecisionTime(200L, issuer).allowed());

        // At exact expiresAt -> DENY independent of scheduler!
        clockNow.set(NOW.plusSeconds(3600));
        PrivilegedDecisionResponse expiredDecision = service.evaluateAtDecisionTime(200L, issuer);
        assertFalse(expiredDecision.allowed());
        assertEquals("EXPIRED_AT_DECISION_TIME", expiredDecision.reasonCode());
    }

    @Test
    void rejectsMissingWrongScopeAndReplayedStepUpToken() {
        PrivilegedSessionEntity session = PrivilegedSessionEntity.builder()
                .id(201L).eligibilityId(1L).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(PamScopeType.COMPANY).targetType(PamTargetType.ROLE)
                .canonicalIdentifier("COMPANY:COMPANY_ADMIN").accessMode(AccessMode.JIT_ELEVATION)
                .status(PamSessionStatus.APPROVED_AWAITING_STEP_UP).requestedDurationMinutes(60)
                .intentDigest("digest-201").version(0L).build();
        when(sessions.findByIdForUpdate(201L)).thenReturn(Optional.of(session));

        // Wrong scope
        when(stepUpRepo.findById("BAD-SCOPE")).thenReturn(Optional.of(StepUpAuthorizationEntity.builder()
                .authToken("BAD-SCOPE").userId(40L).operationScope("PAM_SESSION:999:other")
                .expiresAt(NOW.plusSeconds(300)).consumed(false).build()));
        assertThrows(AccessDeniedException.class, () ->
                service.activateWithStepUp(201L, new ActivatePrivilegedSessionRequest("BAD-SCOPE", 0L), issuer));

        // Already consumed (replay)
        when(stepUpRepo.findById("REPLAY")).thenReturn(Optional.of(StepUpAuthorizationEntity.builder()
                .authToken("REPLAY").userId(40L).operationScope("PAM_SESSION:201:digest-201")
                .expiresAt(NOW.plusSeconds(300)).consumed(true).build()));
        assertThrows(AccessDeniedException.class, () ->
                service.activateWithStepUp(201L, new ActivatePrivilegedSessionRequest("REPLAY", 0L), issuer));
    }

    @Test
    void failClosedBlocksActivationWhenCanonicalAuthorityUnavailable() {
        PrivilegedSessionEntity session = PrivilegedSessionEntity.builder()
                .id(202L).eligibilityId(1L).principalId(99L).requesterId(10L).tenantId(42L)
                .scopeType(PamScopeType.COMPANY).targetType(PamTargetType.ROLE)
                .canonicalIdentifier("COMPANY:COMPANY_ADMIN").accessMode(AccessMode.JIT_ELEVATION)
                .status(PamSessionStatus.APPROVED_AWAITING_STEP_UP).requestedDurationMinutes(60)
                .intentDigest("digest-202").version(0L).build();
        when(sessions.findByIdForUpdate(202L)).thenReturn(Optional.of(session));
        when(sessions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stepUpRepo.findById("TOK-202")).thenReturn(Optional.of(StepUpAuthorizationEntity.builder()
                .authToken("TOK-202").userId(40L).operationScope("PAM_SESSION:202:digest-202")
                .expiresAt(NOW.plusSeconds(300)).consumed(false).build()));
        activeUser(99L);
        activeMember(42L, 99L);
        when(roleRegistry.policy()).thenReturn(new RoleRegistryService().policy());
        when(permissionConstraints.policy()).thenReturn(new PermissionConstraintModels.Policy("1.0", false, false, false, List.of(), List.of()));
        when(governanceEnrollments.findAll()).thenReturn(List.of());
        when(grantAuthority.evaluate(any(), eq(issuer))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.DENY, "GRANT_AUTHORITY_UNAVAILABLE",
                List.of("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE"), NOW));

        PrivilegedSessionResponse blocked = service.activateWithStepUp(202L, new ActivatePrivilegedSessionRequest("TOK-202", 0L), issuer);
        assertEquals(PamSessionStatus.ACTIVATION_BLOCKED, blocked.status());
    }

    @Test
    void breakGlassRequiresIndependentEmergencyReviewerAndRevocationInvalidatesRefreshTokens() {
        PrivilegedSessionEntity bg = PrivilegedSessionEntity.builder()
                .id(203L).eligibilityId(1L).principalId(99L).requesterId(10L).issuerId(40L).tenantId(42L)
                .scopeType(PamScopeType.COMPANY).targetType(PamTargetType.ROLE)
                .canonicalIdentifier("COMPANY:COMPANY_ADMIN").accessMode(AccessMode.BREAK_GLASS)
                .status(PamSessionStatus.ACTIVE).reviewStatus(ReviewStatus.PENDING_REVIEW)
                .effectiveFrom(NOW.minusSeconds(60)).expiresAt(NOW.plusSeconds(1800))
                .incidentReference("INC-99").securityRevision(1L).version(1L).build();
        when(sessions.findByIdForUpdate(203L)).thenReturn(Optional.of(bg));
        when(sessions.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Issuer cannot review
        assertThrows(AccessDeniedException.class, () ->
                service.submitEmergencyReview(203L, new EmergencyReviewRequest(ReviewStatus.REVIEWED_APPROVED, "Self review", 1L), issuer));

        // Independent reviewer succeeds
        PrivilegedSessionResponse reviewed = service.submitEmergencyReview(203L,
                new EmergencyReviewRequest(ReviewStatus.REVIEWED_APPROVED, "Verified incident response", 1L), reviewer);
        assertEquals(ReviewStatus.REVIEWED_APPROVED, reviewed.reviewStatus());

        // Immediate revocation invalidates refresh tokens and bumps securityRevision
        PrivilegedSessionResponse revoked = service.revokeSession(203L, new RevokePrivilegedSessionRequest("Incident closed", 1L), reviewer);
        assertEquals(PamSessionStatus.REVOKED, revoked.status());
        verify(refreshTokenService).revokeAllUserTokens(eq(99L), anyString());
        verify(outboxEvents, atLeastOnce()).save(any());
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
                .validFrom(NOW.minusSeconds(3600)).validUntil(NOW.plusSeconds(86400)).build()));
        when(grantAuthority.evaluate(any(), eq(issuer))).thenReturn(new GrantAuthorityModels.GrantDecision(
                CanonicalSecurityContracts.DecisionOutcome.ALLOW, "VERIFIED", List.of(), NOW));
    }
}
