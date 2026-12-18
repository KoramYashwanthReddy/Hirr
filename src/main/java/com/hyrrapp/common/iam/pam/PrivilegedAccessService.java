package com.hyrrapp.common.iam.pam;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.entity.StepUpAuthorizationEntity;
import com.hyrrapp.common.iam.repository.StepUpAuthorizationRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;

@Service
public class PrivilegedAccessService {
    @org.springframework.beans.factory.annotation.Autowired private com.hyrrapp.common.iam.service.StepUpBinding stepBinding;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 100;
    private static final String SCHEDULER_LOCK_KEY = "IAM_PRIVILEGED_SESSION_EXPIRATION";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final PrivilegedEligibilityRepository eligibilities;
    private final PrivilegedSessionRepository sessions;
    private final PrivilegedApprovalRepository approvals;
    private final PrivilegedActivityHistoryRepository history;
    private final PrivilegedAccessPolicy policy;
    private final StepUpAuthorizationRepository stepUpRepo;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final PermissionConstraintService permissionConstraints;
    private final RefreshTokenService refreshTokenService;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final NotificationService notificationService;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;
    private final String instanceId;

    @Autowired
    public PrivilegedAccessService(
            PrivilegedEligibilityRepository eligibilities,
            PrivilegedSessionRepository sessions,
            PrivilegedApprovalRepository approvals,
            PrivilegedActivityHistoryRepository history,
            PrivilegedAccessPolicy policy,
            StepUpAuthorizationRepository stepUpRepo,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            RefreshTokenService refreshTokenService,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            NotificationService notificationService,
            TenantAuthorizationService tenantAuthorization) {
        this(eligibilities, sessions, approvals, history, policy, stepUpRepo, users, companyMembers,
                governanceEnrollments, grantAuthority, roleRegistry, permissionRegistry, permissionConstraints,
                refreshTokenService, outboxEvents, scheduledLocks, notificationService, tenantAuthorization,
                Clock.systemUTC());
    }

