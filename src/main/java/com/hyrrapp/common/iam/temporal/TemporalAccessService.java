package com.hyrrapp.common.iam.temporal;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.*;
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
import com.hyrrapp.common.iam.accessrequest.AccessRequestEntity;
import com.hyrrapp.common.iam.accessrequest.AccessRequestRepository;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;

@Service
public class TemporalAccessService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 100;
    private static final String SCHEDULER_LOCK_KEY = "IAM_TEMPORAL_ACCESS_LIFECYCLE";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final TemporalAccessRequestRepository requests;
    private final TemporalAccessHistoryRepository history;
    private final TemporalAccessPolicy policy;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final PermissionConstraintService permissionConstraints;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository assignmentAudit;
    private final AccessRequestRepository accessRequests;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final NotificationService notificationService;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;
    private final String instanceId;

    @Autowired
    public TemporalAccessService(
            TemporalAccessRequestRepository requests,
            TemporalAccessHistoryRepository history,
            TemporalAccessPolicy policy,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            AccessRequestRepository accessRequests,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            NotificationService notificationService,
            TenantAuthorizationService tenantAuthorization) {
        this(requests, history, policy, users, companyMembers, governanceEnrollments, grantAuthority,
                roleRegistry, permissionRegistry, permissionConstraints, roleAssignments, permissionGrants,
                assignmentAudit, accessRequests, outboxEvents, scheduledLocks, notificationService,
                tenantAuthorization, Clock.systemUTC());
    }

    TemporalAccessService(
            TemporalAccessRequestRepository requests,
            TemporalAccessHistoryRepository history,
            TemporalAccessPolicy policy,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            AccessRequestRepository accessRequests,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            NotificationService notificationService,
            TenantAuthorizationService tenantAuthorization,
            Clock clock) {
        this.requests = requests;
        this.history = history;
        this.policy = policy;
        this.users = users;
        this.companyMembers = companyMembers;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.roleRegistry = roleRegistry;
        this.permissionRegistry = permissionRegistry;
        this.permissionConstraints = permissionConstraints;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.assignmentAudit = assignmentAudit;
        this.accessRequests = accessRequests;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.notificationService = notificationService;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = Objects.requireNonNull(clock);
        this.instanceId = "temporal-worker-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Transactional
    public TemporalAccessResponse createRequest(CreateTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<TemporalAccessRequestEntity> existing = requests.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                TemporalAccessRequestEntity found = existing.get();
                if (!found.getRequesterId().equals(actor.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toResponse(found, clock.instant());
            }
        }

        Instant now = clock.instant();
        policy.validateWindow(input.accessTier(), input.effectiveFrom(), input.expiresAt(), now);
        validateScopeAndActor(input.scopeType(), input.tenantId(), input.resourceType(), input.resourceId(),
                input.organizationUnit(), input.principalId(), actor, true);
        User target = activeUser(input.principalId());
        validateTargetMembership(input.scopeType(), input.tenantId(), target.getId());
        String canonical = validateCanonicalTarget(input.targetType(), input.canonicalIdentifier(), input.scopeType());
        validateLinkedAccessRequest(input.linkedAccessRequestId(), input.tenantId(), target.getId());

        GrantEffect effect = input.grantEffect() == null ? GrantEffect.ALLOW : input.grantEffect();
        boolean submit = input.submitImmediately() == null || input.submitImmediately();
        TemporalStatus initialStatus = submit ? TemporalStatus.PENDING_APPROVAL : TemporalStatus.DRAFT;

        TemporalAccessRequestEntity saved = requests.save(TemporalAccessRequestEntity.builder()
                .principalId(target.getId())
                .requesterId(actor.getId())
                .tenantId(input.tenantId())
                .scopeType(input.scopeType())
                .resourceType(normalize(input.resourceType()))
                .resourceId(normalize(input.resourceId()))
                .organizationUnit(normalize(input.organizationUnit()))
                .targetType(input.targetType())
                .canonicalIdentifier(canonical)
                .grantEffect(effect)
                .accessTier(input.accessTier())
                .requestKind(RequestKind.NEW)
                .linkedAccessRequestId(input.linkedAccessRequestId())
                .status(initialStatus)
                .effectiveFrom(input.effectiveFrom())
                .expiresAt(input.expiresAt())
                .justification(input.justification().trim())
                .idempotencyKey(idempotencyKey)
                .securityRevision(0L)
                .build());

        recordHistory(saved, null, initialStatus, "REQUEST_CREATED", actor.getId(), actor.getUsername(),
                "Created " + input.accessTier() + " temporary access request (" + canonical + ")");
        publishOutbox("iam.temporal-access.created", saved, actor.getId());
        return toResponse(saved, now);
    }

    @Transactional
    public TemporalAccessResponse approve(long id, ApproveTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        if (entity.getStatus() != TemporalStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending temporal access requests can be approved");
        }
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        if (actor.getId().equals(entity.getRequesterId()) || actor.getId().equals(entity.getPrincipalId())) {
            throw new AccessDeniedException("Independent approval is required; self-approval is forbidden");
        }

        Instant now = clock.instant();
        if (!entity.getExpiresAt().isAfter(now)) {
            TemporalStatus previous = entity.getStatus();
            entity.setStatus(TemporalStatus.EXPIRED);
            entity.setExpiredAt(now);
            entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            TemporalAccessRequestEntity saved = requests.save(entity);
            recordHistory(saved, previous, TemporalStatus.EXPIRED, "EXPIRED_BEFORE_APPROVAL",
                    actor.getId(), actor.getUsername(), "Validity window elapsed before approval");
            publishOutbox("iam.temporal-access.expired", saved, actor.getId());
            return toResponse(saved, now);
        }

        activeUser(entity.getPrincipalId());
        validateTargetMembership(entity.getScopeType(), entity.getTenantId(), entity.getPrincipalId());

        List<String> blockers = evaluateCanonicalAuthorityBlockers(entity, actor, now);
        if (!blockers.isEmpty()) {
            TemporalStatus previous = entity.getStatus();
            entity.setStatus(TemporalStatus.ACTIVATION_BLOCKED);
            entity.setApprovalReference(input.approvalReference().trim());
            entity.setApproverId(actor.getId());
            entity.setApprovedAt(now);
            entity.setSecurityRevision(entity.getSecurityRevision() + 1);
            TemporalAccessRequestEntity saved = requests.save(entity);
            recordHistory(saved, previous, TemporalStatus.ACTIVATION_BLOCKED, "ACTIVATION_BLOCKED",
                    actor.getId(), actor.getUsername(),
                    "Fail-closed: canonical authority unverified (" + String.join(", ", blockers) + ")");
            publishOutbox("iam.temporal-access.activation-blocked", saved, actor.getId());
            return toResponse(saved, now);
        }

        TemporalStatus nextStatus = policy.isWithinWindow(entity.getEffectiveFrom(), entity.getExpiresAt(), now)
                ? TemporalStatus.ACTIVE
                : TemporalStatus.SCHEDULED;
        TemporalStatus previous = entity.getStatus();
        entity.setStatus(nextStatus);
        entity.setApprovalReference(input.approvalReference().trim());
        entity.setApproverId(actor.getId());
        entity.setApprovedAt(now);
        if (nextStatus == TemporalStatus.ACTIVE) {
            entity.setActivatedAt(now);
        }
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        provisionUnderlyingAssignmentIfSupported(entity, actor, now, nextStatus == TemporalStatus.ACTIVE);
        TemporalAccessRequestEntity saved = requests.save(entity);

        String eventType = nextStatus == TemporalStatus.ACTIVE ? "APPROVED_AND_ACTIVATED" : "APPROVED_AND_SCHEDULED";
        recordHistory(saved, previous, nextStatus, eventType, actor.getId(), actor.getUsername(),
                input.justification() != null && !input.justification().isBlank()
                        ? input.justification().trim()
                        : "Approved (" + saved.getApprovalReference() + ")");
        publishOutbox(nextStatus == TemporalStatus.ACTIVE ? "iam.temporal-access.activated" : "iam.temporal-access.scheduled",
                saved, actor.getId());
        return toResponse(saved, now);
    }

    @Transactional
    public TemporalAccessResponse reject(long id, RejectTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        if (entity.getStatus() != TemporalStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending temporal access requests can be rejected");
        }
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        if (actor.getId().equals(entity.getRequesterId()) || actor.getId().equals(entity.getPrincipalId())) {
            throw new AccessDeniedException("Self-decision is not permitted");
        }

        Instant now = clock.instant();
        TemporalStatus previous = entity.getStatus();
        entity.setStatus(TemporalStatus.REJECTED);
        entity.setApproverId(actor.getId());
        entity.setApprovedAt(now);
        entity.setRevocationReason(input.reason().trim());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        TemporalAccessRequestEntity saved = requests.save(entity);
        recordHistory(saved, previous, TemporalStatus.REJECTED, "REQUEST_REJECTED",
                actor.getId(), actor.getUsername(), input.reason().trim());
        publishOutbox("iam.temporal-access.rejected", saved, actor.getId());
        return toResponse(saved, now);
    }

    @Transactional
    public TemporalAccessResponse requestRenewal(long parentId, RenewTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<TemporalAccessRequestEntity> existing = requests.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                TemporalAccessRequestEntity found = existing.get();
                if (!found.getRequesterId().equals(actor.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toResponse(found, clock.instant());
            }
        }

        TemporalAccessRequestEntity parent = requests.findById(parentId)
                .orElseThrow(() -> new BadRequestException("Parent temporal access request was not found"));
        if (!Set.of(TemporalStatus.ACTIVE, TemporalStatus.EXPIRING_SOON, TemporalStatus.SCHEDULED, TemporalStatus.EXPIRED)
                .contains(parent.getStatus())) {
            throw new BadRequestException("Only scheduled, active, expiring, or expired temporal access can be renewed or extended");
        }
        validateScopeAndActor(parent.getScopeType(), parent.getTenantId(), parent.getResourceType(),
                parent.getResourceId(), parent.getOrganizationUnit(), parent.getPrincipalId(), actor, false);

        Instant now = clock.instant();
        policy.validateWindow(parent.getAccessTier(), input.effectiveFrom(), input.expiresAt(), now);
        activeUser(parent.getPrincipalId());
        validateTargetMembership(parent.getScopeType(), parent.getTenantId(), parent.getPrincipalId());

        RequestKind kind = parent.getStatus() == TemporalStatus.EXPIRED ? RequestKind.RENEWAL : RequestKind.EXTENSION;
        TemporalAccessRequestEntity saved = requests.save(TemporalAccessRequestEntity.builder()
                .principalId(parent.getPrincipalId())
                .requesterId(actor.getId())
                .tenantId(parent.getTenantId())
                .scopeType(parent.getScopeType())
                .resourceType(parent.getResourceType())
                .resourceId(parent.getResourceId())
                .organizationUnit(parent.getOrganizationUnit())
                .targetType(parent.getTargetType())
                .canonicalIdentifier(parent.getCanonicalIdentifier())
                .grantEffect(parent.getGrantEffect())
                .accessTier(parent.getAccessTier())
                .requestKind(kind)
                .parentTemporalId(parent.getId())
                .linkedAccessRequestId(parent.getLinkedAccessRequestId())
                .status(TemporalStatus.PENDING_APPROVAL)
                .effectiveFrom(input.effectiveFrom())
                .expiresAt(input.expiresAt())
                .justification(input.justification().trim())
                .idempotencyKey(idempotencyKey)
                .securityRevision(0L)
                .build());

        recordHistory(saved, null, TemporalStatus.PENDING_APPROVAL, "RENEWAL_REQUESTED",
                actor.getId(), actor.getUsername(),
                kind + " requested for #" + parent.getId() + ": " + input.justification().trim());
        publishOutbox("iam.temporal-access.renewal-requested", saved, actor.getId());
        return toResponse(saved, now);
    }

    @Transactional
    public TemporalAccessResponse revoke(long id, RevokeTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        if (entity.getStatus() == TemporalStatus.REVOKED) {
            return toResponse(entity, clock.instant());
        }
        if (Set.of(TemporalStatus.EXPIRED, TemporalStatus.CANCELLED, TemporalStatus.REJECTED).contains(entity.getStatus())) {
            throw new BadRequestException("Terminal temporal access request cannot be revoked");
        }

        Instant now = clock.instant();
        TemporalStatus previous = entity.getStatus();
        entity.setStatus(TemporalStatus.REVOKED);
        entity.setRevokedAt(now);
        entity.setRevokedBy(actor.getId());
        entity.setRevocationReason(input.reason().trim());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        invalidateLinkedAssignment(entity, "REVOKED", actor.getUsername(), input.reason().trim(), now);
        TemporalAccessRequestEntity saved = requests.save(entity);

        recordHistory(saved, previous, TemporalStatus.REVOKED, "EARLY_REVOCATION",
                actor.getId(), actor.getUsername(), input.reason().trim());
        publishOutbox("iam.temporal-access.revoked", saved, actor.getId());
        return toResponse(saved, now);
    }

    @Transactional
    public TemporalAccessResponse cancel(long id, CancelTemporalAccessRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        boolean isRequesterOrBeneficiary = actor.getId().equals(entity.getRequesterId()) || actor.getId().equals(entity.getPrincipalId());
        if (!isRequesterOrBeneficiary) {
            authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        }
        if (!Set.of(TemporalStatus.DRAFT, TemporalStatus.PENDING_APPROVAL, TemporalStatus.SCHEDULED, TemporalStatus.ACTIVATION_BLOCKED)
                .contains(entity.getStatus())) {
            throw new BadRequestException("Only draft, pending, blocked, or scheduled temporal access can be cancelled");
        }

        Instant now = clock.instant();
        TemporalStatus previous = entity.getStatus();
        entity.setStatus(TemporalStatus.CANCELLED);
        entity.setCancelledAt(now);
        entity.setRevocationReason(input.reason().trim());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        invalidateLinkedAssignment(entity, "REVOKED", actor.getUsername(), "Cancelled: " + input.reason().trim(), now);
        TemporalAccessRequestEntity saved = requests.save(entity);

        recordHistory(saved, previous, TemporalStatus.CANCELLED, "REQUEST_CANCELLED",
                actor.getId(), actor.getUsername(), input.reason().trim());
        publishOutbox("iam.temporal-access.cancelled", saved, actor.getId());
        return toResponse(saved, now);
    }

    /**
     * Decision-time UTC evaluation independent of scheduler availability.
     * Enforces effectiveFrom <= now < expiresAt, active identity, membership, and canonical authority.
     */
    @Transactional(readOnly = true)
    public TemporalDecisionResponse evaluateAtDecisionTime(long id, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findById(id)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        authorizeReadItem(entity, actor);

        Instant now = clock.instant();
        if (Set.of(TemporalStatus.REVOKED, TemporalStatus.CANCELLED, TemporalStatus.REJECTED, TemporalStatus.EXPIRED, TemporalStatus.ACTIVATION_BLOCKED)
                .contains(entity.getStatus())) {
            return new TemporalDecisionResponse(entity.getId(), false, "STATUS_" + entity.getStatus().name(),
                    "Temporal access is not in an actionable state", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("STATUS_" + entity.getStatus().name()));
        }
        if (!Set.of(TemporalStatus.SCHEDULED, TemporalStatus.ACTIVE, TemporalStatus.EXPIRING_SOON).contains(entity.getStatus())) {
            return new TemporalDecisionResponse(entity.getId(), false, "NOT_APPROVED",
                    "Temporal access has not been approved and scheduled", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("NOT_APPROVED"));
        }
        if (now.isBefore(entity.getEffectiveFrom())) {
            return new TemporalDecisionResponse(entity.getId(), false, "BEFORE_EFFECTIVE_START",
                    "Temporal access has not reached effectiveFrom UTC timestamp", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("BEFORE_EFFECTIVE_START"));
        }
        if (!now.isBefore(entity.getExpiresAt())) {
            return new TemporalDecisionResponse(entity.getId(), false, "EXPIRED_AT_DECISION_TIME",
                    "Temporal access window has elapsed (independent of scheduler)", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("EXPIRED_AT_DECISION_TIME"));
        }
        Optional<User> target = users.findById(entity.getPrincipalId());
        if (target.isEmpty() || !target.get().isEnabled() || target.get().isDeleted()) {
            return new TemporalDecisionResponse(entity.getId(), false, "IDENTITY_INELIGIBLE",
                    "Target principal identity is disabled or deleted", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("IDENTITY_INELIGIBLE"));
        }
        if (entity.getScopeType() != TemporalScopeType.PLATFORM
                && companyMembers.findByCompanyIdAndUserId(entity.getTenantId(), entity.getPrincipalId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            return new TemporalDecisionResponse(entity.getId(), false, "MEMBERSHIP_INACTIVE",
                    "Target principal lacks active tenant membership", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("MEMBERSHIP_INACTIVE"));
        }

        List<String> blockers = evaluateCanonicalAuthorityBlockers(entity, actor, now);
        if (!blockers.isEmpty()) {
            return new TemporalDecisionResponse(entity.getId(), false, "CANONICAL_AUTHORITY_UNVERIFIED",
                    "Fail-closed: canonical authorization authority is not verified", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), blockers);
        }
        if (entity.getGrantEffect() == GrantEffect.DENY) {
            return new TemporalDecisionResponse(entity.getId(), false, "EXPLICIT_DENY",
                    "Explicit deny temporal grant takes precedence", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                    entity.getSecurityRevision(), List.of("EXPLICIT_DENY"));
        }
        return new TemporalDecisionResponse(entity.getId(), true, "ACTIVE_TEMPORAL_WINDOW",
                "Temporal access is within valid UTC window and verified", now, entity.getEffectiveFrom(), entity.getExpiresAt(),
                entity.getSecurityRevision(), List.of());
    }

    /**
     * Bounded, lock-protected lifecycle processing for scheduled activation, expiration, and reminders.
     */
    @Transactional
    public LifecycleBatchResult processScheduledLifecycle(Instant overrideNow) {
        Instant now = overrideNow == null ? clock.instant() : overrideNow;
        if (!acquireSchedulerLease(now)) {
            return new LifecycleBatchResult(false, 0, 0, 0, 0, now);
        }

        int activated = 0;
        int expired = 0;
        int reminders = 0;
        int blocked = 0;

        try {
            PageRequest batch = PageRequest.of(0, SCHEDULER_BATCH_SIZE);

            for (TemporalAccessRequestEntity due : requests.findDueForActivation(TemporalStatus.SCHEDULED, now, batch)) {
                if (!hasValidIdentityAndMembership(due)) {
                    due.setStatus(TemporalStatus.ACTIVATION_BLOCKED);
                    due.setSecurityRevision(due.getSecurityRevision() + 1);
                    requests.save(due);
                    recordHistory(due, TemporalStatus.SCHEDULED, TemporalStatus.ACTIVATION_BLOCKED,
                            "ACTIVATION_BLOCKED_IDENTITY", null, "SYSTEM_SCHEDULER",
                            "Principal identity or tenant membership became ineligible before activation");
                    publishOutbox("iam.temporal-access.activation-blocked", due, 0L);
                    blocked++;
                    continue;
                }
                due.setStatus(TemporalStatus.ACTIVE);
                due.setActivatedAt(now);
                due.setSecurityRevision(due.getSecurityRevision() + 1);
                activateLinkedAssignment(due, now);
                requests.save(due);
                recordHistory(due, TemporalStatus.SCHEDULED, TemporalStatus.ACTIVE,
                        "SCHEDULED_ACTIVATION", null, "SYSTEM_SCHEDULER", "Scheduled UTC window began");
                publishOutbox("iam.temporal-access.activated", due, 0L);
                activated++;
            }

            List<TemporalStatus> expirable = List.of(TemporalStatus.SCHEDULED, TemporalStatus.ACTIVE, TemporalStatus.EXPIRING_SOON);
            for (TemporalAccessRequestEntity due : requests.findDueForExpiration(expirable, now, batch)) {
                TemporalStatus previous = due.getStatus();
                due.setStatus(TemporalStatus.EXPIRED);
                due.setExpiredAt(now);
                due.setSecurityRevision(due.getSecurityRevision() + 1);
                invalidateLinkedAssignment(due, "EXPIRED", "SYSTEM_SCHEDULER", "Temporal access window elapsed", now);
                requests.save(due);
                recordHistory(due, previous, TemporalStatus.EXPIRED,
                        "AUTOMATIC_EXPIRATION", null, "SYSTEM_SCHEDULER", "Temporal access window expired at UTC boundary");
                publishOutbox("iam.temporal-access.expired", due, 0L);
                expired++;
            }

            Instant maxReminderHorizon = now.plus(TemporalAccessPolicy.REMINDER_LEAD_TIMES.get(AccessTier.STANDARD));
            for (TemporalAccessRequestEntity candidate : requests.findDueForReminder(TemporalStatus.ACTIVE, now, maxReminderHorizon, batch)) {
                Duration lead = policy.reminderLeadFor(candidate.getAccessTier());
                if (candidate.getExpiresAt().isAfter(now.plus(lead))) {
                    continue;
                }
                candidate.setStatus(TemporalStatus.EXPIRING_SOON);
                candidate.setReminderSentAt(now);
                requests.save(candidate);
                recordHistory(candidate, TemporalStatus.ACTIVE, TemporalStatus.EXPIRING_SOON,
                        "EXPIRATION_REMINDER_SENT", null, "SYSTEM_SCHEDULER",
                        "Expiration reminder queued (expires at " + candidate.getExpiresAt() + ")");
                publishOutbox("iam.temporal-access.expiring-soon", candidate, 0L);
                dispatchExpirationReminderNotification(candidate);
                reminders++;
            }
            completeSchedulerLease(now, "COMPLETED");
        } catch (RuntimeException ex) {
            completeSchedulerLease(now, "FAILED");
            throw ex;
        }
        return new LifecycleBatchResult(true, activated, expired, reminders, blocked, now);
    }

    @Transactional(readOnly = true)
    public TemporalAccessDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        Instant now = clock.instant();
        List<TemporalAccessResponse> expiringItems = (tenantId == null
                ? requests.findTop20ByStatusOrderByExpiresAtAscIdAsc(TemporalStatus.EXPIRING_SOON)
                : requests.findTop20ByTenantIdAndStatusOrderByExpiresAtAscIdAsc(tenantId, TemporalStatus.EXPIRING_SOON))
                .stream().map(item -> toResponse(item, now)).toList();

        DelegationAuthorityEvaluator delegationEvaluator = new DelegationAuthorityEvaluator();
        List<String> delegationBlockers = delegationEvaluator.activationBlockers(false, false);

        return new TemporalAccessDashboardResponse(
                countFor(tenantId, TemporalStatus.SCHEDULED),
                countFor(tenantId, TemporalStatus.ACTIVE),
                countFor(tenantId, TemporalStatus.EXPIRING_SOON),
                countFor(tenantId, TemporalStatus.PENDING_APPROVAL),
                countFor(tenantId, TemporalStatus.EXPIRED),
                countFor(tenantId, TemporalStatus.REVOKED),
                countFor(tenantId, TemporalStatus.ACTIVATION_BLOCKED),
                false,
                delegationBlockers,
                expiringItems
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<TemporalAccessResponse> list(Long tenantId, TemporalStatus status, AccessTier tier,
                                                     Long principalId, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        if (tenantId == null && !isGlobalAdmin(actor)) {
            if (principalId == null || !principalId.equals(actor.getId())) {
                throw new AccessDeniedException("Global temporal access listing requires platform administrator authority");
            }
        } else if (tenantId != null) {
            authorizeReadScope(tenantId, actor);
        }
        Instant now = clock.instant();
        Page<TemporalAccessRequestEntity> result = requests.findFiltered(
                tenantId, status, tier, principalId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, item -> toResponse(item, now));
    }

    @Transactional(readOnly = true)
    public List<TemporalAccessHistoryResponse> history(long temporalAccessId, UserPrincipal actor) {
        requireEligibleActor(actor);
        TemporalAccessRequestEntity entity = requests.findById(temporalAccessId)
                .orElseThrow(() -> new BadRequestException("Temporal access request was not found"));
        authorizeReadItem(entity, actor);
        return history.findByTemporalAccessIdOrderByCreatedAtDescIdDesc(temporalAccessId).stream()
                .map(h -> new TemporalAccessHistoryResponse(
                        h.getId(), h.getTemporalAccessId(), h.getPrincipalId(), h.getTenantId(),
                        h.getEventType(), h.getPreviousStatus(), h.getNewStatus(), h.getActorId(),
                        h.getActorUsername(), h.getDetails(), h.getSecurityRevision(),
                        h.getCorrelationId(), h.getCreatedAt()))
                .toList();
    }

    private long countFor(Long tenantId, TemporalStatus status) {
        return tenantId == null ? requests.countByStatus(status) : requests.countByTenantIdAndStatus(tenantId, status);
    }

    private List<String> evaluateCanonicalAuthorityBlockers(TemporalAccessRequestEntity entity, UserPrincipal actor, Instant now) {
        List<String> blockers = new ArrayList<>();
        if (entity.getTargetType() == TargetType.ROLE && !roleRegistry.policy().productionActivationEnabled()) {
            blockers.add("CANONICAL_ROLE_AUTHORITY_UNAVAILABLE");
        }
        if (entity.getTargetType() == TargetType.PERMISSION && !permissionRegistry.policy().productionActivationEnabled()) {
            blockers.add("CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE");
        }
        if (!permissionConstraints.policy().dependencyEnforcementEnabled()
                || !permissionConstraints.policy().conflictEnforcementEnabled()
                || !permissionConstraints.policy().denyEnforcementEnabled()) {
            blockers.add("PERMISSION_CONSTRAINT_AUTHORITY_UNAVAILABLE");
        }

        boolean hasActiveEnrollment = governanceEnrollments.findAll().stream().anyMatch(e ->
                e.getStatus() == GovernanceEnrollmentEntity.Status.ACTIVE
                        && (e.getPrincipalId().equals(actor.getId()) || e.getPrincipalId().equals(entity.getPrincipalId()))
                        && !now.isBefore(e.getValidFrom())
                        && (e.getValidUntil() == null || now.isBefore(e.getValidUntil()))
                        && ((entity.getScopeType() == TemporalScopeType.PLATFORM && e.getScopeType() == GovernanceEnrollmentEntity.ScopeType.PLATFORM)
                        || (entity.getScopeType() != TemporalScopeType.PLATFORM && Objects.equals(e.getTenantId(), entity.getTenantId()))));
        if (!hasActiveEnrollment) {
            blockers.add("GOVERNANCE_ENROLLMENT_REQUIRED");
        }

        AccessAssignmentModels.ScopeType boundaryScope = entity.getScopeType() == TemporalScopeType.PLATFORM
                ? AccessAssignmentModels.ScopeType.PLATFORM
                : AccessAssignmentModels.ScopeType.COMPANY;
        GrantAuthorityModels.Operation op = entity.getTargetType() == TargetType.ROLE
                ? GrantAuthorityModels.Operation.ASSIGN_ROLE
                : GrantAuthorityModels.Operation.ASSIGN_DIRECT_PERMISSION;
        GrantAuthorityModels.GrantDecision decision = grantAuthority.evaluate(new GrantAuthorityModels.GrantRequest(
                op, entity.getPrincipalId(), boundaryScope, entity.getTenantId(),
                entity.getTargetType() == TargetType.ROLE ? entity.getCanonicalIdentifier() : null,
                entity.getTargetType() == TargetType.PERMISSION ? entity.getCanonicalIdentifier() : null,
                "temporal-access-" + entity.getId()), actor);
        if (decision.outcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
            decision.failedPrerequisites().stream().filter(b -> !blockers.contains(b)).forEach(blockers::add);
        }
        return List.copyOf(blockers);
    }

    private void provisionUnderlyingAssignmentIfSupported(TemporalAccessRequestEntity entity, UserPrincipal actor, Instant now, boolean activeNow) {
        if (entity.getScopeType() != TemporalScopeType.PLATFORM && entity.getScopeType() != TemporalScopeType.COMPANY) {
            return;
        }
        AccessAssignmentModels.ScopeType scope = entity.getScopeType() == TemporalScopeType.PLATFORM
                ? AccessAssignmentModels.ScopeType.PLATFORM : AccessAssignmentModels.ScopeType.COMPANY;
        AccessAssignmentModels.AssignmentStatus status = activeNow
                ? AccessAssignmentModels.AssignmentStatus.ACTIVE : AccessAssignmentModels.AssignmentStatus.PENDING;

        if (entity.getTargetType() == TargetType.ROLE) {
            RoleAssignmentEntity saved = roleAssignments.save(RoleAssignmentEntity.builder()
                    .principalId(entity.getPrincipalId())
                    .canonicalRole(entity.getCanonicalIdentifier())
                    .scopeType(scope)
                    .tenantId(entity.getTenantId())
                    .source(AccessAssignmentModels.AssignmentSource.APPROVED_PROVISIONING)
                    .status(status)
                    .assignedBy(actor.getUsername())
                    .justification(entity.getJustification())
                    .effectiveAt(entity.getEffectiveFrom())
                    .expiresAt(entity.getExpiresAt())
                    .activatedAt(activeNow ? now : null)
                    .securityRevision(1L)
                    .build());
            entity.setLinkedRoleAssignmentId(saved.getId());
        } else {
            PermissionGrantEntity saved = permissionGrants.save(PermissionGrantEntity.builder()
                    .principalId(entity.getPrincipalId())
                    .canonicalPermission(entity.getCanonicalIdentifier())
                    .scopeType(scope)
                    .tenantId(entity.getTenantId())
                    .source(AccessAssignmentModels.AssignmentSource.APPROVED_PROVISIONING)
                    .effect(entity.getGrantEffect() == GrantEffect.DENY
                            ? AccessAssignmentModels.GrantEffect.DENY : AccessAssignmentModels.GrantEffect.ALLOW)
                    .status(status)
                    .grantedBy(actor.getUsername())
                    .justification(entity.getJustification())
                    .effectiveAt(entity.getEffectiveFrom())
                    .expiresAt(entity.getExpiresAt())
                    .activatedAt(activeNow ? now : null)
                    .securityRevision(1L)
                    .build());
            entity.setLinkedPermissionGrantId(saved.getId());
        }
    }

    private void activateLinkedAssignment(TemporalAccessRequestEntity entity, Instant now) {
        if (entity.getLinkedRoleAssignmentId() != null) {
            roleAssignments.findById(entity.getLinkedRoleAssignmentId()).ifPresent(a -> {
                if (a.getStatus() == AccessAssignmentModels.AssignmentStatus.PENDING) {
                    a.setStatus(AccessAssignmentModels.AssignmentStatus.ACTIVE);
                    a.setActivatedAt(now);
                    a.setSecurityRevision(a.getSecurityRevision() + 1);
                    roleAssignments.save(a);
                }
            });
        }
        if (entity.getLinkedPermissionGrantId() != null) {
            permissionGrants.findById(entity.getLinkedPermissionGrantId()).ifPresent(g -> {
                if (g.getStatus() == AccessAssignmentModels.AssignmentStatus.PENDING) {
                    g.setStatus(AccessAssignmentModels.AssignmentStatus.ACTIVE);
                    g.setActivatedAt(now);
                    g.setSecurityRevision(g.getSecurityRevision() + 1);
                    permissionGrants.save(g);
                }
            });
        }
    }

    private void invalidateLinkedAssignment(TemporalAccessRequestEntity entity, String targetStatus, String actorName, String reason, Instant now) {
        AccessAssignmentModels.AssignmentStatus nextStatus = "EXPIRED".equals(targetStatus)
                ? AccessAssignmentModels.AssignmentStatus.EXPIRED
                : AccessAssignmentModels.AssignmentStatus.REVOKED;

        if (entity.getLinkedRoleAssignmentId() != null) {
            roleAssignments.findById(entity.getLinkedRoleAssignmentId()).ifPresent(a -> {
                a.setStatus(nextStatus);
                if (nextStatus == AccessAssignmentModels.AssignmentStatus.EXPIRED) a.setExpiredAt(now);
                else a.setRevokedAt(now);
                a.setSecurityRevision(a.getSecurityRevision() + 1);
                roleAssignments.save(a);
                assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                        .targetType("ROLE").targetId(a.getId()).principalId(a.getPrincipalId())
                        .tenantId(a.getTenantId()).action(targetStatus).actor(actorName)
                        .details(reason).createdAt(now).build());
            });
        }
        if (entity.getLinkedPermissionGrantId() != null) {
            permissionGrants.findById(entity.getLinkedPermissionGrantId()).ifPresent(g -> {
                g.setStatus(nextStatus);
                if (nextStatus == AccessAssignmentModels.AssignmentStatus.EXPIRED) g.setExpiredAt(now);
                else g.setRevokedAt(now);
                g.setSecurityRevision(g.getSecurityRevision() + 1);
                permissionGrants.save(g);
                assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                        .targetType("PERMISSION").targetId(g.getId()).principalId(g.getPrincipalId())
                        .tenantId(g.getTenantId()).action(targetStatus).actor(actorName)
                        .details(reason).createdAt(now).build());
            });
        }
    }

    private boolean acquireSchedulerLease(Instant now) {
        ProcessingScheduledLockEntity lock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY)
                .orElseGet(() -> ProcessingScheduledLockEntity.builder()
                        .lockKey(SCHEDULER_LOCK_KEY)
                        .taskName("IAM Temporal Access Lifecycle Processor")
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
        if ("RUNNING".equals(lock.getLastExecutionStatus())
                && lock.getLockExpiresAt() != null
                && !lock.getLockExpiresAt().isAfter(now)) {
            lock.setMissedExecutionsCount((lock.getMissedExecutionsCount() == null ? 0 : lock.getMissedExecutionsCount()) + 1);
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

    private void dispatchExpirationReminderNotification(TemporalAccessRequestEntity entity) {
        users.findById(entity.getPrincipalId()).ifPresent(user -> {
            if (user.getEmail() == null || user.getEmail().isBlank()) return;
            try {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(user.getId())
                        .type(NotificationType.ROLE_ACTIVATED)
                        .title("Temporary access expiring soon")
                        .message("Your " + entity.getAccessTier() + " access (" + entity.getCanonicalIdentifier()
                                + ") expires at " + entity.getExpiresAt() + " UTC. Request renewal if still needed.")
                        .relatedResourceId(entity.getId())
                        .idempotencyKey("temporal-reminder-" + entity.getId() + "-" + entity.getSecurityRevision())
                        .build());
            } catch (RuntimeException ignored) {
                // Outbox event iam.temporal-access.expiring-soon remains durable even if in-app notification fails.
            }
        });
    }

    private void validateScopeAndActor(TemporalScopeType scopeType, Long tenantId, String resourceType,
                                       String resourceId, String orgUnit, Long principalId, UserPrincipal actor, boolean selfCheck) {
        if (scopeType == null) throw new BadRequestException("Scope type is required");
        if (scopeType == TemporalScopeType.PLATFORM) {
            if (tenantId != null) throw new BadRequestException("Platform temporal access cannot carry a tenantId");
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform temporal access is restricted to global administrators");
        } else {
            if (tenantId == null) throw new BadRequestException("Tenant ID is required for company, resource, or organization scope");
            tenantAuthorization.validateTenantAccess(tenantId, actor);
            if (!actor.getId().equals(principalId) && selfCheck) {
                tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
            }
        }
        if (scopeType == TemporalScopeType.RESOURCE && (normalize(resourceType) == null || normalize(resourceId) == null)) {
            throw new BadRequestException("Resource-scoped temporal access requires resourceType and resourceId");
        }
        if (scopeType == TemporalScopeType.ORGANIZATION && normalize(orgUnit) == null) {
            throw new BadRequestException("Organization-scoped temporal access requires organizationUnit");
        }
    }

    private User activeUser(Long principalId) {
        User target = users.findById(principalId).orElseThrow(() -> new BadRequestException("Target principal was not found"));
        if (!target.isEnabled() || target.isDeleted()) {
            throw new BadRequestException("Target principal is not active");
        }
        return target;
    }

    private void validateTargetMembership(TemporalScopeType scopeType, Long tenantId, Long principalId) {
        if (scopeType != TemporalScopeType.PLATFORM) {
            boolean activeMember = companyMembers.findByCompanyIdAndUserId(tenantId, principalId)
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent();
            if (!activeMember) {
                throw new BadRequestException("Target principal must hold active membership in the requested tenant");
            }
        }
    }

    private boolean hasValidIdentityAndMembership(TemporalAccessRequestEntity entity) {
        Optional<User> target = users.findById(entity.getPrincipalId());
        if (target.isEmpty() || !target.get().isEnabled() || target.get().isDeleted()) return false;
        if (entity.getScopeType() == TemporalScopeType.PLATFORM) return true;
        return companyMembers.findByCompanyIdAndUserId(entity.getTenantId(), entity.getPrincipalId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent();
    }

    private String validateCanonicalTarget(TargetType targetType, String identifier, TemporalScopeType scopeType) {
        String trimmed = identifier.trim();
        if (targetType == TargetType.ROLE) {
            String normalized = trimmed.toUpperCase(Locale.ROOT);
            RoleRegistryDtos.RoleDefinition def = roleRegistry.definitions().stream()
                    .filter(r -> r.canonicalId().equals(normalized))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("Unknown canonical role identifier"));
            if (scopeType == TemporalScopeType.PLATFORM && !def.canonicalId().startsWith("CORE_SYSTEM:")) {
                throw new BadRequestException("Platform temporal access requires a CORE_SYSTEM role");
            }
            if (scopeType != TemporalScopeType.PLATFORM && !def.canonicalId().startsWith("COMPANY:")) {
                throw new BadRequestException("Tenant-scoped temporal access requires a COMPANY role");
            }
            return def.canonicalId();
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        PermissionRegistryModels.PermissionDefinition def = permissionRegistry.definitions().stream()
                .filter(p -> p.canonicalId().equalsIgnoreCase(trimmed) || p.key().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Unknown canonical permission identifier"));
        PermissionRegistryModels.ScopeType requiredScope = scopeType == TemporalScopeType.PLATFORM
                ? PermissionRegistryModels.ScopeType.PLATFORM : PermissionRegistryModels.ScopeType.COMPANY;
        if (!def.scopes().contains(requiredScope)) {
            throw new BadRequestException("Permission is not valid for the requested scope");
        }
        return def.canonicalId();
    }

    private void validateLinkedAccessRequest(Long linkedId, Long tenantId, Long principalId) {
        if (linkedId == null) return;
        AccessRequestEntity linked = accessRequests.findById(linkedId)
                .orElseThrow(() -> new BadRequestException("Linked Module 41 access request was not found"));
        if (!Objects.equals(linked.getTenantId(), tenantId) || !Objects.equals(linked.getBeneficiaryId(), principalId)) {
            throw new BadRequestException("Linked Module 41 access request does not match tenant or beneficiary");
        }
    }

    private void authorizeAdminScope(TemporalScopeType scopeType, Long tenantId, UserPrincipal actor) {
        if (scopeType == TemporalScopeType.PLATFORM) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform temporal access governance is restricted");
        } else {
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
    }

    private void authorizeReadScope(Long tenantId, UserPrincipal actor) {
        if (tenantId == null) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform temporal access visibility is restricted");
        } else {
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
    }

    private void authorizeReadItem(TemporalAccessRequestEntity entity, UserPrincipal actor) {
        if (actor.getId().equals(entity.getRequesterId()) || actor.getId().equals(entity.getPrincipalId())) return;
        authorizeReadScope(entity.getTenantId(), actor);
    }

    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(
                Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN
        ).contains(actor.getRole());
    }

    private void requireEligibleActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }

    private void checkVersion(long current, Long expected) {
        if (expected == null || expected < 0) throw new BadRequestException("Expected version is required");
        if (current != expected) throw new BadRequestException("Temporal access record version is stale; reload and retry");
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void recordHistory(TemporalAccessRequestEntity entity, TemporalStatus previous, TemporalStatus next,
                               String eventType, Long actorId, String actorUsername, String details) {
        history.save(TemporalAccessHistoryEntity.builder()
                .temporalAccessId(entity.getId())
                .principalId(entity.getPrincipalId())
                .tenantId(entity.getTenantId())
                .eventType(eventType)
                .previousStatus(previous == null ? null : previous.name())
                .newStatus(next.name())
                .actorId(actorId)
                .actorUsername(actorUsername)
                .details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(entity.getSecurityRevision())
                .correlationId(MDC.get("correlationId"))
                .createdAt(clock.instant())
                .build());
    }

    private void publishOutbox(String eventType, TemporalAccessRequestEntity entity, long actorId) {
        String payload = "{\"temporalAccessId\":" + entity.getId()
                + ",\"principalId\":" + entity.getPrincipalId()
                + ",\"tenantId\":" + (entity.getTenantId() == null ? "null" : entity.getTenantId())
                + ",\"status\":\"" + entity.getStatus().name()
                + "\",\"securityRevision\":" + entity.getSecurityRevision()
                + ",\"actorId\":" + actorId + "}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("IAM_TEMPORAL_ACCESS")
                .aggregateId(entity.getId().toString())
                .payloadJson(payload)
                .status("PENDING")
                .createdAt(clock.instant())
                .build());
    }

    private TemporalAccessResponse toResponse(TemporalAccessRequestEntity e, Instant now) {
        boolean effective = Set.of(TemporalStatus.SCHEDULED, TemporalStatus.ACTIVE, TemporalStatus.EXPIRING_SOON)
                .contains(e.getStatus())
                && policy.isWithinWindow(e.getEffectiveFrom(), e.getExpiresAt(), now);
        return new TemporalAccessResponse(
                e.getId(), e.getPrincipalId(), e.getRequesterId(), e.getTenantId(), e.getScopeType(),
                e.getResourceType(), e.getResourceId(), e.getOrganizationUnit(), e.getTargetType(),
                e.getCanonicalIdentifier(), e.getGrantEffect(), e.getAccessTier(), e.getRequestKind(),
                e.getParentTemporalId(), e.getLinkedAccessRequestId(), e.getLinkedRoleAssignmentId(),
                e.getLinkedPermissionGrantId(), e.getStatus(), e.getEffectiveFrom(), e.getExpiresAt(),
                e.getJustification(), e.getApprovalReference(), e.getApproverId(), e.getApprovedAt(),
                e.getActivatedAt(), e.getRevokedAt(), e.getRevokedBy(), e.getRevocationReason(),
                e.getExpiredAt(), e.getCancelledAt(), e.getReminderSentAt(), e.getSecurityRevision(),
                e.getVersion(), e.getCreatedAt(), e.getUpdatedAt(), effective
        );
    }
}
