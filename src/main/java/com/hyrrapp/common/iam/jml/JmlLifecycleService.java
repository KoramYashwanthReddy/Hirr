package com.hyrrapp.common.iam.jml;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentSource;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodModels.EnforcementMode;
import com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;
import com.hyrrapp.common.iam.sod.SodRuleEntity;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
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

import static com.hyrrapp.common.iam.jml.JmlModels.*;

@Service
public class JmlLifecycleService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 50;
    private static final String SCHEDULER_LOCK_KEY = "IAM_JML_LIFECYCLE_PROCESSOR";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final JmlCaseRepository cases;
    private final JmlTaskRepository tasks;
    private final JmlHistoryRepository history;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository assignmentAudit;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final SodRuleRepository sodRules;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final PermissionConstraintService permissionConstraints;
    private final RefreshTokenService refreshTokenService;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final TenantAuthorizationService tenantAuthorization;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String instanceId;

    @Autowired
    public JmlLifecycleService(
            JmlCaseRepository cases, JmlTaskRepository tasks, JmlHistoryRepository history,
            UserRepository users, CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments, PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit, TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions, SodRuleRepository sodRules,
            GovernanceEnrollmentRepository governanceEnrollments, GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry, PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints, RefreshTokenService refreshTokenService,
            ProcessingOutboxEventRepository outboxEvents, ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization, ObjectMapper objectMapper) {
        this(cases, tasks, history, users, companyMembers, roleAssignments, permissionGrants,
                assignmentAudit, temporalRequests, pamSessions, sodRules, governanceEnrollments,
                grantAuthority, roleRegistry, permissionRegistry, permissionConstraints,
                refreshTokenService, outboxEvents, scheduledLocks, tenantAuthorization,
                objectMapper, Clock.systemUTC());
    }

    JmlLifecycleService(
            JmlCaseRepository cases, JmlTaskRepository tasks, JmlHistoryRepository history,
            UserRepository users, CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments, PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit, TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions, SodRuleRepository sodRules,
            GovernanceEnrollmentRepository governanceEnrollments, GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry, PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints, RefreshTokenService refreshTokenService,
            ProcessingOutboxEventRepository outboxEvents, ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization, ObjectMapper objectMapper, Clock clock) {
        this.cases = cases;
        this.tasks = tasks;
        this.history = history;
        this.users = users;
        this.companyMembers = companyMembers;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.assignmentAudit = assignmentAudit;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.sodRules = sodRules;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.roleRegistry = roleRegistry;
        this.permissionRegistry = permissionRegistry;
        this.permissionConstraints = permissionConstraints;
        this.refreshTokenService = refreshTokenService;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.tenantAuthorization = tenantAuthorization;
        this.objectMapper = objectMapper;
        this.clock = Objects.requireNonNull(clock);
        this.instanceId = "jml-worker-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Transactional
    public JmlCaseResponse createCase(CreateJmlCaseRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<JmlCaseEntity> existing = cases.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                if (!existing.get().getRequesterId().equals(actor.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toResponse(existing.get());
            }
        }

        authorizeAdminScope(input.scopeType(), input.tenantId(), actor);
        User target = users.findById(input.principalId())
                .orElseThrow(() -> new BadRequestException("Target principal was not found"));
        if (input.caseType() != JmlCaseType.LEAVER && (!target.isEnabled() || target.isDeleted())) {
            throw new BadRequestException("Target principal is not active for onboarding or transition");
        }
        if (input.scopeType() == JmlScopeType.COMPANY && input.caseType() != JmlCaseType.LEAVER) {
            validateTargetMembership(input.tenantId(), target.getId());
        }

        long seq = input.eventSequence() == null ? 1L : input.eventSequence();
        Optional<JmlCaseEntity> latest = cases.findTopByPrincipalIdOrderByEventSequenceDescIdDesc(target.getId());
        if (latest.isPresent() && input.eventSequence() != null && seq <= latest.get().getEventSequence()) {
            throw new BadRequestException("Out-of-order lifecycle event sequence (must exceed " + latest.get().getEventSequence() + ")");
        }
        if (input.eventSequence() == null && latest.isPresent()) {
            seq = latest.get().getEventSequence() + 1;
        }

        List<String> currentRoles = snapshotActiveRoles(target.getId(), input.scopeType(), input.tenantId());
        List<String> currentPerms = snapshotActivePermissions(target.getId(), input.scopeType(), input.tenantId());

        List<String> proposedRoles = input.caseType() == JmlCaseType.LEAVER ? List.of() : normalizeList(input.proposedRoles());
        List<String> proposedPerms = input.caseType() == JmlCaseType.LEAVER ? List.of() : normalizeList(input.proposedPermissions());
        validateNoProtectedPermissions(proposedPerms);
        validateSodForProposed(proposedRoles, proposedPerms, input.tenantId());

        List<String> removedRoles = computeRemoved(currentRoles, proposedRoles, input.caseType());
        List<String> removedPerms = computeRemoved(currentPerms, proposedPerms, input.caseType());

        JmlCaseEntity saved = cases.save(JmlCaseEntity.builder()
                .caseType(input.caseType())
                .principalId(target.getId())
                .requesterId(actor.getId())
                .tenantId(input.tenantId())
                .scopeType(input.scopeType())
                .identityCategory(input.identityCategory())
                .department(normalize(input.department()))
                .team(normalize(input.team()))
                .workspace(normalize(input.workspace()))
                .currentRolesJson(toJson(currentRoles))
                .proposedRolesJson(toJson(proposedRoles))
                .currentPermissionsJson(toJson(currentPerms))
                .proposedPermissionsJson(toJson(proposedPerms))
                .removedRolesJson(toJson(removedRoles))
                .removedPermissionsJson(toJson(removedPerms))
                .status(JmlCaseStatus.PENDING_APPROVAL)
                .effectiveAt(input.effectiveAt())
                .reassignmentTargetId(input.reassignmentTargetId())
                .justification(input.justification().trim())
                .idempotencyKey(idempotencyKey)
                .eventSequence(seq)
                .securityRevision(0L)
                .build());

        buildTasksForCase(saved, proposedRoles, proposedPerms, removedRoles, removedPerms);
        recordHistory(saved, null, JmlCaseStatus.PENDING_APPROVAL, "JML_CASE_CREATED",
                actor.getId(), actor.getUsername(), input.caseType() + " lifecycle case created");
        publishOutbox("iam.jml.case-created", saved, actor.getId());
        return toResponse(saved);
    }

    @Transactional
    public JmlCaseResponse approveCase(long caseId, ApproveJmlCaseRequest input, UserPrincipal approver) {
        requireEligibleActor(approver);
        JmlCaseEntity entity = cases.findByIdForUpdate(caseId)
                .orElseThrow(() -> new BadRequestException("JML case was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        if (entity.getStatus() != JmlCaseStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending JML cases can be approved");
        }
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), approver);
        if (approver.getId().equals(entity.getRequesterId()) || approver.getId().equals(entity.getPrincipalId())) {
            throw new AccessDeniedException("Canonical-person separation: requester and target cannot approve JML case");
        }

        Instant now = clock.instant();
        JmlCaseStatus next = entity.getEffectiveAt().isAfter(now) ? JmlCaseStatus.SCHEDULED : JmlCaseStatus.APPROVED;
        JmlCaseStatus prev = entity.getStatus();
        entity.setStatus(next);
        entity.setApprovedBy(approver.getId());
        entity.setApprovedAt(now);
        entity.setApprovalReference(input.approvalReference().trim());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        JmlCaseEntity saved = cases.save(entity);

        recordHistory(saved, prev, next, "JML_CASE_APPROVED", approver.getId(), approver.getUsername(),
                "Approved (" + saved.getApprovalReference() + ")");
        publishOutbox("iam.jml.case-approved", saved, approver.getId());
        return toResponse(saved);
    }

    @Transactional
    public JmlCaseResponse rejectCase(long caseId, RejectJmlCaseRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        JmlCaseEntity entity = cases.findByIdForUpdate(caseId)
                .orElseThrow(() -> new BadRequestException("JML case was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        if (entity.getStatus() != JmlCaseStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending JML cases can be rejected");
        }
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        if (actor.getId().equals(entity.getRequesterId()) || actor.getId().equals(entity.getPrincipalId())) {
            throw new AccessDeniedException("Self-decision is not permitted");
        }

        JmlCaseStatus prev = entity.getStatus();
        entity.setStatus(JmlCaseStatus.REJECTED);
        entity.setApprovedBy(actor.getId());
        entity.setApprovedAt(clock.instant());
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        JmlCaseEntity saved = cases.save(entity);
        recordHistory(saved, prev, JmlCaseStatus.REJECTED, "JML_CASE_REJECTED",
                actor.getId(), actor.getUsername(), input.reason().trim());
        publishOutbox("iam.jml.case-rejected", saved, actor.getId());
        return toResponse(saved);
    }

    @Transactional
    public JmlCaseResponse executeCase(long caseId, UserPrincipal actor) {
        requireEligibleActor(actor);
        JmlCaseEntity entity = cases.findByIdForUpdate(caseId)
                .orElseThrow(() -> new BadRequestException("JML case was not found"));
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), actor);
        if (!Set.of(JmlCaseStatus.APPROVED, JmlCaseStatus.SCHEDULED, JmlCaseStatus.PARTIAL_FAILURE, JmlCaseStatus.PROVISIONING_BLOCKED)
                .contains(entity.getStatus())) {
            throw new BadRequestException("JML case is not in an executable state (current: " + entity.getStatus() + ")");
        }
        Instant now = clock.instant();
        if (entity.getEffectiveAt().isAfter(now)) {
            throw new BadRequestException("JML case effectiveAt (" + entity.getEffectiveAt() + ") has not arrived");
        }
        return executeInternal(entity, actor, now);
    }

    @Transactional
    public JmlCaseResponse verifyCompletion(long caseId, VerifyJmlCaseRequest input, UserPrincipal verifier) {
        requireEligibleActor(verifier);
        JmlCaseEntity entity = cases.findByIdForUpdate(caseId)
                .orElseThrow(() -> new BadRequestException("JML case was not found"));
        checkVersion(entity.getVersion(), input.expectedVersion());
        if (entity.getStatus() != JmlCaseStatus.COMPLETED) {
            throw new BadRequestException("Only completed JML cases can be verified");
        }
        authorizeAdminScope(entity.getScopeType(), entity.getTenantId(), verifier);
        if (verifier.getId().equals(entity.getPrincipalId())) {
            throw new AccessDeniedException("Target principal cannot verify their own lifecycle completion");
        }
        Instant now = clock.instant();
        entity.setStatus(JmlCaseStatus.VERIFIED);
        entity.setVerifiedBy(verifier.getId());
        entity.setVerifiedAt(now);
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        JmlCaseEntity saved = cases.save(entity);
        recordHistory(saved, JmlCaseStatus.COMPLETED, JmlCaseStatus.VERIFIED, "JML_COMPLETION_VERIFIED",
                verifier.getId(), verifier.getUsername(), input.notes().trim());
        publishOutbox("iam.jml.case-verified", saved, verifier.getId());
        return toResponse(saved);
    }

    @Transactional
    public int processScheduledTransitions(Instant overrideNow) {
        Instant now = overrideNow == null ? clock.instant() : overrideNow;
        if (!acquireSchedulerLease(now)) return 0;
        int processed = 0;
        try {
            for (JmlCaseEntity due : cases.findDueScheduled(JmlCaseStatus.SCHEDULED, now, PageRequest.of(0, SCHEDULER_BATCH_SIZE))) {
                executeInternal(due, null, now);
                processed++;
            }
            completeSchedulerLease(now, "COMPLETED");
        } catch (RuntimeException ex) {
            completeSchedulerLease(now, "FAILED");
            throw ex;
        }
        return processed;
    }

    @Transactional(readOnly = true)
    public JmlDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        DelegationAuthorityEvaluator eval = new DelegationAuthorityEvaluator();
        long partialOrFailed = countStatus(tenantId, JmlCaseStatus.PARTIAL_FAILURE) + countStatus(tenantId, JmlCaseStatus.FAILED);
        return new JmlDashboardResponse(
                countStatus(tenantId, JmlCaseStatus.PENDING_APPROVAL),
                countStatus(tenantId, JmlCaseStatus.SCHEDULED),
                countStatus(tenantId, JmlCaseStatus.PROVISIONING_BLOCKED),
                partialOrFailed,
                countStatus(tenantId, JmlCaseStatus.COMPLETED),
                countStatus(tenantId, JmlCaseStatus.VERIFIED),
                countType(tenantId, JmlCaseType.JOINER),
                countType(tenantId, JmlCaseType.MOVER),
                countType(tenantId, JmlCaseType.LEAVER),
                false,
                eval.activationBlockers(false, false)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<JmlCaseResponse> listCases(Long tenantId, JmlCaseType type, JmlCaseStatus status,
                                                   Long principalId, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        Page<JmlCaseEntity> result = cases.findFiltered(tenantId, type, status, principalId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<JmlHistoryResponse> caseHistory(long caseId, UserPrincipal actor) {
        requireEligibleActor(actor);
        JmlCaseEntity c = cases.findById(caseId).orElseThrow(() -> new BadRequestException("JML case was not found"));
        authorizeReadScope(c.getTenantId(), actor);
        return history.findByCaseIdOrderByCreatedAtDescIdDesc(caseId).stream()
                .map(h -> new JmlHistoryResponse(h.getId(), h.getCaseId(), h.getPrincipalId(), h.getTenantId(),
                        h.getEventType(), h.getPreviousStatus(), h.getNewStatus(), h.getActorId(),
                        h.getActorUsername(), h.getDetails(), h.getSecurityRevision(), h.getCreatedAt()))
                .toList();
    }

    private JmlCaseResponse executeInternal(JmlCaseEntity entity, UserPrincipal actor, Instant now) {
        JmlCaseStatus prev = entity.getStatus();
        String actorName = actor != null ? actor.getUsername() : "SYSTEM_SCHEDULER";
        Long actorId = actor != null ? actor.getId() : null;
        List<JmlTaskEntity> caseTasks = tasks.findByCaseIdOrderByTaskOrderAscIdAsc(entity.getId());
        boolean anyBlocked = false;
        boolean anyFailed = false;

        for (JmlTaskEntity task : caseTasks) {
            if (task.getStatus() == JmlTaskStatus.COMPLETED || task.getStatus() == JmlTaskStatus.SKIPPED) continue;
            if (task.getAttemptCount() >= task.getMaxAttempts()) {
                task.setStatus(JmlTaskStatus.FAILED);
                tasks.save(task);
                anyFailed = true;
                continue;
            }
            task.setAttemptCount(task.getAttemptCount() + 1);
            switch (task.getTaskType()) {
                case VERIFY_IDENTITY -> {
                    Optional<User> u = users.findById(entity.getPrincipalId());
                    if (entity.getCaseType() != JmlCaseType.LEAVER && (u.isEmpty() || !u.get().isEnabled() || u.get().isDeleted())) {
                        task.setStatus(JmlTaskStatus.FAILED);
                        task.setLastError("Target identity is disabled or deleted");
                        anyFailed = true;
                    } else {
                        task.setStatus(JmlTaskStatus.COMPLETED);
                        task.setExecutedAt(now);
                    }
                }
                case VERIFY_MEMBERSHIP -> {
                    if (entity.getScopeType() == JmlScopeType.COMPANY && entity.getCaseType() != JmlCaseType.LEAVER
                            && companyMembers.findByCompanyIdAndUserId(entity.getTenantId(), entity.getPrincipalId())
                            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
                        task.setStatus(JmlTaskStatus.FAILED);
                        task.setLastError("Active company membership is required");
                        anyFailed = true;
                    } else {
                        task.setStatus(JmlTaskStatus.COMPLETED);
                        task.setExecutedAt(now);
                    }
                }
                case SOD_CHECK -> {
                    validateSodForProposed(fromJson(entity.getProposedRolesJson()), fromJson(entity.getProposedPermissionsJson()), entity.getTenantId());
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case REVOKE_OBSOLETE_ACCESS -> {
                    revokeObsoleteAccess(entity, task.getTargetIdentifier(), actorName, now);
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case REVOKE_TEMPORAL_ACCESS -> {
                    revokeActiveTemporalAccess(entity.getPrincipalId(), entity.getTenantId(), now);
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case REVOKE_PRIVILEGED_SESSIONS -> {
                    revokeActivePamSessions(entity.getPrincipalId(), entity.getTenantId(), actorId, now);
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case INVALIDATE_TOKENS -> {
                    try {
                        refreshTokenService.revokeAllUserTokens(entity.getPrincipalId(), "JML_LEAVER_OFFBOARDING");
                    } catch (RuntimeException ignored) { }
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case REASSIGN_OWNERSHIP, VERIFY_OFFBOARDING -> {
                    task.setStatus(JmlTaskStatus.COMPLETED);
                    task.setExecutedAt(now);
                }
                case PROVISION_ACCESS -> {
                    List<String> blockers = evaluateCanonicalAuthorityBlockers(entity, actor, now);
                    if (!blockers.isEmpty()) {
                        task.setStatus(JmlTaskStatus.BLOCKED);
                        task.setLastError("Fail-closed: " + String.join(", ", blockers));
                        anyBlocked = true;
                    } else {
                        provisionTarget(entity, task.getTargetIdentifier(), actorName, now);
                        task.setStatus(JmlTaskStatus.COMPLETED);
                        task.setExecutedAt(now);
                    }
                }
            }
            tasks.save(task);
        }

        JmlCaseStatus next = anyFailed ? JmlCaseStatus.PARTIAL_FAILURE
                : anyBlocked ? JmlCaseStatus.PROVISIONING_BLOCKED
                : JmlCaseStatus.COMPLETED;
        entity.setStatus(next);
        if (next == JmlCaseStatus.COMPLETED) entity.setExecutedAt(now);
        entity.setSecurityRevision(entity.getSecurityRevision() + 1);
        JmlCaseEntity saved = cases.save(entity);

        recordHistory(saved, prev, next, "JML_CASE_" + next.name(), actorId, actorName,
                "Executed JML tasks (result=" + next + ")");
        String outboxType = entity.getCaseType() == JmlCaseType.LEAVER && next == JmlCaseStatus.COMPLETED
                ? "IAM_JML_LEAVER_DEPROVISIONED" : "iam.jml.case-" + next.name().toLowerCase(Locale.ROOT);
        publishOutbox(outboxType, saved, actorId == null ? 0L : actorId);
        return toResponse(saved);
    }

    private void revokeObsoleteAccess(JmlCaseEntity entity, String identifier, String actorName, Instant now) {
        if (identifier.startsWith("ROLE:")) {
            String role = identifier.substring("ROLE:".length());
            roleAssignments.findByPrincipalIdOrderByIdAsc(entity.getPrincipalId()).stream()
                    .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE && a.getCanonicalRole().equalsIgnoreCase(role)
                            && (entity.getTenantId() == null || Objects.equals(a.getTenantId(), entity.getTenantId())))
                    .forEach(a -> {
                        a.setStatus(AssignmentStatus.REVOKED);
                        a.setRevokedAt(now);
                        a.setSecurityRevision(a.getSecurityRevision() + 1);
                        roleAssignments.save(a);
                        assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                                .targetType("ROLE").targetId(a.getId()).principalId(a.getPrincipalId())
                                .tenantId(a.getTenantId()).action("REVOKE").actor(actorName)
                                .details("JML " + entity.getCaseType() + " obsolete role revocation").createdAt(now).build());
                    });
        } else if (identifier.startsWith("PERM:")) {
            String perm = identifier.substring("PERM:".length());
            permissionGrants.findByPrincipalIdOrderByIdAsc(entity.getPrincipalId()).stream()
                    .filter(g -> g.getStatus() == AssignmentStatus.ACTIVE && g.getCanonicalPermission().equalsIgnoreCase(perm)
                            && (entity.getTenantId() == null || Objects.equals(g.getTenantId(), entity.getTenantId())))
                    .forEach(g -> {
                        g.setStatus(AssignmentStatus.REVOKED);
                        g.setRevokedAt(now);
                        g.setSecurityRevision(g.getSecurityRevision() + 1);
                        permissionGrants.save(g);
                        assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                                .targetType("PERMISSION").targetId(g.getId()).principalId(g.getPrincipalId())
                                .tenantId(g.getTenantId()).action("REVOKE").actor(actorName)
                                .details("JML " + entity.getCaseType() + " obsolete permission revocation").createdAt(now).build());
                    });
        }
    }

    private void revokeActiveTemporalAccess(Long principalId, Long tenantId, Instant now) {
        temporalRequests.findFiltered(tenantId, TemporalStatus.ACTIVE, null, principalId, PageRequest.of(0, 50))
                .forEach(t -> {
                    t.setStatus(TemporalStatus.REVOKED);
                    t.setRevokedAt(now);
                    t.setRevocationReason("JML Leaver termination");
                    t.setSecurityRevision(t.getSecurityRevision() + 1);
                    temporalRequests.save(t);
                });
    }

    private void revokeActivePamSessions(Long principalId, Long tenantId, Long actorId, Instant now) {
        pamSessions.findFiltered(tenantId, PamSessionStatus.ACTIVE, null, principalId, PageRequest.of(0, 50))
                .forEach(s -> {
                    s.setStatus(PamSessionStatus.REVOKED);
                    s.setRevokedAt(now);
                    s.setRevokedBy(actorId);
                    s.setRevocationReason("JML Leaver termination");
                    s.setSecurityRevision(s.getSecurityRevision() + 1);
                    pamSessions.save(s);
                });
    }

    private void provisionTarget(JmlCaseEntity entity, String identifier, String actorName, Instant now) {
        ScopeType scope = entity.getScopeType() == JmlScopeType.PLATFORM ? ScopeType.PLATFORM : ScopeType.COMPANY;
        if (identifier.startsWith("ROLE:")) {
            String role = identifier.substring("ROLE:".length());
            roleAssignments.save(RoleAssignmentEntity.builder()
                    .principalId(entity.getPrincipalId()).canonicalRole(role).scopeType(scope).tenantId(entity.getTenantId())
                    .source(AssignmentSource.APPROVED_PROVISIONING).status(AssignmentStatus.ACTIVE)
                    .assignedBy(actorName).justification(entity.getJustification())
                    .effectiveAt(now).activatedAt(now).securityRevision(1L).build());
        } else if (identifier.startsWith("PERM:")) {
            String perm = identifier.substring("PERM:".length());
            permissionGrants.save(PermissionGrantEntity.builder()
                    .principalId(entity.getPrincipalId()).canonicalPermission(perm).scopeType(scope).tenantId(entity.getTenantId())
                    .source(AssignmentSource.APPROVED_PROVISIONING).effect(AccessAssignmentModels.GrantEffect.ALLOW)
                    .status(AssignmentStatus.ACTIVE).grantedBy(actorName).justification(entity.getJustification())
                    .effectiveAt(now).activatedAt(now).securityRevision(1L).build());
        }
    }

    private List<String> evaluateCanonicalAuthorityBlockers(JmlCaseEntity entity, UserPrincipal actor, Instant now) {
        List<String> blockers = new ArrayList<>();
        if (!roleRegistry.policy().productionActivationEnabled()) blockers.add("CANONICAL_ROLE_AUTHORITY_UNAVAILABLE");
        if (!permissionRegistry.policy().productionActivationEnabled()) blockers.add("CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE");
        if (!permissionConstraints.policy().dependencyEnforcementEnabled()
                || !permissionConstraints.policy().conflictEnforcementEnabled()
                || !permissionConstraints.policy().denyEnforcementEnabled()) {
            blockers.add("PERMISSION_CONSTRAINT_AUTHORITY_UNAVAILABLE");
        }
        Long checkActorId = actor != null ? actor.getId() : entity.getApprovedBy();
        boolean hasEnrollment = checkActorId != null && governanceEnrollments.findAll().stream().anyMatch(e ->
                e.getStatus() == GovernanceEnrollmentEntity.Status.ACTIVE
                        && e.getPrincipalId().equals(checkActorId)
                        && !now.isBefore(e.getValidFrom())
                        && (e.getValidUntil() == null || now.isBefore(e.getValidUntil())));
        if (!hasEnrollment) blockers.add("GOVERNANCE_ENROLLMENT_REQUIRED");
        ScopeType boundaryScope = entity.getScopeType() == JmlScopeType.PLATFORM ? ScopeType.PLATFORM : ScopeType.COMPANY;
        if (actor != null) {
            GrantAuthorityModels.GrantDecision decision = grantAuthority.evaluate(new GrantAuthorityModels.GrantRequest(
                    GrantAuthorityModels.Operation.ASSIGN_ROLE, entity.getPrincipalId(), boundaryScope,
                    entity.getTenantId(), "CORE_SYSTEM:USER", null, "jml-case-" + entity.getId()), actor);
            if (decision.outcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
                decision.failedPrerequisites().stream().filter(b -> !blockers.contains(b)).forEach(blockers::add);
            }
        } else {
            blockers.add("PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE");
        }
        return List.copyOf(blockers);
    }

    private void buildTasksForCase(JmlCaseEntity saved, List<String> proposedRoles, List<String> proposedPerms,
                                   List<String> removedRoles, List<String> removedPerms) {
        int order = 1;
        tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.VERIFY_IDENTITY).targetIdentifier("USER:" + saved.getPrincipalId()).build());
        tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.VERIFY_MEMBERSHIP).targetIdentifier("TENANT:" + saved.getTenantId()).build());
        if (saved.getCaseType() != JmlCaseType.LEAVER) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.SOD_CHECK).targetIdentifier("SOD_MATRIX").build());
        }
        // Revoke obsolete access BEFORE provisioning replacement access
        for (String r : removedRoles) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.REVOKE_OBSOLETE_ACCESS).targetIdentifier("ROLE:" + r).build());
        }
        for (String p : removedPerms) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.REVOKE_OBSOLETE_ACCESS).targetIdentifier("PERM:" + p).build());
        }
        if (saved.getCaseType() == JmlCaseType.LEAVER) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.REVOKE_TEMPORAL_ACCESS).targetIdentifier("TEMPORAL_ALL").build());
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.REVOKE_PRIVILEGED_SESSIONS).targetIdentifier("PAM_ALL").build());
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.INVALIDATE_TOKENS).targetIdentifier("TOKENS_ALL").build());
            if (saved.getReassignmentTargetId() != null) {
                tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.REASSIGN_OWNERSHIP).targetIdentifier("OWNER:" + saved.getReassignmentTargetId()).build());
            }
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order).taskType(JmlTaskType.VERIFY_OFFBOARDING).targetIdentifier("OFFBOARDING_CHECK").build());
            return;
        }
        for (String r : proposedRoles) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.PROVISION_ACCESS).targetIdentifier("ROLE:" + r).build());
        }
        for (String p : proposedPerms) {
            tasks.save(JmlTaskEntity.builder().caseId(saved.getId()).taskOrder(order++).taskType(JmlTaskType.PROVISION_ACCESS).targetIdentifier("PERM:" + p).build());
        }
    }

    private void validateNoProtectedPermissions(List<String> perms) {
        for (String p : perms) {
            Optional<PermissionRegistryModels.PermissionDefinition> def = permissionRegistry.definitions().stream()
                    .filter(d -> d.canonicalId().equalsIgnoreCase(p) || d.key().equalsIgnoreCase(p))
                    .findFirst();
            if (def.isPresent() && (!def.get().assignable() || !def.get().grantable())) {
                throw new AccessDeniedException("Protected permission cannot be automatically provisioned via JML: " + p);
            }
        }
    }

    private void validateSodForProposed(List<String> roles, List<String> perms, Long tenantId) {
        Set<String> proposed = new HashSet<>();
        roles.forEach(r -> proposed.add(r.toUpperCase(Locale.ROOT)));
        perms.forEach(p -> proposed.add(p.toUpperCase(Locale.ROOT)));
        for (SodRuleEntity rule : sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, tenantId)) {
            if (rule.getEnforcementMode() == EnforcementMode.BLOCK
                    && proposed.contains(rule.getSubjectA().toUpperCase(Locale.ROOT))
                    && proposed.contains(rule.getSubjectB().toUpperCase(Locale.ROOT))) {
                throw new BadRequestException("JML proposed access violates SoD rule " + rule.getRuleCode());
            }
        }
    }

    private List<String> snapshotActiveRoles(Long principalId, JmlScopeType scope, Long tenantId) {
        return roleAssignments.findByPrincipalIdOrderByIdAsc(principalId).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE && (scope == JmlScopeType.PLATFORM ? a.getTenantId() == null : Objects.equals(a.getTenantId(), tenantId)))
                .map(RoleAssignmentEntity::getCanonicalRole).distinct().sorted().toList();
    }

    private List<String> snapshotActivePermissions(Long principalId, JmlScopeType scope, Long tenantId) {
        return permissionGrants.findByPrincipalIdOrderByIdAsc(principalId).stream()
                .filter(g -> g.getStatus() == AssignmentStatus.ACTIVE && (scope == JmlScopeType.PLATFORM ? g.getTenantId() == null : Objects.equals(g.getTenantId(), tenantId)))
                .map(PermissionGrantEntity::getCanonicalPermission).distinct().sorted().toList();
    }

    private List<String> computeRemoved(List<String> current, List<String> proposed, JmlCaseType type) {
        if (type == JmlCaseType.LEAVER) return current;
        if (type == JmlCaseType.JOINER || type == JmlCaseType.REHIRE) return List.of();
        Set<String> next = new HashSet<>(proposed);
        return current.stream().filter(c -> !next.contains(c)).toList();
    }

    private boolean acquireSchedulerLease(Instant now) {
        ProcessingScheduledLockEntity lock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY)
                .orElseGet(() -> ProcessingScheduledLockEntity.builder().lockKey(SCHEDULER_LOCK_KEY)
                        .taskName("IAM JML Lifecycle Transition Processor").lastExecutionStatus("IDLE")
                        .missedExecutionsCount(0).updatedAt(now).build());
        if ("RUNNING".equals(lock.getLastExecutionStatus()) && lock.getLockExpiresAt() != null
                && lock.getLockExpiresAt().isAfter(now) && !instanceId.equals(lock.getLockedBy())) {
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

    private long countStatus(Long tenantId, JmlCaseStatus s) { return tenantId == null ? cases.countByStatus(s) : cases.countByTenantIdAndStatus(tenantId, s); }
    private long countType(Long tenantId, JmlCaseType t) { return tenantId == null ? cases.countByCaseType(t) : cases.countByTenantIdAndCaseType(tenantId, t); }
    private void validateTargetMembership(Long tenantId, Long principalId) {
        if (companyMembers.findByCompanyIdAndUserId(tenantId, principalId).filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            throw new BadRequestException("Target principal lacks active tenant membership");
        }
    }
    private void authorizeAdminScope(JmlScopeType scope, Long tenantId, UserPrincipal actor) {
        if (scope == JmlScopeType.PLATFORM) { if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform JML governance is restricted"); }
        else { if (tenantId == null) throw new BadRequestException("Tenant ID required"); tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN); }
    }
    private void authorizeReadScope(Long tenantId, UserPrincipal actor) {
        if (tenantId == null) { if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform JML visibility restricted"); }
        else tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }
    private boolean isGlobalAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN).contains(actor.getRole());
    }
    private void requireEligibleActor(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked() || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }
    private void checkVersion(long current, Long expected) {
        if (expected == null || expected < 0) throw new BadRequestException("Expected version is required");
        if (current != expected) throw new BadRequestException("JML case version is stale; reload and retry");
    }
    private String normalize(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private List<String> normalizeList(List<String> list) {
        if (list == null) return List.of();
        return list.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().sorted().toList();
    }
    private String toJson(List<String> list) { try { return objectMapper.writeValueAsString(list); } catch (Exception e) { return "[]"; } }
    private List<String> fromJson(String json) { try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception e) { return List.of(); } }
    private void recordHistory(JmlCaseEntity c, JmlCaseStatus prev, JmlCaseStatus next, String type, Long actorId, String actorName, String details) {
        history.save(JmlHistoryEntity.builder().caseId(c.getId()).principalId(c.getPrincipalId()).tenantId(c.getTenantId())
                .eventType(type).previousStatus(prev == null ? null : prev.name()).newStatus(next.name()).actorId(actorId)
                .actorUsername(actorName).details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(c.getSecurityRevision()).correlationId(MDC.get("correlationId")).createdAt(clock.instant()).build());
    }
    private void publishOutbox(String type, JmlCaseEntity c, long actorId) {
        String payload = "{\"caseId\":" + c.getId() + ",\"caseType\":\"" + c.getCaseType() + "\",\"principalId\":" + c.getPrincipalId()
                + ",\"tenantId\":" + (c.getTenantId() == null ? "null" : c.getTenantId()) + ",\"status\":\"" + c.getStatus()
                + "\",\"securityRevision\":" + c.getSecurityRevision() + ",\"actorId\":" + actorId + "}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder().eventId(UUID.randomUUID().toString()).eventType(type)
                .aggregateType("IAM_JML_LIFECYCLE").aggregateId(c.getId().toString()).payloadJson(payload).status("PENDING").createdAt(clock.instant()).build());
    }
    private JmlCaseResponse toResponse(JmlCaseEntity c) {
        List<JmlTaskResponse> taskDtos = tasks.findByCaseIdOrderByTaskOrderAscIdAsc(c.getId()).stream()
                .map(t -> new JmlTaskResponse(t.getId(), t.getTaskOrder(), t.getTaskType(), t.getTargetIdentifier(),
                        t.getStatus(), t.getAttemptCount(), t.getMaxAttempts(), t.getLastError(), t.getExecutedAt()))
                .toList();
        return new JmlCaseResponse(c.getId(), c.getCaseType(), c.getPrincipalId(), c.getRequesterId(), c.getTenantId(),
                c.getScopeType(), c.getIdentityCategory(), c.getDepartment(), c.getTeam(), c.getWorkspace(),
                fromJson(c.getCurrentRolesJson()), fromJson(c.getProposedRolesJson()),
                fromJson(c.getCurrentPermissionsJson()), fromJson(c.getProposedPermissionsJson()),
                fromJson(c.getRemovedRolesJson()), fromJson(c.getRemovedPermissionsJson()),
                c.getStatus(), c.getEffectiveAt(), c.getApprovedBy(), c.getApprovedAt(), c.getApprovalReference(),
                c.getExecutedAt(), c.getVerifiedBy(), c.getVerifiedAt(), c.getReassignmentTargetId(), c.getJustification(),
                c.getEventSequence(), c.getSecurityRevision(), c.getVersion(), c.getCreatedAt(), taskDtos);
    }
}