    PrivilegedAccessService(
            PrivilegedEligibilityRepository eligibilities,
            PrivilegedSessionRepository sessions,
            PrivilegedApprovalRepository approvals,
            PrivilegedActivityHistoryRepository history,
            PrivilegedAccessPolicy policy,
            StepUpAuthorizationRepository stepUpRepo,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            RefreshTokenService refreshTokenService,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            NotificationService notificationService,
            TenantAuthorizationService tenantAuthorization,
            Clock clock) {
        this.eligibilities = eligibilities;
        this.sessions = sessions;
        this.approvals = approvals;
        this.history = history;
        this.policy = policy;
        this.stepUpRepo = stepUpRepo;
        this.users = users;
        this.companyMembers = companyMembers;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.roleRegistry = roleRegistry;
        this.permissionRegistry = permissionRegistry;
        this.permissionConstraints = permissionConstraints;
        this.refreshTokenService = refreshTokenService;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.notificationService = notificationService;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = Objects.requireNonNull(clock);
        this.instanceId = "pam-worker-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Transactional
    public EligibilityResponse createEligibility(CreateEligibilityRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeAdminScope(input.scopeType(), input.tenantId(), actor);
        if (actor.getId().equals(input.principalId())) {
            throw new AccessDeniedException("Self-granting privileged eligibility is forbidden");
        }
        User target = activeUser(input.principalId());
        validateScopeFields(input.scopeType(), input.tenantId(), input.resourceType(), input.resourceId());
        validateTargetMembership(input.scopeType(), input.tenantId(), target.getId());
        policy.validateEligibilityDuration(input.allowedMode(), input.maxDurationMinutes());

        Instant now = clock.instant();
        if (input.validUntil() != null && !input.validUntil().isAfter(input.validFrom())) {
            throw new BadRequestException("Eligibility validUntil must be after validFrom");
        }
        String canonical = validateCanonicalTarget(input.targetType(), input.canonicalIdentifier(), input.scopeType());
        int quorum = Math.max(PrivilegedAccessPolicy.MIN_APPROVAL_QUORUM,
                input.requiredApprovers() == null ? PrivilegedAccessPolicy.MIN_APPROVAL_QUORUM : input.requiredApprovers());

        PrivilegedEligibilityEntity saved = eligibilities.save(PrivilegedEligibilityEntity.builder()
                .principalId(target.getId())
                .tenantId(input.tenantId())
                .scopeType(input.scopeType())
                .resourceType(normalize(input.resourceType()))
                .resourceId(normalize(input.resourceId()))
                .targetType(input.targetType())
                .canonicalIdentifier(canonical)
                .allowedMode(input.allowedMode())
                .maxDurationMinutes(input.maxDurationMinutes())
                .requiresStepUp(input.requiresStepUp() == null || input.requiresStepUp())
                .requiredApprovers(quorum)
                .requiresSecurityGovernance(input.requiresSecurityGovernance() == null || input.requiresSecurityGovernance())
                .status(EligibilityStatus.ACTIVE)
                .validFrom(input.validFrom())
                .validUntil(input.validUntil())
                .grantedBy(actor.getId())
                .approvalReference(input.approvalReference().trim())
                .justification(input.justification().trim())
                .build());

        recordHistory(null, saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "ELIGIBILITY_GRANTED", null, EligibilityStatus.ACTIVE.name(), actor.getId(), actor.getUsername(),
                "Privileged eligibility granted (does not grant active permissions): " + canonical, 0L);
        publishOutbox("iam.pam.eligibility-granted", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "ACTIVE", 0L, actor.getId());
        return toEligibilityResponse(saved);
    }

    @Transactional
    public EligibilityResponse revokeEligibility(long eligibilityId, RevokePrivilegedSessionRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        PrivilegedEligibilityEntity entity = eligibilities.findById(eligibilityId)
                .orElseThrow(() -> new BadRequestException("Privileged eligibility was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        EligibilityStatus previous = entity.getStatus();
        entity.setStatus(EligibilityStatus.REVOKED);
        PrivilegedEligibilityEntity saved = eligibilities.save(entity);
        recordHistory(null, saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "ELIGIBILITY_REVOKED", previous.name(), EligibilityStatus.REVOKED.name(),
                actor.getId(), actor.getUsername(), input.reason().trim(), 0L);
        publishOutbox("iam.pam.eligibility-revoked", saved.getId(), saved.getPrincipalId(), saved.getTenantId(), "REVOKED", 0L, actor.getId());
        return toEligibilityResponse(saved);
    }

    @Transactional
    public PrivilegedSessionResponse requestElevation(CreatePrivilegedSessionRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<PrivilegedSessionEntity> existing = sessions.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                PrivilegedSessionEntity found = existing.get();
                if (!found.getRequesterId().equals(actor.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toSessionResponse(found, clock.instant());
            }
        }

        PrivilegedEligibilityEntity eligibility = eligibilities.findById(input.eligibilityId())
                .orElseThrow(() -> new BadRequestException("Privileged eligibility was not found"));
        if (actor.getId().equals(eligibility.getPrincipalId())) {
            throw new AccessDeniedException("Canonical-person separation: requester cannot be the target principal");
        }
        authorizeAdminScope(eligibility.getScopeType(), eligibility.getTenantId(), actor);
        activeUser(eligibility.getPrincipalId());
        validateTargetMembership(eligibility.getScopeType(), eligibility.getTenantId(), eligibility.getPrincipalId());

        Instant now = clock.instant();
        policy.validateSessionRequest(input.accessMode(), input.requestedDurationMinutes(),
                input.incidentReference(), eligibility, now);

        String incident = normalize(input.incidentReference());
        String digest = sha256(eligibility.getId() + "|" + eligibility.getPrincipalId() + "|" + actor.getId()
                + "|" + input.accessMode() + "|" + input.requestedDurationMinutes()
                + "|" + eligibility.getCanonicalIdentifier() + "|" + incident);

        PrivilegedSessionEntity saved = sessions.save(PrivilegedSessionEntity.builder()
                .eligibilityId(eligibility.getId())
                .principalId(eligibility.getPrincipalId())
                .requesterId(actor.getId())
                .tenantId(eligibility.getTenantId())
                .scopeType(eligibility.getScopeType())
                .resourceType(eligibility.getResourceType())
                .resourceId(eligibility.getResourceId())
                .targetType(eligibility.getTargetType())
                .canonicalIdentifier(eligibility.getCanonicalIdentifier())
                .accessMode(input.accessMode())
                .status(PamSessionStatus.PENDING_APPROVAL)
                .requestedDurationMinutes(input.requestedDurationMinutes())
                .justification(input.justification().trim())
                .incidentReference(incident)
                .intentDigest(digest)
                .requiredApprovals(Math.max(PrivilegedAccessPolicy.MIN_APPROVAL_QUORUM, eligibility.getRequiredApprovers()))
                .securityGovernanceApproved(false)
                .reviewStatus(input.accessMode() == AccessMode.BREAK_GLASS ? ReviewStatus.PENDING_REVIEW : ReviewStatus.NOT_REQUIRED)
                .idempotencyKey(idempotencyKey)
                .securityRevision(0L)
                .build());

        recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                input.accessMode() == AccessMode.BREAK_GLASS ? "BREAK_GLASS_REQUESTED" : "JIT_ELEVATION_REQUESTED",
                null, PamSessionStatus.PENDING_APPROVAL.name(), actor.getId(), actor.getUsername(),
                saved.getJustification(), 0L);
        publishOutbox("iam.pam.session-requested", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                PamSessionStatus.PENDING_APPROVAL.name(), 0L, actor.getId());
        return toSessionResponse(saved, now);
    }

    @Transactional
    public PrivilegedSessionResponse submitApproval(long sessionId, ApprovalDecisionRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        PrivilegedSessionEntity session = sessions.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session request was not found"));
        checkVersion(session.getVersion(), input.expectedVersion());
        if (session.getStatus() != PamSessionStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Privileged session request is not pending approval");
        }
        authorizeAdminScope(session.getScopeType(), session.getTenantId(), actor);
        if (actor.getId().equals(session.getRequesterId()) || actor.getId().equals(session.getPrincipalId())) {
            throw new AccessDeniedException("Canonical-person separation: requester and target cannot approve");
        }
        if (approvals.existsBySessionIdAndApproverId(sessionId, actor.getId())) {
            throw new BadRequestException("Approver has already recorded a decision for this session");
        }

        Instant now = clock.instant();
        boolean isSecGov = isSecurityGovernanceActor(actor);
        approvals.save(PrivilegedApprovalEntity.builder()
                .sessionId(session.getId())
                .approverId(actor.getId())
                .approverRole(actor.getRole() != null ? actor.getRole().name() : "COMPANY_ADMIN")
                .securityGovernance(isSecGov)
                .decision(input.decision())
                .justification(input.justification().trim())
                .intentDigest(session.getIntentDigest())
                .decidedAt(now)
                .build());

        if (input.decision() == ApprovalDecision.REJECT) {
            PamSessionStatus previous = session.getStatus();
            session.setStatus(PamSessionStatus.REJECTED);
            session.setRevocationReason(input.justification().trim());
            session.setSecurityRevision(session.getSecurityRevision() + 1);
            PrivilegedSessionEntity saved = sessions.save(session);
            recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                    "APPROVAL_REJECTED", previous.name(), PamSessionStatus.REJECTED.name(),
                    actor.getId(), actor.getUsername(), input.justification().trim(), saved.getSecurityRevision());
            publishOutbox("iam.pam.session-rejected", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                    PamSessionStatus.REJECTED.name(), saved.getSecurityRevision(), actor.getId());
            return toSessionResponse(saved, now);
        }

        List<PrivilegedApprovalEntity> allApprovals = approvals.findBySessionIdOrderByDecidedAtAscIdAsc(sessionId);
        long approveCount = allApprovals.stream().filter(a -> a.getDecision() == ApprovalDecision.APPROVE).count();
        boolean secGovMet = allApprovals.stream().anyMatch(a -> a.getDecision() == ApprovalDecision.APPROVE && a.isSecurityGovernance());
        session.setSecurityGovernanceApproved(secGovMet);

        PrivilegedEligibilityEntity eligibility = eligibilities.findById(session.getEligibilityId()).orElse(null);
        boolean requiresSecGov = eligibility == null || eligibility.isRequiresSecurityGovernance();

        if (approveCount >= session.getRequiredApprovals() && (!requiresSecGov || secGovMet)) {
            session.setStatus(PamSessionStatus.APPROVED_AWAITING_STEP_UP);
            session.setSecurityRevision(session.getSecurityRevision() + 1);
            recordHistory(session.getId(), session.getEligibilityId(), session.getPrincipalId(), session.getTenantId(),
                    "QUORUM_APPROVED", PamSessionStatus.PENDING_APPROVAL.name(),
                    PamSessionStatus.APPROVED_AWAITING_STEP_UP.name(),
                    actor.getId(), actor.getUsername(), "Approval quorum and security governance satisfied", session.getSecurityRevision());
            publishOutbox("iam.pam.session-quorum-approved", session.getId(), session.getPrincipalId(), session.getTenantId(),
                    PamSessionStatus.APPROVED_AWAITING_STEP_UP.name(), session.getSecurityRevision(), actor.getId());
        } else {
            recordHistory(session.getId(), session.getEligibilityId(), session.getPrincipalId(), session.getTenantId(),
                    "APPROVAL_RECORDED", PamSessionStatus.PENDING_APPROVAL.name(),
                    PamSessionStatus.PENDING_APPROVAL.name(),
                    actor.getId(), actor.getUsername(),
                    "Recorded approval (" + approveCount + "/" + session.getRequiredApprovals() + ", secGov=" + secGovMet + ")",
                    session.getSecurityRevision());
        }
        PrivilegedSessionEntity saved = sessions.save(session);
        return toSessionResponse(saved, now);
    }

    @Transactional
    public PrivilegedSessionResponse activateWithStepUp(long sessionId, ActivatePrivilegedSessionRequest input, UserPrincipal issuer) {
        requireEligibleActor(issuer);
        PrivilegedSessionEntity session = sessions.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session request was not found"));
        checkVersion(session.getVersion(), input.expectedVersion());
        if (session.getStatus() != PamSessionStatus.APPROVED_AWAITING_STEP_UP) {
            throw new BadRequestException("Privileged session is not awaiting step-up activation");
        }
        authorizeAdminScope(session.getScopeType(), session.getTenantId(), issuer);
        if (issuer.getId().equals(session.getRequesterId()) || issuer.getId().equals(session.getPrincipalId())) {
            throw new AccessDeniedException("Canonical-person separation: issuer must be distinct from requester and target");
        }
        boolean issuerWasApprover = approvals.existsBySessionIdAndApproverId(sessionId, issuer.getId());
        if (issuerWasApprover) {
            throw new AccessDeniedException("Canonical-person separation: issuer cannot be one of the session approvers");
        }

        Instant now = clock.instant();
        String expectedScope = policy.expectedStepUpScope(session.getId(), session.getIntentDigest());
        StepUpAuthorizationEntity stepUp = stepUpRepo.findById(stepBinding == null ? input.stepUpToken().trim()
                : stepBinding.storageKey(input.stepUpToken().trim()))
                .orElseThrow(() -> new AccessDeniedException("Step-up authentication token was not found"));
        if (!issuer.getId().equals(stepUp.getUserId())) {
            throw new AccessDeniedException("Step-up token does not belong to the activating issuer");
        }
        if (!expectedScope.equals(stepUp.getOperationScope())) {
            throw new AccessDeniedException("Step-up token is not bound to this approved privileged access intent");
        }
        if (Boolean.TRUE.equals(stepUp.getConsumed()) || stepUp.getExpiresAt() == null || !stepUp.getExpiresAt().isAfter(now)) {
            throw new AccessDeniedException("Step-up authentication token is expired or already consumed");
        }
        stepUp.setConsumed(true);
        stepUp.setConsumedAt(now);
        stepUpRepo.save(stepUp);

        activeUser(session.getPrincipalId());
        validateTargetMembership(session.getScopeType(), session.getTenantId(), session.getPrincipalId());

        List<String> blockers = evaluateCanonicalAuthorityBlockers(session, issuer, now);
        if (!blockers.isEmpty()) {
            PamSessionStatus previous = session.getStatus();
            session.setStatus(PamSessionStatus.ACTIVATION_BLOCKED);
            session.setIssuerId(issuer.getId());
            session.setStepUpToken(stepUp.getAuthToken());
            session.setStepUpVerifiedAt(now);
            session.setSecurityRevision(session.getSecurityRevision() + 1);
            PrivilegedSessionEntity saved = sessions.save(session);
            recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                    "ACTIVATION_BLOCKED", previous.name(), PamSessionStatus.ACTIVATION_BLOCKED.name(),
                    issuer.getId(), issuer.getUsername(),
                    "Fail-closed: canonical authority unverified (" + String.join(", ", blockers) + ")",
                    saved.getSecurityRevision());
            publishOutbox("iam.pam.session-activation-blocked", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                    PamSessionStatus.ACTIVATION_BLOCKED.name(), saved.getSecurityRevision(), issuer.getId());
            return toSessionResponse(saved, now);
        }

        Instant expiresAt = now.plus(Duration.ofMinutes(session.getRequestedDurationMinutes()));
        PamSessionStatus previous = session.getStatus();
        session.setStatus(PamSessionStatus.ACTIVE);
        session.setIssuerId(issuer.getId());
        session.setStepUpToken(stepUp.getAuthToken());
        session.setStepUpVerifiedAt(now);
        session.setEffectiveFrom(now);
        session.setExpiresAt(expiresAt);
        session.setActivatedAt(now);
        session.setSecurityRevision(session.getSecurityRevision() + 1);
        PrivilegedSessionEntity saved = sessions.save(session);

        recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                saved.getAccessMode() == AccessMode.BREAK_GLASS ? "BREAK_GLASS_ACTIVATED" : "JIT_SESSION_ACTIVATED",
                previous.name(), PamSessionStatus.ACTIVE.name(), issuer.getId(), issuer.getUsername(),
                "Privileged session activated until " + expiresAt + " UTC", saved.getSecurityRevision());
        publishOutbox("iam.pam.session-activated", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                PamSessionStatus.ACTIVE.name(), saved.getSecurityRevision(), issuer.getId());
        if (saved.getAccessMode() == AccessMode.BREAK_GLASS) {
            dispatchBreakGlassAlert(saved);
        }
        return toSessionResponse(saved, now);
    }

    @Transactional
    public PrivilegedSessionResponse revokeSession(long sessionId, RevokePrivilegedSessionRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        PrivilegedSessionEntity session = sessions.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session was not found"));
        checkVersion(session.getVersion(), input.expectedVersion());
        authorizeAdminScope(session.getScopeType(), session.getTenantId(), actor);
        if (session.getStatus() == PamSessionStatus.REVOKED) {
            return toSessionResponse(session, clock.instant());
        }
        if (Set.of(PamSessionStatus.EXPIRED, PamSessionStatus.REJECTED, PamSessionStatus.CANCELLED).contains(session.getStatus())) {
            throw new BadRequestException("Terminal privileged session cannot be revoked");
        }

        Instant now = clock.instant();
        PamSessionStatus previous = session.getStatus();
        session.setStatus(PamSessionStatus.REVOKED);
        session.setRevokedAt(now);
        session.setRevokedBy(actor.getId());
        session.setRevocationReason(input.reason().trim());
        session.setSecurityRevision(session.getSecurityRevision() + 1);
        PrivilegedSessionEntity saved = sessions.save(session);

        try {
            refreshTokenService.revokeAllUserTokens(saved.getPrincipalId(), "PAM_SESSION_REVOKED");
        } catch (RuntimeException ignored) {
            // Session decision-time check + outbox invalidation remain authoritative.
        }

        recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                "SESSION_REVOKED", previous.name(), PamSessionStatus.REVOKED.name(),
                actor.getId(), actor.getUsername(), input.reason().trim(), saved.getSecurityRevision());
        publishOutbox("IAM_PRIVILEGED_SESSION_INVALIDATED", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                PamSessionStatus.REVOKED.name(), saved.getSecurityRevision(), actor.getId());
        return toSessionResponse(saved, now);
    }

    @Transactional
    public PrivilegedSessionResponse submitEmergencyReview(long sessionId, EmergencyReviewRequest input, UserPrincipal reviewer) {
        requireEligibleActor(reviewer);
        PrivilegedSessionEntity session = sessions.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session was not found"));
        checkVersion(session.getVersion(), input.expectedVersion());
        if (session.getAccessMode() != AccessMode.BREAK_GLASS) {
            throw new BadRequestException("Post-emergency review applies only to break-glass sessions");
        }
        if (input.reviewStatus() == ReviewStatus.NOT_REQUIRED || input.reviewStatus() == ReviewStatus.PENDING_REVIEW) {
            throw new BadRequestException("Review decision must transition to UNDER_INVESTIGATION, REVIEWED_APPROVED, or REVIEWED_FLAGGED");
        }
        authorizeAdminScope(session.getScopeType(), session.getTenantId(), reviewer);
        if (reviewer.getId().equals(session.getRequesterId())
                || reviewer.getId().equals(session.getPrincipalId())
                || reviewer.getId().equals(session.getIssuerId())
                || approvals.existsBySessionIdAndApproverId(sessionId, reviewer.getId())) {
            throw new AccessDeniedException("Independent post-emergency reviewer cannot be requester, target, issuer, or approver");
        }

        Instant now = clock.instant();
        session.setReviewStatus(input.reviewStatus());
        session.setReviewedBy(reviewer.getId());
        session.setReviewedAt(now);
        session.setReviewFindings(input.findings().trim());
        session.setSecurityRevision(session.getSecurityRevision() + 1);
        PrivilegedSessionEntity saved = sessions.save(session);

        recordHistory(saved.getId(), saved.getEligibilityId(), saved.getPrincipalId(), saved.getTenantId(),
                "EMERGENCY_REVIEW_" + input.reviewStatus().name(), saved.getStatus().name(), saved.getStatus().name(),
                reviewer.getId(), reviewer.getUsername(), input.findings().trim(), saved.getSecurityRevision());
        publishOutbox("iam.pam.emergency-reviewed", saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                input.reviewStatus().name(), saved.getSecurityRevision(), reviewer.getId());
        return toSessionResponse(saved, now);
    }

    /** Decision-time UTC check independent of scheduler availability. */
    @Transactional(readOnly = true)
    public PrivilegedDecisionResponse evaluateAtDecisionTime(long sessionId, UserPrincipal actor) {
        requireEligibleActor(actor);
        PrivilegedSessionEntity session = sessions.findById(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session was not found"));
        authorizeReadSession(session, actor);

        Instant now = clock.instant();
        if (session.getStatus() != PamSessionStatus.ACTIVE) {
            return new PrivilegedDecisionResponse(sessionId, false, "STATUS_" + session.getStatus().name(),
                    "Privileged session is not active", now, session.getEffectiveFrom(), session.getExpiresAt(),
                    session.getSecurityRevision(), List.of("STATUS_" + session.getStatus().name()));
        }
        if (!policy.isWithinWindow(session.getEffectiveFrom(), session.getExpiresAt(), now)) {
            return new PrivilegedDecisionResponse(sessionId, false, "EXPIRED_AT_DECISION_TIME",
                    "Privileged session window has elapsed (independent of scheduler)", now, session.getEffectiveFrom(), session.getExpiresAt(),
                    session.getSecurityRevision(), List.of("EXPIRED_AT_DECISION_TIME"));
        }
        Optional<User> target = users.findById(session.getPrincipalId());
        if (target.isEmpty() || !target.get().isEnabled() || target.get().isDeleted()) {
            return new PrivilegedDecisionResponse(sessionId, false, "IDENTITY_INELIGIBLE",
                    "Target principal identity is disabled or deleted", now, session.getEffectiveFrom(), session.getExpiresAt(),
                    session.getSecurityRevision(), List.of("IDENTITY_INELIGIBLE"));
        }
        if (session.getScopeType() != PamScopeType.PLATFORM
                && companyMembers.findByCompanyIdAndUserId(session.getTenantId(), session.getPrincipalId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            return new PrivilegedDecisionResponse(sessionId, false, "MEMBERSHIP_INACTIVE",
                    "Target principal lacks active tenant membership", now, session.getEffectiveFrom(), session.getExpiresAt(),
                    session.getSecurityRevision(), List.of("MEMBERSHIP_INACTIVE"));
        }
        List<String> blockers = evaluateCanonicalAuthorityBlockers(session, actor, now);
        if (!blockers.isEmpty()) {
            return new PrivilegedDecisionResponse(sessionId, false, "CANONICAL_AUTHORITY_UNVERIFIED",
                    "Fail-closed: canonical authority is unverified", now, session.getEffectiveFrom(), session.getExpiresAt(),
                    session.getSecurityRevision(), blockers);
        }
        return new PrivilegedDecisionResponse(sessionId, true, "ACTIVE_PRIVILEGED_SESSION",
                "Privileged session is active and verified", now, session.getEffectiveFrom(), session.getExpiresAt(),
                session.getSecurityRevision(), List.of());
    }

    @Transactional
    public int processScheduledExpiration(Instant overrideNow) {
        Instant now = overrideNow == null ? clock.instant() : overrideNow;
        if (!acquireSchedulerLease(now)) return 0;
        int expired = 0;
        try {
            for (PrivilegedSessionEntity due : sessions.findDueForExpiration(
                    PamSessionStatus.ACTIVE, now, PageRequest.of(0, SCHEDULER_BATCH_SIZE))) {
                due.setStatus(PamSessionStatus.EXPIRED);
                due.setExpiredAt(now);
                due.setSecurityRevision(due.getSecurityRevision() + 1);
                sessions.save(due);
                recordHistory(due.getId(), due.getEligibilityId(), due.getPrincipalId(), due.getTenantId(),
                        "SESSION_EXPIRED", PamSessionStatus.ACTIVE.name(), PamSessionStatus.EXPIRED.name(),
                        null, "SYSTEM_SCHEDULER", "Privileged session validity elapsed", due.getSecurityRevision());
                publishOutbox("IAM_PRIVILEGED_SESSION_INVALIDATED", due.getId(), due.getPrincipalId(), due.getTenantId(),
                        PamSessionStatus.EXPIRED.name(), due.getSecurityRevision(), 0L);
                expired++;
            }
            completeSchedulerLease(now, "COMPLETED");
        } catch (RuntimeException ex) {
            completeSchedulerLease(now, "FAILED");
            throw ex;
        }
        return expired;
    }

    @Transactional(readOnly = true)
    public PrivilegedDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        DelegationAuthorityEvaluator evaluator = new DelegationAuthorityEvaluator();
        return new PrivilegedDashboardResponse(
                tenantId == null ? eligibilities.countByStatus(EligibilityStatus.ACTIVE) : eligibilities.countByTenantIdAndStatus(tenantId, EligibilityStatus.ACTIVE),
                countSession(tenantId, PamSessionStatus.PENDING_APPROVAL),
                countSession(tenantId, PamSessionStatus.APPROVED_AWAITING_STEP_UP),
                countSession(tenantId, PamSessionStatus.ACTIVE),
                countSession(tenantId, PamSessionStatus.ACTIVATION_BLOCKED),
                tenantId == null ? sessions.countByAccessModeAndStatus(AccessMode.BREAK_GLASS, PamSessionStatus.ACTIVE)
                        : sessions.countByTenantIdAndAccessModeAndStatus(tenantId, AccessMode.BREAK_GLASS, PamSessionStatus.ACTIVE),
                tenantId == null ? sessions.countByAccessModeAndReviewStatusIn(AccessMode.BREAK_GLASS, List.of(ReviewStatus.PENDING_REVIEW, ReviewStatus.UNDER_INVESTIGATION))
                        : sessions.countByTenantIdAndAccessModeAndReviewStatusIn(tenantId, AccessMode.BREAK_GLASS, List.of(ReviewStatus.PENDING_REVIEW, ReviewStatus.UNDER_INVESTIGATION)),
                countSession(tenantId, PamSessionStatus.REVOKED),
                countSession(tenantId, PamSessionStatus.EXPIRED),
                false,
                evaluator.activationBlockers(false, false)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<EligibilityResponse> listEligibilities(Long tenantId, EligibilityStatus status, Long principalId,
                                                               int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        Page<PrivilegedEligibilityEntity> result = eligibilities.findFiltered(tenantId, status, principalId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, this::toEligibilityResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<PrivilegedSessionResponse> listSessions(Long tenantId, PamSessionStatus status, AccessMode mode,
                                                                Long principalId, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        Instant now = clock.instant();
        Page<PrivilegedSessionEntity> result = sessions.findFiltered(tenantId, status, mode, principalId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, s -> toSessionResponse(s, now));
    }

    @Transactional(readOnly = true)
    public List<PrivilegedActivityHistoryResponse> sessionHistory(long sessionId, UserPrincipal actor) {
        requireEligibleActor(actor);
        PrivilegedSessionEntity session = sessions.findById(sessionId)
                .orElseThrow(() -> new BadRequestException("Privileged session was not found"));
        authorizeReadSession(session, actor);
        return history.findBySessionIdOrderByCreatedAtDescIdDesc(sessionId).stream()
                .map(h -> new PrivilegedActivityHistoryResponse(
                        h.getId(), h.getSessionId(), h.getEligibilityId(), h.getPrincipalId(),
                        h.getTenantId(), h.getEventType(), h.getPreviousStatus(), h.getNewStatus(),
                        h.getActorId(), h.getActorUsername(), h.getDetails(), h.getSecurityRevision(),
                        h.getCorrelationId(), h.getCreatedAt()))
                .toList();
    }

    private long countSession(Long tenantId, PamSessionStatus status) {
        return tenantId == null ? sessions.countByStatus(status) : sessions.countByTenantIdAndStatus(tenantId, status);
    }

    private List<String> evaluateCanonicalAuthorityBlockers(PrivilegedSessionEntity session, UserPrincipal actor, Instant now) {
        List<String> blockers = new ArrayList<>();
        if (session.getTargetType() == PamTargetType.ROLE && !roleRegistry.policy().productionActivationEnabled()) {
            blockers.add("CANONICAL_ROLE_AUTHORITY_UNAVAILABLE");
        }
        if (session.getTargetType() == PamTargetType.PERMISSION && !permissionRegistry.policy().productionActivationEnabled()) {
            blockers.add("CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE");
        }
        if (!permissionConstraints.policy().dependencyEnforcementEnabled()
                || !permissionConstraints.policy().conflictEnforcementEnabled()
                || !permissionConstraints.policy().denyEnforcementEnabled()) {
            blockers.add("PERMISSION_CONSTRAINT_AUTHORITY_UNAVAILABLE");
        }
        boolean hasEnrollment = governanceEnrollments.findAll().stream().anyMatch(e ->
                e.getStatus() == GovernanceEnrollmentEntity.Status.ACTIVE
                        && (e.getPrincipalId().equals(actor.getId()) || e.getPrincipalId().equals(session.getPrincipalId()))
                        && !now.isBefore(e.getValidFrom())
                        && (e.getValidUntil() == null || now.isBefore(e.getValidUntil()))
                        && ((session.getScopeType() == PamScopeType.PLATFORM && e.getScopeType() == GovernanceEnrollmentEntity.ScopeType.PLATFORM)
                        || (session.getScopeType() != PamScopeType.PLATFORM && Objects.equals(e.getTenantId(), session.getTenantId()))));
        if (!hasEnrollment) {
            blockers.add("GOVERNANCE_ENROLLMENT_REQUIRED");
        }
        AccessAssignmentModels.ScopeType boundaryScope = session.getScopeType() == PamScopeType.PLATFORM
                ? AccessAssignmentModels.ScopeType.PLATFORM : AccessAssignmentModels.ScopeType.COMPANY;
        GrantAuthorityModels.Operation op = session.getTargetType() == PamTargetType.ROLE
                ? GrantAuthorityModels.Operation.ASSIGN_ROLE : GrantAuthorityModels.Operation.ASSIGN_DIRECT_PERMISSION;
        GrantAuthorityModels.GrantDecision decision = grantAuthority.evaluate(new GrantAuthorityModels.GrantRequest(
                op, session.getPrincipalId(), boundaryScope, session.getTenantId(),
                session.getTargetType() == PamTargetType.ROLE ? session.getCanonicalIdentifier() : null,
                session.getTargetType() == PamTargetType.PERMISSION ? session.getCanonicalIdentifier() : null,
                "pam-session-" + session.getId()), actor);
        if (decision.outcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
            decision.failedPrerequisites().stream().filter(b -> !blockers.contains(b)).forEach(blockers::add);
        }
        return List.copyOf(blockers);
    }

    private boolean acquireSchedulerLease(Instant now) {
        ProcessingScheduledLockEntity lock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY)
                .orElseGet(() -> ProcessingScheduledLockEntity.builder()
                        .lockKey(SCHEDULER_LOCK_KEY)
                        .taskName("IAM Privileged Session Expiration")
                        .lastExecutionStatus("IDLE")
                        .missedExecutionsCount(0)
                        .updatedAt(now)
                        .build());
        if ("RUNNING".equals(lock.getLastExecutionStatus())
                && lock.getLockExpiresAt() != null
                && lock.getLockExpiresAt().isAfter(now)
                && !instanceId.equals(lock.getLockedBy())) {
            return false;
        }
        lock.setLastExecutionStatus("RUNNING");
        lock.setLockedBy(instanceId);
        lock.setLastExecutionStart(now);
        lock.setLockExpiresAt(now.plus(LOCK_LEASE_DURATION));
        lock.setUpdatedAt(now);
        scheduledLocks.saveAndFlush(lock);
        return true;
    }

    private void completeSchedulerLease(Instant now, String status) {
        scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY).ifPresent(lock -> {
            lock.setLastExecutionStatus(status);
            lock.setLastExecutionEnd(now);
            lock.setLockExpiresAt(now);
            lock.setUpdatedAt(now);
            scheduledLocks.save(lock);
        });
    }

    private void dispatchBreakGlassAlert(PrivilegedSessionEntity session) {
        try {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(session.getPrincipalId())
                    .type(NotificationType.ROLE_ACTIVATED)
                    .title("Emergency break-glass session activated")
                    .message("Break-glass session #" + session.getId() + " (" + session.getCanonicalIdentifier()
                            + ") for incident " + session.getIncidentReference() + " expires at " + session.getExpiresAt() + " UTC.")
                    .relatedResourceId(session.getId())
                    .idempotencyKey("pam-breakglass-" + session.getId())
                    .build());
        } catch (RuntimeException ignored) { }
    }

    private void validateScopeFields(PamScopeType scope, Long tenantId, String resType, String resId) {
        if (scope == PamScopeType.PLATFORM && tenantId != null) throw new BadRequestException("Platform scope cannot carry tenantId");
        if (scope != PamScopeType.PLATFORM && tenantId == null) throw new BadRequestException("Tenant ID is required for company/resource scope");
        if (scope == PamScopeType.RESOURCE && (normalize(resType) == null || normalize(resId) == null)) {
            throw new BadRequestException("Resource scope requires resourceType and resourceId");
        }
    }

    private User activeUser(Long id) {
        User user = users.findById(id).orElseThrow(() -> new BadRequestException("Target principal was not found"));
        if (!user.isEnabled() || user.isDeleted()) throw new BadRequestException("Target principal is not active");
        return user;
    }

    private void validateTargetMembership(PamScopeType scope, Long tenantId, Long principalId) {
        if (scope != PamScopeType.PLATFORM && companyMembers.findByCompanyIdAndUserId(tenantId, principalId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            throw new BadRequestException("Target principal lacks active tenant membership");
        }
    }

    private String validateCanonicalTarget(PamTargetType targetType, String identifier, PamScopeType scopeType) {
        String trimmed = identifier.trim();
        if (targetType == PamTargetType.ROLE) {
            String normalized = trimmed.toUpperCase(Locale.ROOT);
            RoleRegistryDtos.RoleDefinition def = roleRegistry.definitions().stream()
                    .filter(r -> r.canonicalId().equals(normalized))
                    .findFirst().orElseThrow(() -> new BadRequestException("Unknown canonical role identifier"));
            if (scopeType == PamScopeType.PLATFORM && !def.canonicalId().startsWith("CORE_SYSTEM:")) {
                throw new BadRequestException("Platform eligibility requires a CORE_SYSTEM role");
            }
            if (scopeType != PamScopeType.PLATFORM && !def.canonicalId().startsWith("COMPANY:")) {
                throw new BadRequestException("Tenant eligibility requires a COMPANY role");
            }
            return def.canonicalId();
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        PermissionRegistryModels.PermissionDefinition def = permissionRegistry.definitions().stream()
                .filter(p -> p.canonicalId().equalsIgnoreCase(trimmed) || p.key().equals(normalized))
                .findFirst().orElseThrow(() -> new BadRequestException("Unknown canonical permission identifier"));
        return def.canonicalId();
    }

    private void authorizeAdminScope(PamScopeType scopeType, Long tenantId, UserPrincipal actor) {
        if (scopeType == PamScopeType.PLATFORM) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform privileged governance is restricted");
        } else {
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
    }

    private void authorizeReadScope(Long tenantId, UserPrincipal actor) {
        if (tenantId == null) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform privileged visibility is restricted");
        } else {
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
    }

    private void authorizeReadSession(PrivilegedSessionEntity s, UserPrincipal actor) {
        if (actor.getId().equals(s.getRequesterId()) || actor.getId().equals(s.getPrincipalId())) return;
        authorizeReadScope(s.getTenantId(), actor);
    }

    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(
                Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN
        ).contains(actor.getRole());
    }

    private boolean isSecurityGovernanceActor(UserPrincipal actor) {
        return actor != null && (actor.getRole() == Role.SECURITY_ADMIN || actor.getRole() == Role.SYSTEM_ADMIN || actor.getRole() == Role.SUPER_ADMIN);
    }

    private void requireEligibleActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }

    private void checkVersion(long current, Long expected) {
        if (expected == null || expected < 0) throw new BadRequestException("Expected version is required");
        if (current != expected) throw new BadRequestException("Privileged access record version is stale; reload and retry");
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String sha256(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private void recordHistory(Long sessionId, Long eligibilityId, Long principalId, Long tenantId,
                               String eventType, String previousStatus, String newStatus,
                               Long actorId, String actorUsername, String details, long rev) {
        history.save(PrivilegedActivityHistoryEntity.builder()
                .sessionId(sessionId)
                .eligibilityId(eligibilityId)
                .principalId(principalId)
                .tenantId(tenantId)
                .eventType(eventType)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .actorId(actorId)
                .actorUsername(actorUsername)
                .details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(rev)
                .correlationId(MDC.get("correlationId"))
                .createdAt(clock.instant())
                .build());
    }

    private void publishOutbox(String eventType, Long aggregateId, Long principalId, Long tenantId,
                               String status, long rev, long actorId) {
        String payload = "{\"aggregateId\":" + aggregateId + ",\"principalId\":" + principalId
                + ",\"tenantId\":" + (tenantId == null ? "null" : tenantId)
                + ",\"status\":\"" + status + "\",\"securityRevision\":" + rev + ",\"actorId\":" + actorId + "}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("IAM_PRIVILEGED_ACCESS")
                .aggregateId(String.valueOf(aggregateId))
                .payloadJson(payload)
                .status("PENDING")
                .createdAt(clock.instant())
                .build());
    }

    private EligibilityResponse toEligibilityResponse(PrivilegedEligibilityEntity e) {
        return new EligibilityResponse(
                e.getId(), e.getPrincipalId(), e.getTenantId(), e.getScopeType(), e.getResourceType(),
                e.getResourceId(), e.getTargetType(), e.getCanonicalIdentifier(), e.getAllowedMode(),
                e.getMaxDurationMinutes(), e.isRequiresStepUp(), e.getRequiredApprovers(),
                e.isRequiresSecurityGovernance(), e.getStatus(), e.getValidFrom(), e.getValidUntil(),
                e.getGrantedBy(), e.getApprovalReference(), e.getJustification(), e.getVersion(), e.getCreatedAt()
        );
    }

    private PrivilegedSessionResponse toSessionResponse(PrivilegedSessionEntity s, Instant now) {
        long remaining = (s.getStatus() == PamSessionStatus.ACTIVE && s.getExpiresAt() != null && s.getExpiresAt().isAfter(now))
                ? Duration.between(now, s.getExpiresAt()).getSeconds() : 0L;
        List<PrivilegedApprovalResponse> approvalDtos = approvals.findBySessionIdOrderByDecidedAtAscIdAsc(s.getId()).stream()
                .map(a -> new PrivilegedApprovalResponse(a.getId(), a.getSessionId(), a.getApproverId(),
                        a.getApproverRole(), a.isSecurityGovernance(), a.getDecision(), a.getJustification(), a.getDecidedAt()))
                .toList();
        int receivedApproveCount = (int) approvalDtos.stream().filter(a -> a.decision() == ApprovalDecision.APPROVE).count();
        return new PrivilegedSessionResponse(
                s.getId(), s.getEligibilityId(), s.getPrincipalId(), s.getRequesterId(), s.getIssuerId(),
                s.getTenantId(), s.getScopeType(), s.getResourceType(), s.getResourceId(), s.getTargetType(),
                s.getCanonicalIdentifier(), s.getAccessMode(), s.getStatus(), s.getRequestedDurationMinutes(),
                s.getEffectiveFrom(), s.getExpiresAt(), remaining, s.getJustification(), s.getIncidentReference(),
                s.getIntentDigest(), s.getRequiredApprovals(), receivedApproveCount, s.isSecurityGovernanceApproved(),
                s.getStepUpVerifiedAt(), s.getActivatedAt(), s.getRevokedAt(), s.getRevokedBy(),
                s.getRevocationReason(), s.getExpiredAt(), s.getReviewStatus(), s.getReviewedBy(),
                s.getReviewedAt(), s.getReviewFindings(), s.getSecurityRevision(), s.getVersion(),
                s.getCreatedAt(), approvalDtos
        );
    }
}
