package com.hyrrapp.common.iam.sod;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

import static com.hyrrapp.common.iam.sod.SodModels.*;

@Service
public class SodGovernanceService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_TTL_MINUTES = 1440;

    private final SodRuleRepository rules;
    private final SensitiveActionClassificationRepository actionClassifications;
    private final DualControlRequestRepository requests;
    private final DualControlApprovalRepository approvals;
    private final SodConflictRepository conflicts;
    private final SodGovernanceHistoryRepository history;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final PermissionConstraintService permissionConstraints;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;
    private final boolean redisEnabled;

    @Autowired
    public SodGovernanceService(
            SodRuleRepository rules,
            SensitiveActionClassificationRepository actionClassifications,
            DualControlRequestRepository requests,
            DualControlApprovalRepository approvals,
            SodConflictRepository conflicts,
            SodGovernanceHistoryRepository history,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            ProcessingOutboxEventRepository outboxEvents,
            TenantAuthorizationService tenantAuthorization,
            @Value("${hyrrapp.redis.enabled:false}") boolean redisEnabled) {
        this(rules, actionClassifications, requests, approvals, conflicts, history, users, companyMembers,
                roleAssignments, permissionGrants, temporalRequests, pamSessions, governanceEnrollments,
                grantAuthority, roleRegistry, permissionRegistry, permissionConstraints, outboxEvents,
                tenantAuthorization, Clock.systemUTC(), redisEnabled);
    }

    SodGovernanceService(
            SodRuleRepository rules,
            SensitiveActionClassificationRepository actionClassifications,
            DualControlRequestRepository requests,
            DualControlApprovalRepository approvals,
            SodConflictRepository conflicts,
            SodGovernanceHistoryRepository history,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            PermissionConstraintService permissionConstraints,
            ProcessingOutboxEventRepository outboxEvents,
            TenantAuthorizationService tenantAuthorization,
            Clock clock,
            boolean redisEnabled) {
        this.rules = rules;
        this.actionClassifications = actionClassifications;
        this.requests = requests;
        this.approvals = approvals;
        this.conflicts = conflicts;
        this.history = history;
        this.users = users;
        this.companyMembers = companyMembers;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.roleRegistry = roleRegistry;
        this.permissionRegistry = permissionRegistry;
        this.permissionConstraints = permissionConstraints;
        this.outboxEvents = outboxEvents;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = Objects.requireNonNull(clock);
        this.redisEnabled = redisEnabled;
    }

    @Transactional
    public SodRuleResponse createRule(CreateSodRuleRequest input, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeAdminScope(input.scopeType(), input.tenantId(), actor);
        String subjectA = input.subjectA().trim();
        String subjectB = input.subjectB().trim();
        if (subjectA.equalsIgnoreCase(subjectB)) {
            throw new BadRequestException("SoD rule subjects must be distinct");
        }
        SodRuleEntity saved = rules.save(SodRuleEntity.builder()
                .ruleCode(input.ruleCode().trim().toUpperCase(Locale.ROOT))
                .ruleType(input.ruleType())
                .subjectA(subjectA)
                .subjectB(subjectB)
                .scopeType(input.scopeType())
                .tenantId(input.tenantId())
                .enforcementMode(input.enforcementMode() == null ? EnforcementMode.BLOCK : input.enforcementMode())
                .policyVersion(input.policyVersion().trim())
                .approvalReference(input.approvalReference().trim())
                .status(SodRuleStatus.ACTIVE)
                .createdBy(actor.getId())
                .build());
        recordHistory(null, null, null, saved.getTenantId(), "SOD_RULE_CREATED", null, SodRuleStatus.ACTIVE.name(),
                actor.getId(), actor.getUsername(), "Rule " + saved.getRuleCode() + ": " + subjectA + " <-> " + subjectB, 0L);
        return toRuleResponse(saved);
    }

    @Transactional
    public DualControlRequestResponse createActionRequest(CreateDualControlRequest input, UserPrincipal maker) {
        requireEligibleActor(maker);
        String idempotencyKey = normalize(input.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<DualControlRequestEntity> existing = requests.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                DualControlRequestEntity found = existing.get();
                if (!found.getMakerId().equals(maker.getId())) {
                    throw new AccessDeniedException("Idempotency key belongs to another principal");
                }
                return toRequestResponse(found);
            }
        }

        authorizeAdminScope(input.scopeType(), input.tenantId(), maker);
        String actionCode = input.actionCode().trim().toUpperCase(Locale.ROOT);
        SensitiveActionClassificationEntity classification = actionClassifications.findByActionCodeAndStatus(actionCode, "ACTIVE")
                .orElseThrow(() -> new AccessDeniedException("Unclassified or inactive sensitive action is blocked: " + actionCode));

        String makerPersonKey = canonicalPersonKey(maker.getId(), maker.getUsername());
        String targetPersonKey = null;
        if (input.targetPrincipalId() != null) {
            User target = activeUser(input.targetPrincipalId());
            if (input.scopeType() != SodScopeType.PLATFORM) {
                validateTargetMembership(input.tenantId(), target.getId());
            }
            targetPersonKey = canonicalPersonKey(target.getId(), target.getEmail());
            if (maker.getId().equals(target.getId()) || makerPersonKey.equals(targetPersonKey)) {
                throw new AccessDeniedException("Canonical-person separation: maker cannot target themselves");
            }
        }

        int ttl = input.ttlMinutes() == null ? DEFAULT_TTL_MINUTES : input.ttlMinutes();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(Duration.ofMinutes(ttl));
        String params = input.parametersJson().trim();
        String digest = sha256(actionCode + "|" + input.scopeType() + "|" + input.tenantId() + "|"
                + normalize(input.resourceType()) + "|" + normalize(input.resourceId()) + "|"
                + input.targetPrincipalId() + "|" + params + "|" + input.policyVersion().trim());

        DualControlRequestEntity saved = requests.save(DualControlRequestEntity.builder()
                .actionCode(actionCode)
                .classification(classification.getClassification())
                .scopeType(input.scopeType())
                .tenantId(input.tenantId())
                .resourceType(normalize(input.resourceType()))
                .resourceId(normalize(input.resourceId()))
                .makerId(maker.getId())
                .makerPersonKey(makerPersonKey)
                .targetPrincipalId(input.targetPrincipalId())
                .targetPersonKey(targetPersonKey)
                .parametersJson(params)
                .intentDigest(digest)
                .policyVersion(input.policyVersion().trim())
                .requiredApprovals(classification.getRequiredApprovers())
                .requiresSecurityGovernance(classification.isRequiresSecurityGovernance())
                .securityGovernanceApproved(false)
                .status(DualControlStatus.PENDING_APPROVAL)
                .expiresAt(expiresAt)
                .idempotencyKey(idempotencyKey)
                .securityRevision(0L)
                .build());

        List<SodConflictEntity> detected = detectConflicts(saved, now);
        boolean blocking = detected.stream().anyMatch(c -> isBlockingRule(c.getRuleId()));
        if (blocking) {
            saved.setStatus(DualControlStatus.EXECUTION_BLOCKED);
            saved.setExecutionResult("Blocked by Separation of Duties conflict");
            saved = requests.save(saved);
            recordHistory(saved.getId(), detected.get(0).getId(), saved.getTargetPrincipalId(), saved.getTenantId(),
                    "SOD_CONFLICT_BLOCKED", DualControlStatus.PENDING_APPROVAL.name(), DualControlStatus.EXECUTION_BLOCKED.name(),
                    maker.getId(), maker.getUsername(), "SoD conflict detected on creation", 0L);
            publishOutbox("iam.sod.conflict-blocked", saved.getId(), saved.getTenantId(), DualControlStatus.EXECUTION_BLOCKED.name(), 0L, maker.getId());
            return toRequestResponse(saved);
        }

        recordHistory(saved.getId(), null, saved.getTargetPrincipalId(), saved.getTenantId(),
                "DUAL_CONTROL_REQUESTED", null, DualControlStatus.PENDING_APPROVAL.name(),
                maker.getId(), maker.getUsername(), "Action " + actionCode + " (" + classification.getClassification() + ")", 0L);
        publishOutbox("iam.sod.request-created", saved.getId(), saved.getTenantId(), DualControlStatus.PENDING_APPROVAL.name(), 0L, maker.getId());
        return toRequestResponse(saved);
    }

    @Transactional
    public DualControlRequestResponse submitApproval(long requestId, DualControlApprovalInput input, UserPrincipal approver) {
        requireEligibleActor(approver);
        DualControlRequestEntity req = requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new BadRequestException("Dual-control request was not found"));
        checkVersion(req.getVersion(), input.expectedVersion());
        if (req.getStatus() != DualControlStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Dual-control request is not pending approval");
        }
        Instant now = clock.instant();
        if (!req.getExpiresAt().isAfter(now)) {
            req.setStatus(DualControlStatus.EXPIRED);
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            requests.save(req);
            throw new BadRequestException("Dual-control request has expired");
        }
        if (!req.getIntentDigest().equals(input.expectedIntentDigest())) {
            throw new BadRequestException("Approval intent digest is stale; parameters were modified");
        }
        authorizeAdminScope(req.getScopeType(), req.getTenantId(), approver);

        String approverPersonKey = canonicalPersonKey(approver.getId(), approver.getUsername());
        if (approver.getId().equals(req.getMakerId()) || approverPersonKey.equals(req.getMakerPersonKey())
                || (req.getTargetPrincipalId() != null && (approver.getId().equals(req.getTargetPrincipalId()) || approverPersonKey.equals(req.getTargetPersonKey())))) {
            throw new AccessDeniedException("Canonical-person separation: maker and target cannot approve");
        }
        if (approvals.existsByRequestIdAndApproverId(requestId, approver.getId())
                || approvals.existsByRequestIdAndCanonicalPersonKey(requestId, approverPersonKey)) {
            throw new AccessDeniedException("Duplicate-person approval is prohibited");
        }
        if (!hasActiveGovernanceEnrollment(approver.getId(), req.getScopeType(), req.getTenantId(), now)) {
            throw new AccessDeniedException("Approver lacks active, current governance enrollment");
        }

        boolean isSecGov = isSecurityGovernanceActor(approver);
        approvals.save(DualControlApprovalEntity.builder()
                .requestId(req.getId())
                .approverId(approver.getId())
                .canonicalPersonKey(approverPersonKey)
                .approverRole(approver.getRole() != null ? approver.getRole().name() : "COMPANY_ADMIN")
                .securityGovernance(isSecGov)
                .decision(input.decision())
                .justification(input.justification().trim())
                .intentDigest(req.getIntentDigest())
                .decidedAt(now)
                .build());

        if (input.decision() == ApprovalDecision.REJECT) {
            req.setStatus(DualControlStatus.REJECTED);
            req.setExecutionResult("Rejected: " + input.justification().trim());
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            DualControlRequestEntity saved = requests.save(req);
            recordHistory(saved.getId(), null, saved.getTargetPrincipalId(), saved.getTenantId(),
                    "APPROVAL_REJECTED", DualControlStatus.PENDING_APPROVAL.name(), DualControlStatus.REJECTED.name(),
                    approver.getId(), approver.getUsername(), input.justification().trim(), saved.getSecurityRevision());
            publishOutbox("iam.sod.request-rejected", saved.getId(), saved.getTenantId(), DualControlStatus.REJECTED.name(), saved.getSecurityRevision(), approver.getId());
            return toRequestResponse(saved);
        }

        List<DualControlApprovalEntity> all = approvals.findByRequestIdOrderByDecidedAtAscIdAsc(requestId);
        long approveCount = all.stream().filter(a -> a.getDecision() == ApprovalDecision.APPROVE).count();
        boolean secGovMet = all.stream().anyMatch(a -> a.getDecision() == ApprovalDecision.APPROVE && a.isSecurityGovernance());
        req.setSecurityGovernanceApproved(secGovMet);

        if (approveCount >= req.getRequiredApprovals() && (!req.isRequiresSecurityGovernance() || secGovMet)) {
            req.setStatus(DualControlStatus.APPROVED_READY);
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            recordHistory(req.getId(), null, req.getTargetPrincipalId(), req.getTenantId(),
                    "QUORUM_SATISFIED", DualControlStatus.PENDING_APPROVAL.name(), DualControlStatus.APPROVED_READY.name(),
                    approver.getId(), approver.getUsername(), "Approval quorum satisfied (awaiting execution)", req.getSecurityRevision());
            publishOutbox("iam.sod.quorum-satisfied", req.getId(), req.getTenantId(), DualControlStatus.APPROVED_READY.name(), req.getSecurityRevision(), approver.getId());
        } else {
            recordHistory(req.getId(), null, req.getTargetPrincipalId(), req.getTenantId(),
                    "APPROVAL_RECORDED", DualControlStatus.PENDING_APPROVAL.name(), DualControlStatus.PENDING_APPROVAL.name(),
                    approver.getId(), approver.getUsername(), "Recorded approval (" + approveCount + "/" + req.getRequiredApprovals() + ")", req.getSecurityRevision());
        }
        return toRequestResponse(requests.save(req));
    }

    @Transactional
    public DualControlRequestResponse executeAction(long requestId, ExecuteDualControlInput input, UserPrincipal issuer) {
        requireEligibleActor(issuer);
        DualControlRequestEntity req = requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new BadRequestException("Dual-control request was not found"));
        checkVersion(req.getVersion(), input.expectedVersion());
        if (req.getStatus() != DualControlStatus.APPROVED_READY) {
            throw new BadRequestException("Dual-control request is not in APPROVED_READY state");
        }
        Instant now = clock.instant();
        if (!req.getExpiresAt().isAfter(now)) {
            req.setStatus(DualControlStatus.EXPIRED);
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            requests.save(req);
            throw new BadRequestException("Dual-control approval has expired before execution");
        }
        if (!req.getIntentDigest().equals(input.expectedIntentDigest())) {
            throw new BadRequestException("Execution intent digest does not match approved parameters");
        }
        authorizeAdminScope(req.getScopeType(), req.getTenantId(), issuer);

        String issuerPersonKey = canonicalPersonKey(issuer.getId(), issuer.getUsername());
        if (issuer.getId().equals(req.getMakerId()) || issuerPersonKey.equals(req.getMakerPersonKey())) {
            throw new AccessDeniedException("Canonical-person separation: maker cannot execute their own request");
        }
        if (approvals.existsByRequestIdAndCanonicalPersonKey(requestId, issuerPersonKey)) {
            throw new AccessDeniedException("Canonical-person separation: approver cannot execute the same request");
        }

        // Revalidate conflicts & canonical authority immediately before execution
        List<SodConflictEntity> freshConflicts = detectConflicts(req, now);
        if (freshConflicts.stream().anyMatch(c -> isBlockingRule(c.getRuleId()))) {
            req.setStatus(DualControlStatus.EXECUTION_BLOCKED);
            req.setIssuerId(issuer.getId());
            req.setExecutionResult("Execution blocked by SoD conflict revalidation");
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            DualControlRequestEntity saved = requests.save(req);
            recordHistory(saved.getId(), freshConflicts.get(0).getId(), saved.getTargetPrincipalId(), saved.getTenantId(),
                    "EXECUTION_BLOCKED_SOD", DualControlStatus.APPROVED_READY.name(), DualControlStatus.EXECUTION_BLOCKED.name(),
                    issuer.getId(), issuer.getUsername(), "SoD conflict detected at execution time", saved.getSecurityRevision());
            return toRequestResponse(saved);
        }

        List<String> blockers = evaluateCanonicalAuthorityBlockers(req, issuer, now);
        if (!blockers.isEmpty()) {
            req.setStatus(DualControlStatus.EXECUTION_BLOCKED);
            req.setIssuerId(issuer.getId());
            req.setExecutionResult("Fail-closed: canonical authority unverified (" + String.join(", ", blockers) + ")");
            req.setSecurityRevision(req.getSecurityRevision() + 1);
            DualControlRequestEntity saved = requests.save(req);
            recordHistory(saved.getId(), null, saved.getTargetPrincipalId(), saved.getTenantId(),
                    "EXECUTION_BLOCKED_NO_GO", DualControlStatus.APPROVED_READY.name(), DualControlStatus.EXECUTION_BLOCKED.name(),
                    issuer.getId(), issuer.getUsername(), saved.getExecutionResult(), saved.getSecurityRevision());
            publishOutbox("iam.sod.execution-blocked", saved.getId(), saved.getTenantId(), DualControlStatus.EXECUTION_BLOCKED.name(), saved.getSecurityRevision(), issuer.getId());
            return toRequestResponse(saved);
        }

        req.setStatus(DualControlStatus.EXECUTED);
        req.setIssuerId(issuer.getId());
        req.setExecutedAt(now);
        req.setExecutionResult("Executed under verified dual-control quorum and canonical authority");
        req.setSecurityRevision(req.getSecurityRevision() + 1);
        DualControlRequestEntity saved = requests.save(req);
        recordHistory(saved.getId(), null, saved.getTargetPrincipalId(), saved.getTenantId(),
                "ACTION_EXECUTED", DualControlStatus.APPROVED_READY.name(), DualControlStatus.EXECUTED.name(),
                issuer.getId(), issuer.getUsername(), saved.getExecutionResult(), saved.getSecurityRevision());
        publishOutbox("iam.sod.action-executed", saved.getId(), saved.getTenantId(), DualControlStatus.EXECUTED.name(), saved.getSecurityRevision(), issuer.getId());
        return toRequestResponse(saved);
    }

    @Transactional
    public SodConflictResponse remediateConflict(long conflictId, RemediateConflictInput input, UserPrincipal actor) {
        requireEligibleActor(actor);
        SodConflictEntity conflict = conflicts.findById(conflictId)
                .orElseThrow(() -> new BadRequestException("SoD conflict was not found"));
        checkVersion(conflict.getVersion(), input.expectedVersion());
        if (conflict.getTenantId() == null) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform conflict remediation is restricted");
        } else {
            tenantAuthorization.requireTenantRole(conflict.getTenantId(), actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
        if (input.targetStatus() == ConflictStatus.OPEN) {
            throw new BadRequestException("Cannot transition conflict back to OPEN");
        }
        ConflictStatus previous = conflict.getStatus();
        conflict.setStatus(input.targetStatus());
        conflict.setInvestigatorId(actor.getId());
        conflict.setRemediationNotes(input.notes().trim());
        if (input.targetStatus() == ConflictStatus.REMEDIATED || input.targetStatus() == ConflictStatus.WAIVED_BLOCKED) {
            conflict.setResolvedAt(clock.instant());
        }
        SodConflictEntity saved = conflicts.save(conflict);
        recordHistory(saved.getDualControlRequestId(), saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "CONFLICT_" + input.targetStatus().name(), previous.name(), input.targetStatus().name(),
                actor.getId(), actor.getUsername(), input.notes().trim(), 0L);
        return toConflictResponse(saved);
    }

    @Transactional(readOnly = true)
    public SodDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        DelegationAuthorityEvaluator evaluator = new DelegationAuthorityEvaluator();
        long rejectedOrExpired = countReq(tenantId, DualControlStatus.REJECTED) + countReq(tenantId, DualControlStatus.EXPIRED);
        return new SodDashboardResponse(
                tenantId == null ? rules.countByStatus(SodRuleStatus.ACTIVE) : rules.countByTenantIdAndStatus(tenantId, SodRuleStatus.ACTIVE),
                tenantId == null ? conflicts.countByStatus(ConflictStatus.OPEN) : conflicts.countByTenantIdAndStatus(tenantId, ConflictStatus.OPEN),
                tenantId == null ? conflicts.countByStatus(ConflictStatus.UNDER_INVESTIGATION) : conflicts.countByTenantIdAndStatus(tenantId, ConflictStatus.UNDER_INVESTIGATION),
                countReq(tenantId, DualControlStatus.PENDING_APPROVAL),
                countReq(tenantId, DualControlStatus.APPROVED_READY),
                countReq(tenantId, DualControlStatus.EXECUTION_BLOCKED),
                countReq(tenantId, DualControlStatus.EXECUTED),
                rejectedOrExpired,
                false,
                evaluator.activationBlockers(false, false)
        );
    }

    @Transactional(readOnly = true)
    public Phase09ReadinessResponse phase09Readiness(UserPrincipal actor) {
        requireEligibleActor(actor);
        if (!isGlobalAdmin(actor)) {
            throw new AccessDeniedException("Phase 09 readiness inspection requires platform administrator authority");
        }
        DelegationAuthorityEvaluator delegationEvaluator = new DelegationAuthorityEvaluator();
        List<String> sharedBlockers = List.of(
                "IAM-R1: Canonical role registry productionActivationEnabled=" + roleRegistry.policy().productionActivationEnabled(),
                "IAM-R2: Canonical permission registry productionActivationEnabled=" + permissionRegistry.policy().productionActivationEnabled(),
                "IAM-R3: Permission constraint enforcement=" + permissionConstraints.policy().dependencyEnforcementEnabled(),
                "IAM-R4: Persisted grant-boundary authority unavailable (NO-GO)",
                "IAM-R5: Effective permission enforcement diagnostic-only (NO-GO)",
                "IAM-R6: Live PostgreSQL container verification required in CI"
        );
        List<ModuleReadinessItem> modules = List.of(
                new ModuleReadinessItem("Module 41 — Access Requests", "GO", "NO_GO", List.of("PROVISIONING_BLOCKED until canonical grant authority")),
                new ModuleReadinessItem("Module 42 — Delegation Governance", "GO", "NO_GO", delegationEvaluator.activationBlockers(false, false)),
                new ModuleReadinessItem("Module 43 — Temporary Access", "GO", "NO_GO", List.of("ACTIVATION_BLOCKED until canonical registries & grant boundaries")),
                new ModuleReadinessItem("Module 44 — Privileged Access (PAM/JIT)", "GO", "NO_GO", List.of("ACTIVATION_BLOCKED until canonical registries & grant boundaries")),
                new ModuleReadinessItem("Module 45 — SoD & Dual Control", "GO", "NO_GO", List.of("EXECUTION_BLOCKED until canonical registries & grant boundaries"))
        );
        return new Phase09ReadinessResponse("Phase 09 (Modules 41–45)", "GO", "NO_GO", false, redisEnabled, modules, sharedBlockers);
    }

    @Transactional(readOnly = true)
    public PageResponse<SodRuleResponse> listRules(Long tenantId, SodRuleStatus status, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        return PageResponse.of(rules.findFiltered(tenantId, status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE))), this::toRuleResponse);
    }

    @Transactional(readOnly = true)
    public List<SensitiveActionResponse> listSensitiveActions(UserPrincipal actor) {
        requireEligibleActor(actor);
        return actionClassifications.findAllByOrderByActionCodeAsc().stream()
                .map(a -> new SensitiveActionResponse(a.getId(), a.getActionCode(), a.getActionName(),
                        a.getClassification(), a.getRequiredApprovers(), a.isRequiresSecurityGovernance(),
                        a.getPolicyVersion(), a.getStatus()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<DualControlRequestResponse> listRequests(Long tenantId, DualControlStatus status, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        return PageResponse.of(requests.findFiltered(tenantId, status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE))), this::toRequestResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<SodConflictResponse> listConflicts(Long tenantId, ConflictStatus status, int page, int size, UserPrincipal actor) {
        requireEligibleActor(actor);
        authorizeReadScope(tenantId, actor);
        return PageResponse.of(conflicts.findFiltered(tenantId, status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE))), this::toConflictResponse);
    }

    @Transactional(readOnly = true)
    public List<SodHistoryResponse> requestHistory(long requestId, UserPrincipal actor) {
        requireEligibleActor(actor);
        DualControlRequestEntity req = requests.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Dual-control request was not found"));
        authorizeReadScope(req.getTenantId(), actor);
        return history.findByRequestIdOrderByCreatedAtDescIdDesc(requestId).stream()
                .map(h -> new SodHistoryResponse(h.getId(), h.getRequestId(), h.getConflictId(), h.getPrincipalId(),
                        h.getTenantId(), h.getEventType(), h.getPreviousStatus(), h.getNewStatus(), h.getActorId(),
                        h.getActorUsername(), h.getDetails(), h.getSecurityRevision(), h.getCreatedAt()))
                .toList();
    }

    private List<SodConflictEntity> detectConflicts(DualControlRequestEntity req, Instant now) {
        if (req.getTargetPrincipalId() == null) return List.of();
        List<SodRuleEntity> activeRules = rules.findActiveApplicable(SodRuleStatus.ACTIVE, req.getTenantId());
        if (activeRules.isEmpty()) return List.of();

        Set<String> activeSubjects = new HashSet<>();
        roleAssignments.findByPrincipalIdOrderByIdAsc(req.getTargetPrincipalId()).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                .forEach(a -> activeSubjects.add(a.getCanonicalRole().toUpperCase(Locale.ROOT)));
        permissionGrants.findByPrincipalIdOrderByIdAsc(req.getTargetPrincipalId()).stream()
                .filter(g -> g.getStatus() == AssignmentStatus.ACTIVE)
                .forEach(g -> activeSubjects.add(g.getCanonicalPermission().toLowerCase(Locale.ROOT)));
        temporalRequests.findFiltered(req.getTenantId(), TemporalStatus.ACTIVE, null, req.getTargetPrincipalId(), PageRequest.of(0, 50))
                .forEach(t -> activeSubjects.add(t.getCanonicalIdentifier().toUpperCase(Locale.ROOT)));
        pamSessions.findFiltered(req.getTenantId(), PamSessionStatus.ACTIVE, null, req.getTargetPrincipalId(), PageRequest.of(0, 50))
                .forEach(s -> activeSubjects.add(s.getCanonicalIdentifier().toUpperCase(Locale.ROOT)));

        Set<String> historicalActions = new HashSet<>();
        requests.findByTargetPrincipalIdAndStatus(req.getTargetPrincipalId(), DualControlStatus.EXECUTED)
                .forEach(past -> historicalActions.add(past.getActionCode().toUpperCase(Locale.ROOT)));

        String candidateParams = req.getParametersJson().toUpperCase(Locale.ROOT);
        List<SodConflictEntity> found = new ArrayList<>();
        for (SodRuleEntity rule : activeRules) {
            String a = rule.getSubjectA().toUpperCase(Locale.ROOT);
            String b = rule.getSubjectB().toUpperCase(Locale.ROOT);
            boolean hit = false;
            if (rule.getRuleType() == SodRuleType.HISTORICAL_TRANSACTION) {
                hit = (req.getActionCode().equalsIgnoreCase(a) && historicalActions.contains(b))
                        || (req.getActionCode().equalsIgnoreCase(b) && historicalActions.contains(a));
            } else {
                boolean hasA = activeSubjects.contains(a) || activeSubjects.contains(a.toLowerCase(Locale.ROOT));
                boolean hasB = activeSubjects.contains(b) || activeSubjects.contains(b.toLowerCase(Locale.ROOT));
                boolean reqA = candidateParams.contains(a) || req.getActionCode().equalsIgnoreCase(a);
                boolean reqB = candidateParams.contains(b) || req.getActionCode().equalsIgnoreCase(b);
                hit = (hasA && reqB) || (hasB && reqA);
            }
            if (hit) {
                found.add(conflicts.save(SodConflictEntity.builder()
                        .ruleId(rule.getId())
                        .conflictType(rule.getRuleType())
                        .principalId(req.getTargetPrincipalId())
                        .tenantId(req.getTenantId())
                        .dualControlRequestId(req.getId())
                        .subjectA(rule.getSubjectA())
                        .subjectB(rule.getSubjectB())
                        .status(ConflictStatus.OPEN)
                        .detectedAt(now)
                        .build()));
            }
        }
        return found;
    }

    private boolean isBlockingRule(Long ruleId) {
        return ruleId != null && rules.findById(ruleId)
                .map(r -> r.getEnforcementMode() == EnforcementMode.BLOCK)
                .orElse(true);
    }

    private boolean hasActiveGovernanceEnrollment(Long principalId, SodScopeType scopeType, Long tenantId, Instant now) {
        return governanceEnrollments.findAll().stream().anyMatch(e ->
                e.getStatus() == GovernanceEnrollmentEntity.Status.ACTIVE
                        && e.getPrincipalId().equals(principalId)
                        && !now.isBefore(e.getValidFrom())
                        && (e.getValidUntil() == null || now.isBefore(e.getValidUntil()))
                        && ((scopeType == SodScopeType.PLATFORM && e.getScopeType() == GovernanceEnrollmentEntity.ScopeType.PLATFORM)
                        || (scopeType != SodScopeType.PLATFORM && Objects.equals(e.getTenantId(), tenantId))));
    }

    private List<String> evaluateCanonicalAuthorityBlockers(DualControlRequestEntity req, UserPrincipal issuer, Instant now) {
        List<String> blockers = new ArrayList<>();
        if (!roleRegistry.policy().productionActivationEnabled()) blockers.add("CANONICAL_ROLE_AUTHORITY_UNAVAILABLE");
        if (!permissionRegistry.policy().productionActivationEnabled()) blockers.add("CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE");
        if (!permissionConstraints.policy().dependencyEnforcementEnabled()
                || !permissionConstraints.policy().conflictEnforcementEnabled()
                || !permissionConstraints.policy().denyEnforcementEnabled()) {
            blockers.add("PERMISSION_CONSTRAINT_AUTHORITY_UNAVAILABLE");
        }
        if (!hasActiveGovernanceEnrollment(issuer.getId(), req.getScopeType(), req.getTenantId(), now)) {
            blockers.add("GOVERNANCE_ENROLLMENT_REQUIRED");
        }
        ScopeType boundaryScope = req.getScopeType() == SodScopeType.PLATFORM ? ScopeType.PLATFORM : ScopeType.COMPANY;
        GrantAuthorityModels.GrantDecision decision = grantAuthority.evaluate(new GrantAuthorityModels.GrantRequest(
                GrantAuthorityModels.Operation.ASSIGN_ROLE,
                req.getTargetPrincipalId() != null ? req.getTargetPrincipalId() : issuer.getId(),
                boundaryScope, req.getTenantId(), "CORE_SYSTEM:ADMIN", null, "sod-dc-" + req.getId()), issuer);
        if (decision.outcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
            decision.failedPrerequisites().stream().filter(b -> !blockers.contains(b)).forEach(blockers::add);
        }
        return List.copyOf(blockers);
    }

    private long countReq(Long tenantId, DualControlStatus status) {
        return tenantId == null ? requests.countByStatus(status) : requests.countByTenantIdAndStatus(tenantId, status);
    }

    private String canonicalPersonKey(Long userId, String emailFallback) {
        return users.findById(userId)
                .map(User::getEmail)
                .filter(e -> e != null && !e.isBlank())
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .orElse(emailFallback != null ? emailFallback.trim().toLowerCase(Locale.ROOT) : "user:" + userId);
    }

    private User activeUser(Long id) {
        User u = users.findById(id).orElseThrow(() -> new BadRequestException("Target principal was not found"));
        if (!u.isEnabled() || u.isDeleted()) throw new BadRequestException("Target principal is not active");
        return u;
    }

    private void validateTargetMembership(Long tenantId, Long principalId) {
        if (companyMembers.findByCompanyIdAndUserId(tenantId, principalId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
            throw new BadRequestException("Target principal lacks active tenant membership");
        }
    }

    private void authorizeAdminScope(SodScopeType scope, Long tenantId, UserPrincipal actor) {
        if (scope == SodScopeType.PLATFORM) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform SoD governance is restricted");
        } else {
            if (tenantId == null) throw new BadRequestException("Tenant ID is required for company/resource scope");
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
    }

    private void authorizeReadScope(Long tenantId, UserPrincipal actor) {
        if (tenantId == null) {
            if (!isGlobalAdmin(actor)) throw new AccessDeniedException("Platform SoD visibility is restricted");
        } else {
            tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }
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
        if (current != expected) throw new BadRequestException("Record version is stale; reload and retry");
    }

    private String normalize(String v) { return v == null || v.isBlank() ? null : v.trim(); }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private void recordHistory(Long reqId, Long conflictId, Long principalId, Long tenantId,
                               String eventType, String prev, String next, Long actorId, String actorName, String details, long rev) {
        history.save(SodGovernanceHistoryEntity.builder()
                .requestId(reqId).conflictId(conflictId).principalId(principalId).tenantId(tenantId)
                .eventType(eventType).previousStatus(prev).newStatus(next).actorId(actorId)
                .actorUsername(actorName).details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(rev).correlationId(MDC.get("correlationId")).createdAt(clock.instant()).build());
    }

    private void publishOutbox(String type, Long aggId, Long tenantId, String status, long rev, long actorId) {
        String payload = "{\"aggregateId\":" + aggId + ",\"tenantId\":" + (tenantId == null ? "null" : tenantId)
                + ",\"status\":\"" + status + "\",\"securityRevision\":" + rev + ",\"actorId\":" + actorId + "}";
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString()).eventType(type).aggregateType("IAM_SOD_GOVERNANCE")
                .aggregateId(String.valueOf(aggId)).payloadJson(payload).status("PENDING").createdAt(clock.instant()).build());
    }

    private SodRuleResponse toRuleResponse(SodRuleEntity r) {
        return new SodRuleResponse(r.getId(), r.getRuleCode(), r.getRuleType(), r.getSubjectA(), r.getSubjectB(),
                r.getScopeType(), r.getTenantId(), r.getEnforcementMode(), r.getPolicyVersion(),
                r.getApprovalReference(), r.getStatus(), r.getCreatedBy(), r.getApprovedBy(), r.getVersion(), r.getCreatedAt());
    }

    private DualControlRequestResponse toRequestResponse(DualControlRequestEntity r) {
        List<DualControlApprovalResponse> appDtos = approvals.findByRequestIdOrderByDecidedAtAscIdAsc(r.getId()).stream()
                .map(a -> new DualControlApprovalResponse(a.getId(), a.getApproverId(), a.getCanonicalPersonKey(),
                        a.getApproverRole(), a.isSecurityGovernance(), a.getDecision(), a.getJustification(), a.getDecidedAt()))
                .toList();
        int approveCount = (int) appDtos.stream().filter(a -> a.decision() == ApprovalDecision.APPROVE).count();
        return new DualControlRequestResponse(r.getId(), r.getActionCode(), r.getClassification(), r.getScopeType(),
                r.getTenantId(), r.getResourceType(), r.getResourceId(), r.getMakerId(), r.getTargetPrincipalId(),
                r.getIssuerId(), r.getParametersJson(), r.getIntentDigest(), r.getPolicyVersion(),
                r.getRequiredApprovals(), approveCount, r.isRequiresSecurityGovernance(),
                r.isSecurityGovernanceApproved(), r.getStatus(), r.getExpiresAt(), r.getExecutedAt(),
                r.getExecutionResult(), r.getSecurityRevision(), r.getVersion(), r.getCreatedAt(), appDtos);
    }

    private SodConflictResponse toConflictResponse(SodConflictEntity c) {
        return new SodConflictResponse(c.getId(), c.getRuleId(), c.getConflictType(), c.getPrincipalId(),
                c.getTenantId(), c.getDualControlRequestId(), c.getSubjectA(), c.getSubjectB(), c.getStatus(),
                c.getDetectedAt(), c.getInvestigatorId(), c.getRemediationNotes(), c.getResolvedAt(), c.getVersion());
    }
}
