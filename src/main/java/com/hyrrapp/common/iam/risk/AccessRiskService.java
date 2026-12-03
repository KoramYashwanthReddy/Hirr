package com.hyrrapp.common.iam.risk;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentEntity;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus;
import com.hyrrapp.common.iam.pam.PrivilegedSessionEntity;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;
import com.hyrrapp.common.iam.sod.SodRuleEntity;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestEntity;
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
import com.hyrrapp.modules.company.entity.CompanyMember;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

@Service
public class AccessRiskService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 50;
    private static final String SCHEDULER_LOCK_KEY = "IAM_ACCESS_RISK_SCAN_PROCESSOR";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);
    private static final List<FindingStatus> OPEN_STATUSES = List.of(
            FindingStatus.SUSPECTED,
            FindingStatus.VERIFIED,
            FindingStatus.INVESTIGATING,
            FindingStatus.REMEDIATION_PENDING,
            FindingStatus.REMEDIATION_APPROVED,
            FindingStatus.REMEDIATION_BLOCKED,
            FindingStatus.REOPENED
    );

    private final RiskDetectionPolicyRepository policies;
    private final AccessRiskScanRepository scans;
    private final AccessRiskFindingRepository findings;
    private final AccessRiskHistoryRepository history;
    private final UserRepository users;
    private final CompanyMemberRepository companyMembers;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository assignmentAudit;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final SodRuleRepository sodRules;
    private final PermissionRegistryService permissionRegistry;
    private final RoleRegistryService roleRegistry;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final GrantAuthorityService grantAuthority;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;

    @Autowired
    public AccessRiskService(
            RiskDetectionPolicyRepository policies,
            AccessRiskScanRepository scans,
            AccessRiskFindingRepository findings,
            AccessRiskHistoryRepository history,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            SodRuleRepository sodRules,
            PermissionRegistryService permissionRegistry,
            RoleRegistryService roleRegistry,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization) {
        this(policies, scans, findings, history, users, companyMembers, roleAssignments, permissionGrants,
                assignmentAudit, temporalRequests, pamSessions, sodRules, permissionRegistry, roleRegistry,
                governanceEnrollments, grantAuthority, outboxEvents, scheduledLocks,
                tenantAuthorization, Clock.systemUTC());
    }

    AccessRiskService(
            RiskDetectionPolicyRepository policies,
            AccessRiskScanRepository scans,
            AccessRiskFindingRepository findings,
            AccessRiskHistoryRepository history,
            UserRepository users,
            CompanyMemberRepository companyMembers,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            SodRuleRepository sodRules,
            PermissionRegistryService permissionRegistry,
            RoleRegistryService roleRegistry,
            GovernanceEnrollmentRepository governanceEnrollments,
            GrantAuthorityService grantAuthority,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization,
            Clock clock) {
        this.policies = policies;
        this.scans = scans;
        this.findings = findings;
        this.history = history;
        this.users = users;
        this.companyMembers = companyMembers;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.assignmentAudit = assignmentAudit;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.sodRules = sodRules;
        this.permissionRegistry = permissionRegistry;
        this.roleRegistry = roleRegistry;
        this.governanceEnrollments = governanceEnrollments;
        this.grantAuthority = grantAuthority;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RiskDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        long activePoliciesCount = tenantId == null
                ? policies.countByStatus(PolicyStatus.ACTIVE)
                : policies.countByTenantIdAndStatus(tenantId, PolicyStatus.ACTIVE);
        long suspectedCount = tenantId == null
                ? findings.countByStatus(FindingStatus.SUSPECTED)
                : findings.countByTenantIdAndStatus(tenantId, FindingStatus.SUSPECTED);
        long verifiedCount = tenantId == null
                ? findings.countByStatus(FindingStatus.VERIFIED)
                : findings.countByTenantIdAndStatus(tenantId, FindingStatus.VERIFIED);
        long remediationApprovedCount = tenantId == null
                ? findings.countByStatus(FindingStatus.REMEDIATION_APPROVED)
                : findings.countByTenantIdAndStatus(tenantId, FindingStatus.REMEDIATION_APPROVED);
        long remediationBlockedCount = tenantId == null
                ? findings.countByStatus(FindingStatus.REMEDIATION_BLOCKED)
                : findings.countByTenantIdAndStatus(tenantId, FindingStatus.REMEDIATION_BLOCKED);
        long remediatedCount = tenantId == null
                ? findings.countByStatus(FindingStatus.REMEDIATED)
                : findings.countByTenantIdAndStatus(tenantId, FindingStatus.REMEDIATED);
        long criticalOrHighOpenCount = tenantId == null
                ? findings.countBySeverityInAndStatusIn(List.of(RiskSeverity.CRITICAL, RiskSeverity.HIGH), OPEN_STATUSES)
                : findings.countByTenantIdAndSeverityInAndStatusIn(tenantId, List.of(RiskSeverity.CRITICAL, RiskSeverity.HIGH), OPEN_STATUSES);
        long insufficientTelemetryCount = tenantId == null
                ? findings.countByTelemetryStatus(TelemetryStatus.INSUFFICIENT_TELEMETRY)
                : findings.countByTenantIdAndTelemetryStatus(tenantId, TelemetryStatus.INSUFFICIENT_TELEMETRY);

        List<String> blockers = new ArrayList<>(new DelegationAuthorityEvaluator().activationBlockers(false, false));
        if (!roleRegistry.policy().productionActivationEnabled()) {
            blockers.add("ROLE_REGISTRY_PRODUCTION_ACTIVATION_DISABLED");
        }
        if (!permissionRegistry.policy().productionActivationEnabled()) {
            blockers.add("PERMISSION_REGISTRY_PRODUCTION_ACTIVATION_DISABLED");
        }
        return new RiskDashboardResponse(
                activePoliciesCount,
                suspectedCount,
                verifiedCount,
                remediationApprovedCount,
                remediationBlockedCount,
                remediatedCount,
                criticalOrHighOpenCount,
                insufficientTelemetryCount,
                false,
                blockers
        );
    }

    @Transactional(readOnly = true)
    public List<RiskPolicyResponse> listPolicies(Long tenantId, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        return policies.findActiveApplicable(PolicyStatus.ACTIVE, tenantId).stream()
                .map(this::toPolicyResponse)
                .toList();
    }

    @Transactional
    public RiskPolicyResponse createPolicy(CreateRiskPolicyRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());

        if (request.riskCategory() == RiskCategory.INACTIVE_ACCOUNT && request.inactivityDays() == null) {
            throw new BadRequestException("inactivityDays must be explicitly configured for INACTIVE_ACCOUNT policy");
        }
        if (request.riskCategory() == RiskCategory.EXCESSIVE_PRIVILEGE && request.maxRolesThreshold() == null) {
            throw new BadRequestException("maxRolesThreshold must be explicitly configured for EXCESSIVE_PRIVILEGE policy");
        }

        boolean excludeServiceAccounts = request.excludeServiceAccounts() == null || request.excludeServiceAccounts();
        boolean requireIndependentApproval = request.requireIndependentApproval() == null || request.requireIndependentApproval();
        if ((request.severity() == RiskSeverity.HIGH || request.severity() == RiskSeverity.CRITICAL)
                && !requireIndependentApproval) {
            throw new BadRequestException("HIGH and CRITICAL risk policies require independent approval");
        }

        Instant now = clock.instant();
        RiskDetectionPolicyEntity saved = policies.save(RiskDetectionPolicyEntity.builder()
                .policyCode(request.policyCode().trim().toUpperCase(Locale.ROOT))
                .riskCategory(request.riskCategory())
                .severity(request.severity())
                .scopeType(request.scopeType())
                .tenantId(request.tenantId())
                .inactivityDays(request.inactivityDays())
                .maxRolesThreshold(request.maxRolesThreshold())
                .excludeServiceAccounts(excludeServiceAccounts)
                .requireIndependentApproval(requireIndependentApproval)
                .autoRemediationEnabled(false)
                .status(PolicyStatus.ACTIVE)
                .createdBy(actor.getId())
                .createdAt(now)
                .updatedAt(now)
                .build());

        recordHistory(null, null, actor.getId(), request.tenantId(), "POLICY_CREATED", null,
                PolicyStatus.ACTIVE.name(), actor, "Created risk detection policy " + saved.getPolicyCode(), 0L, now);
        return toPolicyResponse(saved);
    }

    @Transactional
    public ScanResponse runScan(RunScanRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());

        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<AccessRiskScanEntity> existing = scans.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                return toScanResponse(existing.get());
            }
        }
        return executeScan(request.scopeType(), request.tenantId(), ScanMode.ON_DEMAND, actor,
                request.idempotencyKey() == null ? null : request.idempotencyKey().trim(), Integer.MAX_VALUE);
    }

    @Transactional
    public int processScheduledScans(Instant now) {
        Optional<ProcessingScheduledLockEntity> existingLock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY);
        if (existingLock.isPresent() && existingLock.get().getLockExpiresAt() != null
                && existingLock.get().getLockExpiresAt().isAfter(now)) {
            return 0;
        }
        ProcessingScheduledLockEntity lock = existingLock.orElseGet(() -> ProcessingScheduledLockEntity.builder()
                .lockKey(SCHEDULER_LOCK_KEY)
                .taskName("ACCESS_RISK_SCAN")
                .build());
        lock.setLockedBy(resolveInstanceId());
        lock.setLockExpiresAt(now.plus(LOCK_LEASE_DURATION));
        lock.setLastExecutionStart(now);
        lock.setUpdatedAt(now);
        scheduledLocks.saveAndFlush(lock);

        ScanResponse result = executeScan(RiskScopeType.PLATFORM, null, ScanMode.SCHEDULED, null, null, SCHEDULER_BATCH_SIZE);
        return result.findingsDetected();
    }

    @Transactional(readOnly = true)
    public PageResponse<ScanResponse> listScans(Long tenantId, int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<AccessRiskScanEntity> result = scans.findFiltered(tenantId, PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toScanResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<FindingResponse> listFindings(Long tenantId, FindingStatus status, RiskCategory category,
                                                      int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<AccessRiskFindingEntity> result = findings.findFiltered(tenantId, status, category,
                PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toFindingResponse);
    }

    @Transactional(readOnly = true)
    public List<RiskHistoryResponse> getFindingHistory(Long findingId, UserPrincipal actor) {
        AccessRiskFindingEntity finding = findings.findById(findingId)
                .orElseThrow(() -> new BadRequestException("Access risk finding not found: " + findingId));
        requireReadAuthority(finding.getTenantId(), actor);
        return history.findByFindingIdOrderByCreatedAtDescIdDesc(findingId).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional
    public FindingResponse assignFinding(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        if (request.assignToUserId() == null) {
            throw new BadRequestException("assignToUserId is required to assign a finding");
        }
        if (Objects.equals(request.assignToUserId(), finding.getPrincipalId())) {
            throw new BadRequestException("Cannot assign risk finding investigation to the subject principal");
        }
        String prev = finding.getStatus().name();
        finding.setAssignedToId(request.assignToUserId());
        if (finding.getStatus() == FindingStatus.SUSPECTED || finding.getStatus() == FindingStatus.VERIFIED
                || finding.getStatus() == FindingStatus.REOPENED) {
            finding.setStatus(FindingStatus.INVESTIGATING);
        }
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "FINDING_ASSIGNED", prev, saved.getStatus().name(), actor,
                "Assigned to user " + request.assignToUserId() + ": " + request.notes().trim(),
                saved.getSnapshotSecurityRevision(), clock.instant());
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse verifyFinding(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        enforceCanonicalSeparation(actor, finding, "verify");
        if (finding.getStatus() == FindingStatus.REMEDIATED || finding.getStatus() == FindingStatus.RESOLVED_FALSE_POSITIVE) {
            throw new BadRequestException("Cannot verify a closed finding in status " + finding.getStatus());
        }
        String prev = finding.getStatus().name();
        Instant now = clock.instant();
        finding.setStatus(FindingStatus.VERIFIED);
        finding.setVerifiedBy(actor.getId());
        finding.setVerifiedAt(now);
        if (finding.getTelemetryStatus() == TelemetryStatus.INSUFFICIENT_TELEMETRY) {
            finding.setTelemetryStatus(TelemetryStatus.SUFFICIENT);
        }
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "FINDING_VERIFIED", prev, saved.getStatus().name(), actor, request.notes().trim(),
                saved.getSnapshotSecurityRevision(), now);
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse requestRemediation(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        enforceCanonicalSeparation(actor, finding, "request remediation for");
        if (finding.getStatus() == FindingStatus.SUSPECTED
                && finding.getTelemetryStatus() == TelemetryStatus.INSUFFICIENT_TELEMETRY) {
            throw new BadRequestException("Finding with INSUFFICIENT_TELEMETRY must be verified before requesting remediation");
        }
        if (finding.getStatus() == FindingStatus.REMEDIATED || finding.getStatus() == FindingStatus.RESOLVED_FALSE_POSITIVE) {
            throw new BadRequestException("Finding is already closed");
        }
        String prev = finding.getStatus().name();
        finding.setStatus(FindingStatus.REMEDIATION_PENDING);
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "REMEDIATION_REQUESTED", prev, saved.getStatus().name(), actor, request.notes().trim(),
                saved.getSnapshotSecurityRevision(), clock.instant());
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse approveRemediation(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        enforceCanonicalSeparation(actor, finding, "approve remediation for");
        if (finding.getStatus() != FindingStatus.REMEDIATION_PENDING
                && finding.getStatus() != FindingStatus.VERIFIED) {
            throw new BadRequestException("Finding must be VERIFIED or REMEDIATION_PENDING before approval; current=" + finding.getStatus());
        }
        if (finding.getTelemetryStatus() == TelemetryStatus.INSUFFICIENT_TELEMETRY) {
            String prev = finding.getStatus().name();
            finding.setStatus(FindingStatus.REMEDIATION_BLOCKED);
            finding.setResolutionNotes("Blocked: INSUFFICIENT_TELEMETRY requires manual verification");
            AccessRiskFindingEntity blocked = findings.save(finding);
            recordHistory(blocked.getId(), blocked.getScanId(), blocked.getPrincipalId(), blocked.getTenantId(),
                    "REMEDIATION_BLOCKED", prev, blocked.getStatus().name(), actor, blocked.getResolutionNotes(),
                    blocked.getSnapshotSecurityRevision(), clock.instant());
            return toFindingResponse(blocked);
        }

        String prev = finding.getStatus().name();
        Instant now = clock.instant();
        finding.setStatus(FindingStatus.REMEDIATION_APPROVED);
        finding.setApprovedBy(actor.getId());
        finding.setApprovedAt(now);
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "REMEDIATION_APPROVED", prev, saved.getStatus().name(), actor, request.notes().trim(),
                saved.getSnapshotSecurityRevision(), now);
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse executeRemediation(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        enforceCanonicalSeparation(actor, finding, "execute remediation for");
        if (finding.getStatus() != FindingStatus.REMEDIATION_APPROVED) {
            throw new BadRequestException("Automatic revocation is prohibited; finding must be REMEDIATION_APPROVED first");
        }
        if (Objects.equals(actor.getId(), finding.getApprovedBy())) {
            throw new BadRequestException("Maker-checker separation requires an independent executor different from approver");
        }

        Instant now = clock.instant();
        String prev = finding.getStatus().name();
        String executionOutcome = performCanonicalRevocation(finding, actor, request.notes().trim(), now);

        finding.setStatus(FindingStatus.REMEDIATED);
        finding.setRemediatedBy(actor.getId());
        finding.setRemediatedAt(now);
        finding.setResolutionNotes(executionOutcome);
        AccessRiskFindingEntity saved = findings.save(finding);

        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "FINDING_REMEDIATED", prev, saved.getStatus().name(), actor, executionOutcome,
                saved.getSnapshotSecurityRevision(), now);
        publishOutbox("IAM_ACCESS_RISK_REMEDIATED", saved.getId(), saved.getTenantId(), saved.getPrincipalId(), now);
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse resolveFalsePositive(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        enforceCanonicalSeparation(actor, finding, "resolve");
        String prev = finding.getStatus().name();
        Instant now = clock.instant();
        finding.setStatus(FindingStatus.RESOLVED_FALSE_POSITIVE);
        finding.setVerifiedBy(actor.getId());
        finding.setVerifiedAt(now);
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "FINDING_RESOLVED_FALSE_POSITIVE", prev, saved.getStatus().name(), actor, request.notes().trim(),
                saved.getSnapshotSecurityRevision(), now);
        return toFindingResponse(saved);
    }

    @Transactional
    public FindingResponse reopenFinding(Long findingId, FindingActionRequest request, UserPrincipal actor) {
        AccessRiskFindingEntity finding = loadFindingForMutation(findingId, request.expectedVersion(), actor);
        String prev = finding.getStatus().name();
        finding.setStatus(FindingStatus.REOPENED);
        finding.setResolutionNotes(request.notes().trim());
        AccessRiskFindingEntity saved = findings.save(finding);
        recordHistory(saved.getId(), saved.getScanId(), saved.getPrincipalId(), saved.getTenantId(),
                "FINDING_REOPENED", prev, saved.getStatus().name(), actor, request.notes().trim(),
                saved.getSnapshotSecurityRevision(), clock.instant());
        return toFindingResponse(saved);
    }

    private ScanResponse executeScan(RiskScopeType scopeType, Long tenantId, ScanMode mode, UserPrincipal actor,
                                     String idempotencyKey, int batchLimit) {
        Instant now = clock.instant();
        AccessRiskScanEntity scan = scans.save(AccessRiskScanEntity.builder()
                .scanCode("RISK-SCAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .scopeType(scopeType)
                .tenantId(tenantId)
                .triggeredBy(actor == null ? null : actor.getId())
                .scanMode(mode)
                .status(ScanStatus.RUNNING)
                .startedAt(now)
                .idempotencyKey(idempotencyKey)
                .build());

        List<RiskDetectionPolicyEntity> activePolicies = policies.findActiveApplicable(PolicyStatus.ACTIVE, tenantId);
        Map<RiskCategory, RiskDetectionPolicyEntity> policyByCategory = new EnumMap<>(RiskCategory.class);
        for (RiskDetectionPolicyEntity policy : activePolicies) {
            policyByCategory.putIfAbsent(policy.getRiskCategory(), policy);
        }

        List<RoleAssignmentEntity> activeRoles = roleAssignments.findAll().stream()
                .filter(r -> r.getStatus() == AssignmentStatus.ACTIVE)
                .filter(r -> tenantId == null || Objects.equals(r.getTenantId(), tenantId))
                .limit(batchLimit)
                .toList();
        List<PermissionGrantEntity> activeGrants = permissionGrants.findAll().stream()
                .filter(g -> g.getStatus() == AssignmentStatus.ACTIVE)
                .filter(g -> tenantId == null || Objects.equals(g.getTenantId(), tenantId))
                .limit(batchLimit)
                .toList();

        Map<Long, User> userCache = new HashMap<>();
        Set<String> validRoleKeys = roleRegistry.definitions().stream()
                .map(r -> r.canonicalId().toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        Set<String> validPermissionKeys = permissionRegistry.definitions().stream()
                .map(p -> p.canonicalId().toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        Set<Long> activeEnrolledPrincipals = governanceEnrollments.findAll().stream()
                .filter(e -> e.getStatus() != null && "ACTIVE".equalsIgnoreCase(e.getStatus().name()))
                .filter(e -> e.getValidUntil() == null || !e.getValidUntil().isBefore(now))
                .map(GovernanceEnrollmentEntity::getPrincipalId)
                .collect(java.util.stream.Collectors.toSet());
        List<SodRuleEntity> activeSodRules = sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, tenantId);

        int[] counters = new int[2]; // [detected, deduplicated]

        // 1. Expired/stale, orphaned, terminated membership, and unused permission checks on role assignments
        Map<Long, List<RoleAssignmentEntity>> rolesByPrincipal = new HashMap<>();
        for (RoleAssignmentEntity ra : activeRoles) {
            rolesByPrincipal.computeIfAbsent(ra.getPrincipalId(), k -> new ArrayList<>()).add(ra);
            User user = userCache.computeIfAbsent(ra.getPrincipalId(), id -> users.findById(id).orElse(null));

            if (ra.getExpiresAt() != null && ra.getExpiresAt().isBefore(now)) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.EXPIRED_STALE_AUTHORITY),
                        RiskCategory.EXPIRED_STALE_AUTHORITY, RiskSeverity.HIGH, ra.getPrincipalId(), ra.getTenantId(),
                        "ROLE_ASSIGNMENT", ra.getId(), ra.getCanonicalRole(), TelemetryStatus.SUFFICIENT,
                        "{\"expiresAt\":\"" + ra.getExpiresAt() + "\"}",
                        "Review and revoke expired role assignment", FindingStatus.VERIFIED, actor, now, counters);
            }
            if (user == null || !validRoleKeys.contains(ra.getCanonicalRole().toUpperCase(Locale.ROOT))) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.ORPHANED_ASSIGNMENT),
                        RiskCategory.ORPHANED_ASSIGNMENT, RiskSeverity.HIGH, ra.getPrincipalId(), ra.getTenantId(),
                        "ROLE_ASSIGNMENT", ra.getId(), ra.getCanonicalRole(), TelemetryStatus.SUFFICIENT,
                        "{\"reason\":\"Missing principal or unregistered canonical role\"}",
                        "Revoke orphaned role assignment", FindingStatus.VERIFIED, actor, now, counters);
            }
            if (isTerminatedAccess(user, ra.getTenantId())) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.TERMINATED_MEMBERSHIP),
                        RiskCategory.TERMINATED_MEMBERSHIP, RiskSeverity.CRITICAL, ra.getPrincipalId(), ra.getTenantId(),
                        "ROLE_ASSIGNMENT", ra.getId(), ra.getCanonicalRole(), TelemetryStatus.SUFFICIENT,
                        "{\"reason\":\"Principal disabled/deleted or company membership inactive\"}",
                        "Revoke terminated membership role assignment", FindingStatus.VERIFIED, actor, now, counters);
            }
        }

        // 2. Permission grant checks (expired, orphaned, terminated, unused/insufficient telemetry)
        Map<Long, List<PermissionGrantEntity>> grantsByPrincipal = new HashMap<>();
        for (PermissionGrantEntity pg : activeGrants) {
            grantsByPrincipal.computeIfAbsent(pg.getPrincipalId(), k -> new ArrayList<>()).add(pg);
            User user = userCache.computeIfAbsent(pg.getPrincipalId(), id -> users.findById(id).orElse(null));

            if (pg.getExpiresAt() != null && pg.getExpiresAt().isBefore(now)) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.EXPIRED_STALE_AUTHORITY),
                        RiskCategory.EXPIRED_STALE_AUTHORITY, RiskSeverity.HIGH, pg.getPrincipalId(), pg.getTenantId(),
                        "PERMISSION_GRANT", pg.getId(), pg.getCanonicalPermission(), TelemetryStatus.SUFFICIENT,
                        "{\"expiresAt\":\"" + pg.getExpiresAt() + "\"}",
                        "Review and revoke expired permission grant", FindingStatus.VERIFIED, actor, now, counters);
            }
            if (user == null || !validPermissionKeys.contains(pg.getCanonicalPermission().toUpperCase(Locale.ROOT))) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.ORPHANED_ASSIGNMENT),
                        RiskCategory.ORPHANED_ASSIGNMENT, RiskSeverity.HIGH, pg.getPrincipalId(), pg.getTenantId(),
                        "PERMISSION_GRANT", pg.getId(), pg.getCanonicalPermission(), TelemetryStatus.SUFFICIENT,
                        "{\"reason\":\"Missing principal or unregistered canonical permission\"}",
                        "Revoke orphaned permission grant", FindingStatus.VERIFIED, actor, now, counters);
            }
            if (isTerminatedAccess(user, pg.getTenantId())) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.TERMINATED_MEMBERSHIP),
                        RiskCategory.TERMINATED_MEMBERSHIP, RiskSeverity.CRITICAL, pg.getPrincipalId(), pg.getTenantId(),
                        "PERMISSION_GRANT", pg.getId(), pg.getCanonicalPermission(), TelemetryStatus.SUFFICIENT,
                        "{\"reason\":\"Principal disabled/deleted or company membership inactive\"}",
                        "Revoke terminated membership permission grant", FindingStatus.VERIFIED, actor, now, counters);
            }
            RiskDetectionPolicyEntity unusedPolicy = policyByCategory.get(RiskCategory.UNUSED_PERMISSION);
            if (unusedPolicy != null) {
                recordFindingCandidate(scan, unusedPolicy,
                        RiskCategory.UNUSED_PERMISSION, unusedPolicy.getSeverity(), pg.getPrincipalId(), pg.getTenantId(),
                        "PERMISSION_GRANT", pg.getId(), pg.getCanonicalPermission(), TelemetryStatus.INSUFFICIENT_TELEMETRY,
                        "{\"telemetryGap\":\"Permission usage telemetry not available; manual verification required\"}",
                        "Verify permission usage before requesting revocation", FindingStatus.SUSPECTED, actor, now, counters);
            }
        }

        // 3. Policy-driven excessive privilege, inactive accounts, and privilege accumulation / SoD drift
        RiskDetectionPolicyEntity excessivePolicy = policyByCategory.get(RiskCategory.EXCESSIVE_PRIVILEGE);
        RiskDetectionPolicyEntity inactivePolicy = policyByCategory.get(RiskCategory.INACTIVE_ACCOUNT);
        for (Map.Entry<Long, List<RoleAssignmentEntity>> entry : rolesByPrincipal.entrySet()) {
            Long principalId = entry.getKey();
            List<RoleAssignmentEntity> principalRoles = entry.getValue();
            User user = userCache.computeIfAbsent(principalId, id -> users.findById(id).orElse(null));

            if (excessivePolicy != null && excessivePolicy.getMaxRolesThreshold() != null
                    && principalRoles.size() > excessivePolicy.getMaxRolesThreshold()) {
                recordFindingCandidate(scan, excessivePolicy, RiskCategory.EXCESSIVE_PRIVILEGE,
                        excessivePolicy.getSeverity(), principalId, tenantId, "PRINCIPAL", principalId,
                        "ROLE_COUNT_" + principalRoles.size(), TelemetryStatus.SUFFICIENT,
                        "{\"activeRoles\":" + principalRoles.size() + ",\"threshold\":" + excessivePolicy.getMaxRolesThreshold() + "}",
                        "Consolidate or revoke excess role assignments", FindingStatus.VERIFIED, actor, now, counters);
            }

            if (inactivePolicy != null && user != null && !(inactivePolicy.isExcludeServiceAccounts() && isServiceOrEmergencyIdentity(user))) {
                if (!user.isEnabled() || user.isDeleted()) {
                    recordFindingCandidate(scan, inactivePolicy, RiskCategory.INACTIVE_ACCOUNT,
                            inactivePolicy.getSeverity(), principalId, tenantId, "PRINCIPAL", principalId,
                            user.getEmail(), TelemetryStatus.SUFFICIENT,
                            "{\"enabled\":" + user.isEnabled() + ",\"deleted\":" + user.isDeleted() + "}",
                            "Deprovision assignments for inactive/disabled identity", FindingStatus.VERIFIED, actor, now, counters);
                } else {
                    recordFindingCandidate(scan, inactivePolicy, RiskCategory.INACTIVE_ACCOUNT,
                            inactivePolicy.getSeverity(), principalId, tenantId, "PRINCIPAL", principalId,
                            user.getEmail(), TelemetryStatus.INSUFFICIENT_TELEMETRY,
                            "{\"inactivityThresholdDays\":" + inactivePolicy.getInactivityDays() + ",\"telemetryGap\":\"Interactive lastLoginAt telemetry absent\"}",
                            "Verify account activity via identity telemetry before revocation", FindingStatus.SUSPECTED, actor, now, counters);
                }
            }

            // Privilege accumulation / SoD drift
            Set<String> heldRoles = principalRoles.stream()
                    .map(r -> r.getCanonicalRole().toUpperCase(Locale.ROOT))
                    .collect(java.util.stream.Collectors.toSet());
            Set<String> heldPerms = grantsByPrincipal.getOrDefault(principalId, List.of()).stream()
                    .map(g -> g.getCanonicalPermission().toUpperCase(Locale.ROOT))
                    .collect(java.util.stream.Collectors.toSet());
            for (SodRuleEntity rule : activeSodRules) {
                boolean leftHeld = heldRoles.contains(rule.getSubjectA().toUpperCase(Locale.ROOT))
                        || heldPerms.contains(rule.getSubjectA().toUpperCase(Locale.ROOT));
                boolean rightHeld = heldRoles.contains(rule.getSubjectB().toUpperCase(Locale.ROOT))
                        || heldPerms.contains(rule.getSubjectB().toUpperCase(Locale.ROOT));
                if (leftHeld && rightHeld) {
                    recordFindingCandidate(scan, policyByCategory.get(RiskCategory.PRIVILEGE_ACCUMULATION),
                            RiskCategory.PRIVILEGE_ACCUMULATION, RiskSeverity.CRITICAL, principalId, tenantId,
                            "SOD_RULE", rule.getId(), rule.getRuleCode(), TelemetryStatus.SUFFICIENT,
                            "{\"left\":\"" + rule.getSubjectA() + "\",\"right\":\"" + rule.getSubjectB() + "\"}",
                            "Resolve SoD privilege accumulation via controlled revocation", FindingStatus.VERIFIED, actor, now, counters);
                }
            }
        }

        // 4. Stale temporal access & unnecessary privileged sessions
        for (TemporalAccessRequestEntity tr : temporalRequests.findAll().stream()
                .filter(t -> t.getStatus() == TemporalStatus.ACTIVE && t.getExpiresAt() != null && t.getExpiresAt().isBefore(now))
                .filter(t -> tenantId == null || Objects.equals(t.getTenantId(), tenantId))
                .limit(batchLimit).toList()) {
            recordFindingCandidate(scan, policyByCategory.get(RiskCategory.EXPIRED_STALE_AUTHORITY),
                    RiskCategory.EXPIRED_STALE_AUTHORITY, RiskSeverity.HIGH, tr.getPrincipalId(), tr.getTenantId(),
                    "TEMPORAL_ACCESS", tr.getId(), tr.getCanonicalIdentifier(),
                    TelemetryStatus.SUFFICIENT, "{\"expiresAt\":\"" + tr.getExpiresAt() + "\"}",
                    "Expire stale temporal access request", FindingStatus.VERIFIED, actor, now, counters);
        }

        for (PrivilegedSessionEntity ps : pamSessions.findAll().stream()
                .filter(s -> s.getStatus() == PamSessionStatus.ACTIVE || s.getStatus() == PamSessionStatus.APPROVED_AWAITING_STEP_UP)
                .filter(s -> tenantId == null || Objects.equals(s.getTenantId(), tenantId))
                .limit(batchLimit).toList()) {
            boolean expired = ps.getExpiresAt() != null && ps.getExpiresAt().isBefore(now);
            boolean unenrolled = !activeEnrolledPrincipals.contains(ps.getPrincipalId());
            if (expired || unenrolled) {
                recordFindingCandidate(scan, policyByCategory.get(RiskCategory.UNNECESSARY_PRIVILEGED),
                        RiskCategory.UNNECESSARY_PRIVILEGED, RiskSeverity.CRITICAL, ps.getPrincipalId(), ps.getTenantId(),
                        "PRIVILEGED_SESSION", ps.getId(), ps.getCanonicalIdentifier(), TelemetryStatus.SUFFICIENT,
                        "{\"expired\":" + expired + ",\"unenrolled\":" + unenrolled + "}",
                        "Revoke unnecessary or expired privileged session", FindingStatus.VERIFIED, actor, now, counters);
            }
        }

        scan.setStatus(ScanStatus.COMPLETED);
        scan.setFindingsDetected(counters[0]);
        scan.setFindingsDeduplicated(counters[1]);
        scan.setCompletedAt(clock.instant());
        AccessRiskScanEntity completed = scans.save(scan);
        return toScanResponse(completed);
    }

    private void recordFindingCandidate(
            AccessRiskScanEntity scan,
            RiskDetectionPolicyEntity policy,
            RiskCategory category,
            RiskSeverity severity,
            Long principalId,
            Long tenantId,
            String targetType,
            Long sourceRecordId,
            String canonicalIdentifier,
            TelemetryStatus telemetryStatus,
            String evidenceJson,
            String recommendedAction,
            FindingStatus initialStatus,
            UserPrincipal actor,
            Instant now,
            int[] counters) {
        String safeIdentifier = canonicalIdentifier == null ? "UNKNOWN" : canonicalIdentifier;
        String fingerprint = sha256(category.name() + "|" + tenantId + "|" + principalId + "|"
                + targetType + "|" + sourceRecordId + "|" + safeIdentifier);
        if (findings.existsByFindingFingerprintAndStatusIn(fingerprint, OPEN_STATUSES)) {
            counters[1]++;
            return;
        }
        AccessRiskFindingEntity saved = findings.save(AccessRiskFindingEntity.builder()
                .scanId(scan.getId())
                .policyId(policy == null ? null : policy.getId())
                .findingFingerprint(fingerprint)
                .riskCategory(category)
                .severity(policy != null ? policy.getSeverity() : severity)
                .principalId(principalId)
                .tenantId(tenantId)
                .targetType(targetType)
                .sourceRecordId(sourceRecordId)
                .canonicalIdentifier(safeIdentifier)
                .telemetryStatus(telemetryStatus)
                .evidenceJson(evidenceJson)
                .recommendedAction(recommendedAction)
                .status(initialStatus)
                .snapshotSecurityRevision(0L)
                .createdAt(now)
                .updatedAt(now)
                .build());
        counters[0]++;
        recordHistory(saved.getId(), scan.getId(), principalId, tenantId, "FINDING_DETECTED", null,
                initialStatus.name(), actor, "Detected " + category + " for " + safeIdentifier, 0L, now);
    }

    private String performCanonicalRevocation(AccessRiskFindingEntity finding, UserPrincipal actor, String notes, Instant now) {
        Long sourceId = finding.getSourceRecordId();
        if (sourceId == null) {
            return "Remediation recorded with manual verification: " + notes;
        }
        switch (finding.getTargetType()) {
            case "ROLE_ASSIGNMENT" -> {
                Optional<RoleAssignmentEntity> opt = roleAssignments.findById(sourceId);
                if (opt.isPresent() && opt.get().getStatus() == AssignmentStatus.ACTIVE) {
                    RoleAssignmentEntity ra = opt.get();
                    ra.setStatus(AssignmentStatus.REVOKED);
                    roleAssignments.save(ra);
                    assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                            .targetType("ROLE_ASSIGNMENT")
                            .targetId(ra.getId())
                            .principalId(ra.getPrincipalId())
                            .tenantId(ra.getTenantId())
                            .action("REVOKE")
                            .actor(actor.getUsername())
                            .details("Module 48 risk finding #" + finding.getId() + ": " + notes)
                            .createdAt(now)
                            .build());
                }
                return "Revoked ROLE_ASSIGNMENT #" + sourceId + ": " + notes;
            }
            case "PERMISSION_GRANT" -> {
                Optional<PermissionGrantEntity> opt = permissionGrants.findById(sourceId);
                if (opt.isPresent() && opt.get().getStatus() == AssignmentStatus.ACTIVE) {
                    PermissionGrantEntity pg = opt.get();
                    pg.setStatus(AssignmentStatus.REVOKED);
                    permissionGrants.save(pg);
                    assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                            .targetType("PERMISSION_GRANT")
                            .targetId(pg.getId())
                            .principalId(pg.getPrincipalId())
                            .tenantId(pg.getTenantId())
                            .action("REVOKE")
                            .actor(actor.getUsername())
                            .details("Module 48 risk finding #" + finding.getId() + ": " + notes)
                            .createdAt(now)
                            .build());
                }
                return "Revoked PERMISSION_GRANT #" + sourceId + ": " + notes;
            }
            case "TEMPORAL_ACCESS" -> {
                Optional<TemporalAccessRequestEntity> opt = temporalRequests.findById(sourceId);
                if (opt.isPresent() && opt.get().getStatus() == TemporalStatus.ACTIVE) {
                    TemporalAccessRequestEntity tr = opt.get();
                    tr.setStatus(TemporalStatus.EXPIRED);
                    tr.setRevocationReason("Module 48 risk finding #" + finding.getId() + ": " + notes);
                    temporalRequests.save(tr);
                }
                return "Expired TEMPORAL_ACCESS #" + sourceId + ": " + notes;
            }
            case "PRIVILEGED_SESSION" -> {
                Optional<PrivilegedSessionEntity> opt = pamSessions.findById(sourceId);
                if (opt.isPresent() && (opt.get().getStatus() == PamSessionStatus.ACTIVE
                        || opt.get().getStatus() == PamSessionStatus.APPROVED_AWAITING_STEP_UP)) {
                    PrivilegedSessionEntity ps = opt.get();
                    ps.setStatus(PamSessionStatus.REVOKED);
                    ps.setRevokedBy(actor.getId());
                    ps.setRevokedAt(now);
                    ps.setRevocationReason("Module 48 risk finding #" + finding.getId() + ": " + notes);
                    pamSessions.save(ps);
                }
                return "Revoked PRIVILEGED_SESSION #" + sourceId + ": " + notes;
            }
            default -> {
                return "Remediation executed for " + finding.getTargetType() + ": " + notes;
            }
        }
    }

    private boolean isTerminatedAccess(User user, Long tenantId) {
        if (user != null && (!user.isEnabled() || user.isDeleted())) {
            return true;
        }
        if (tenantId == null || user == null) {
            return false;
        }
        Optional<CompanyMember> member = companyMembers.findByCompanyIdAndUserId(tenantId, user.getId());
        return member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE;
    }

    private boolean isServiceOrEmergencyIdentity(User user) {
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        return email.startsWith("svc-") || email.startsWith("service-")
                || email.startsWith("worker-") || email.startsWith("breakglass-");
    }

    private AccessRiskFindingEntity loadFindingForMutation(Long findingId, Long expectedVersion, UserPrincipal actor) {
        AccessRiskFindingEntity finding = findings.findByIdForUpdate(findingId)
                .orElseThrow(() -> new BadRequestException("Access risk finding not found: " + findingId));
        RiskScopeType scope = finding.getTenantId() == null ? RiskScopeType.PLATFORM : RiskScopeType.COMPANY;
        requireWriteAuthority(scope, finding.getTenantId(), actor);
        if (!Objects.equals(finding.getVersion(), expectedVersion)) {
            throw new BadRequestException("Optimistic concurrency conflict on finding #" + findingId);
        }
        return finding;
    }

    private void enforceCanonicalSeparation(UserPrincipal actor, AccessRiskFindingEntity finding, String action) {
        if (Objects.equals(actor.getId(), finding.getPrincipalId())) {
            throw new AccessDeniedException("Canonical-person separation prohibits subject from " + action + " own risk finding");
        }
    }

    private void validateScopeAndTenant(RiskScopeType scopeType, Long tenantId) {
        if (scopeType == RiskScopeType.PLATFORM && tenantId != null) {
            throw new BadRequestException("PLATFORM scope must not specify tenantId");
        }
        if (scopeType == RiskScopeType.COMPANY && tenantId == null) {
            throw new BadRequestException("COMPANY scope requires tenantId");
        }
    }

    private void requireReadAuthority(Long tenantId, UserPrincipal actor) {
        if (actor == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (isPlatformGovernanceReader(actor)) {
            return;
        }
        if (tenantId == null) {
            throw new AccessDeniedException("Platform risk governance scope requires platform security/audit role");
        }
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private void requireWriteAuthority(RiskScopeType scopeType, Long tenantId, UserPrincipal actor) {
        if (actor == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (actor.getRole() == Role.AUDIT_ADMIN || actor.getRole() == Role.COMPLIANCE_ADMIN) {
            throw new AccessDeniedException("Read-only audit/compliance roles cannot mutate access risk state");
        }
        if (actor.getRole() == Role.SYSTEM_ADMIN || actor.getRole() == Role.SECURITY_ADMIN) {
            return;
        }
        if (scopeType == RiskScopeType.PLATFORM || tenantId == null) {
            throw new AccessDeniedException("Platform access risk operations require SYSTEM_ADMIN or SECURITY_ADMIN");
        }
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private boolean isPlatformGovernanceReader(UserPrincipal actor) {
        Role role = actor.getRole();
        return role == Role.SYSTEM_ADMIN || role == Role.SECURITY_ADMIN
                || role == Role.AUDIT_ADMIN || role == Role.COMPLIANCE_ADMIN;
    }

    private void recordHistory(Long findingId, Long scanId, Long principalId, Long tenantId, String eventType,
                               String prevStatus, String newStatus, UserPrincipal actor, String details,
                               long securityRevision, Instant now) {
        history.save(AccessRiskHistoryEntity.builder()
                .findingId(findingId)
                .scanId(scanId)
                .principalId(principalId)
                .tenantId(tenantId)
                .eventType(eventType)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .actorId(actor == null ? null : actor.getId())
                .actorUsername(actor == null ? "SYSTEM_SCHEDULER" : actor.getUsername())
                .details(details.length() > 500 ? details.substring(0, 500) : details)
                .securityRevision(securityRevision)
                .correlationId(MDC.get("correlationId"))
                .createdAt(now)
                .build());
    }

    private void publishOutbox(String eventType, Long findingId, Long tenantId, Long principalId, Instant now) {
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .aggregateType("ACCESS_RISK_FINDING")
                .aggregateId(String.valueOf(findingId))
                .eventType(eventType)
                .payloadJson("{\"findingId\":" + findingId + ",\"tenantId\":" + tenantId + ",\"principalId\":" + principalId + "}")
                .status("PENDING")
                .attemptCount(0)
                .nextAttemptAt(now)
                .createdAt(now)
                .build());
    }

    private int clampSize(int size) {
        return Math.max(1, Math.min(size, MAX_PAGE_SIZE));
    }

    private String resolveInstanceId() {
        return "iam-risk-" + ProcessHandle.current().pid();
    }

    private String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private RiskPolicyResponse toPolicyResponse(RiskDetectionPolicyEntity e) {
        return new RiskPolicyResponse(e.getId(), e.getPolicyCode(), e.getRiskCategory(), e.getSeverity(),
                e.getScopeType(), e.getTenantId(), e.getInactivityDays(), e.getMaxRolesThreshold(),
                e.isExcludeServiceAccounts(), e.isRequireIndependentApproval(), e.isAutoRemediationEnabled(),
                e.getStatus(), e.getVersion(), e.getCreatedAt());
    }

    private ScanResponse toScanResponse(AccessRiskScanEntity e) {
        return new ScanResponse(e.getId(), e.getScanCode(), e.getScopeType(), e.getTenantId(),
                e.getScanMode(), e.getStatus(), e.getFindingsDetected(), e.getFindingsDeduplicated(),
                e.getStartedAt(), e.getCompletedAt(), e.getErrorMessage());
    }

    private FindingResponse toFindingResponse(AccessRiskFindingEntity e) {
        return new FindingResponse(e.getId(), e.getScanId(), e.getPolicyId(), e.getFindingFingerprint(),
                e.getRiskCategory(), e.getSeverity(), e.getPrincipalId(), e.getTenantId(),
                e.getTargetType(), e.getSourceRecordId(), e.getCanonicalIdentifier(),
                e.getTelemetryStatus(), e.getEvidenceJson(), e.getRecommendedAction(),
                e.getStatus(), e.getAssignedToId(), e.getApprovedBy(), e.getApprovedAt(),
                e.getRemediatedBy(), e.getRemediatedAt(), e.getVerifiedBy(), e.getVerifiedAt(),
                e.getResolutionNotes(), e.getSnapshotSecurityRevision(), e.getVersion(), e.getCreatedAt());
    }

    private RiskHistoryResponse toHistoryResponse(AccessRiskHistoryEntity e) {
        return new RiskHistoryResponse(e.getId(), e.getFindingId(), e.getScanId(), e.getPrincipalId(),
                e.getTenantId(), e.getEventType(), e.getPreviousStatus(), e.getNewStatus(),
                e.getActorId(), e.getActorUsername(), e.getDetails(), e.getSecurityRevision(), e.getCreatedAt());
    }
}
