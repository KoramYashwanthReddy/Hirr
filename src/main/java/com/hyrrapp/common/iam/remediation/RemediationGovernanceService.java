package com.hyrrapp.common.iam.remediation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.PamSessionStatus;
import com.hyrrapp.common.iam.pam.PrivilegedSessionEntity;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.risk.AccessRiskFindingEntity;
import com.hyrrapp.common.iam.risk.AccessRiskFindingRepository;
import com.hyrrapp.common.iam.risk.AccessRiskModels.FindingStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.TemporalStatus;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestEntity;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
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

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;

@Service
public class RemediationGovernanceService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 50;
    private static final String SCHEDULER_LOCK_KEY = "IAM_REMEDIATION_GOVERNANCE_PROCESSOR";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final RemediationCaseRepository cases;
    private final GovernanceExceptionRepository exceptions;
    private final RiskAcceptanceRepository acceptances;
    private final RemediationHistoryRepository history;
    private final AccessRiskFindingRepository riskFindings;
    private final UserRepository users;
    private final RoleAssignmentRepository roleAssignments;
    private final PermissionGrantRepository permissionGrants;
    private final AccessAssignmentAuditRepository assignmentAudit;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final PermissionRegistryService permissionRegistry;
    private final RoleRegistryService roleRegistry;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;

    @Autowired
    public RemediationGovernanceService(
            RemediationCaseRepository cases,
            GovernanceExceptionRepository exceptions,
            RiskAcceptanceRepository acceptances,
            RemediationHistoryRepository history,
            AccessRiskFindingRepository riskFindings,
            UserRepository users,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            PermissionRegistryService permissionRegistry,
            RoleRegistryService roleRegistry,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization) {
        this(cases, exceptions, acceptances, history, riskFindings, users, roleAssignments, permissionGrants,
                assignmentAudit, temporalRequests, pamSessions, permissionRegistry, roleRegistry,
                outboxEvents, scheduledLocks, tenantAuthorization, Clock.systemUTC());
    }

    RemediationGovernanceService(
            RemediationCaseRepository cases,
            GovernanceExceptionRepository exceptions,
            RiskAcceptanceRepository acceptances,
            RemediationHistoryRepository history,
            AccessRiskFindingRepository riskFindings,
            UserRepository users,
            RoleAssignmentRepository roleAssignments,
            PermissionGrantRepository permissionGrants,
            AccessAssignmentAuditRepository assignmentAudit,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            PermissionRegistryService permissionRegistry,
            RoleRegistryService roleRegistry,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization,
            Clock clock) {
        this.cases = cases;
        this.exceptions = exceptions;
        this.acceptances = acceptances;
        this.history = history;
        this.riskFindings = riskFindings;
        this.users = users;
        this.roleAssignments = roleAssignments;
        this.permissionGrants = permissionGrants;
        this.assignmentAudit = assignmentAudit;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.permissionRegistry = permissionRegistry;
        this.roleRegistry = roleRegistry;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RemediationDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        long openCases = countCases(tenantId, RemediationCaseStatus.OPEN);
        long planApproved = countCases(tenantId, RemediationCaseStatus.PLAN_APPROVED);
        long executed = countCases(tenantId, RemediationCaseStatus.EXECUTED);
        long verifiedClosed = countCases(tenantId, RemediationCaseStatus.VERIFIED_CLOSED);
        long escalated = countCases(tenantId, RemediationCaseStatus.ESCALATED);
        long reqExc = countExceptions(tenantId, ExceptionStatus.REQUESTED);
        long actExc = countExceptions(tenantId, ExceptionStatus.ACTIVE);
        List<ExceptionStatus> closedExc = List.of(ExceptionStatus.EXPIRED, ExceptionStatus.REVOKED);
        long expOrRevExc = tenantId == null
                ? exceptions.countByStatusIn(closedExc)
                : exceptions.countByTenantIdAndStatusIn(tenantId, closedExc);
        long acceptedRisks = tenantId == null
                ? acceptances.countByStatus(RiskAcceptanceStatus.ACCEPTED)
                : acceptances.countByTenantIdAndStatus(tenantId, RiskAcceptanceStatus.ACCEPTED);

        return new RemediationDashboardResponse(
                openCases, planApproved, executed, verifiedClosed, escalated,
                reqExc, actExc, expOrRevExc, acceptedRisks, false, false, collectRecoveryBlockers()
        );
    }

    @Transactional
    public RemediationCaseResponse createCase(CreateRemediationCaseRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<RemediationCaseEntity> existing = cases.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) return toCaseResponse(existing.get());
        }
        if (users.findById(request.principalId()).isEmpty()) {
            throw new BadRequestException("Principal user not found: " + request.principalId());
        }

        Instant now = clock.instant();
        RemediationCaseEntity saved = cases.save(RemediationCaseEntity.builder()
                .caseCode("REM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .sourceType(request.sourceType())
                .sourceRecordId(request.sourceRecordId())
                .principalId(request.principalId())
                .tenantId(request.tenantId())
                .scopeType(request.scopeType())
                .targetType(request.targetType())
                .targetRecordId(request.targetRecordId())
                .canonicalIdentifier(request.canonicalIdentifier().trim())
                .severity(request.severity())
                .ownerId(request.ownerId())
                .dueAt(request.dueAt())
                .status(RemediationCaseStatus.OPEN)
                .idempotencyKey(request.idempotencyKey() == null ? null : request.idempotencyKey().trim())
                .createdAt(now)
                .updatedAt(now)
                .build());

        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "CASE_CREATED", null, RemediationCaseStatus.OPEN.name(), actor,
                "Created remediation case " + saved.getCaseCode(), now);
        return toCaseResponse(saved);
    }

    @Transactional
    public RemediationCaseResponse createCaseFromRiskFinding(Long findingId, Instant dueAt, UserPrincipal actor) {
        AccessRiskFindingEntity finding = riskFindings.findById(findingId)
                .orElseThrow(() -> new BadRequestException("Access risk finding not found: " + findingId));
        if (finding.getStatus() == FindingStatus.SUSPECTED) {
            throw new BadRequestException("Cannot create remediation case from unverified SUSPECTED finding #" + findingId);
        }
        GovernanceScopeType scope = finding.getTenantId() == null ? GovernanceScopeType.PLATFORM : GovernanceScopeType.COMPANY;
        TargetType targetType = switch (finding.getTargetType()) {
            case "ROLE_ASSIGNMENT" -> TargetType.ROLE_ASSIGNMENT;
            case "PERMISSION_GRANT" -> TargetType.PERMISSION_GRANT;
            case "TEMPORAL_ACCESS" -> TargetType.TEMPORAL_ACCESS;
            case "PRIVILEGED_SESSION" -> TargetType.PRIVILEGED_SESSION;
            default -> TargetType.POLICY_CONTROL;
        };
        SeverityLevel severity = SeverityLevel.valueOf(finding.getSeverity().name());
        return createCase(new CreateRemediationCaseRequest(
                RemediationSourceType.ACCESS_RISK_M48, finding.getId(), finding.getPrincipalId(),
                scope, finding.getTenantId(), targetType, finding.getSourceRecordId(),
                finding.getCanonicalIdentifier(), severity, actor.getId(), dueAt,
                "finding-" + finding.getId()
        ), actor);
    }

    @Transactional(readOnly = true)
    public PageResponse<RemediationCaseResponse> listCases(Long tenantId, RemediationCaseStatus status, int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<RemediationCaseEntity> result = cases.findFiltered(tenantId, status, PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toCaseResponse);
    }

    @Transactional
    public RemediationCaseResponse submitPlan(Long caseId, RemediationCaseActionRequest request, UserPrincipal actor) {
        RemediationCaseEntity c = loadCaseForMutation(caseId, request.expectedVersion(), actor);
        if (request.ownerId() != null) {
            if (Objects.equals(request.ownerId(), c.getPrincipalId())) {
                throw new BadRequestException("Subject principal cannot own their own remediation case");
            }
            c.setOwnerId(request.ownerId());
        }
        String prev = c.getStatus().name();
        c.setPlanSummary(request.notes().trim());
        c.setStatus(RemediationCaseStatus.PLAN_SUBMITTED);
        RemediationCaseEntity saved = cases.save(c);
        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "PLAN_SUBMITTED", prev, saved.getStatus().name(), actor, request.notes().trim(), clock.instant());
        return toCaseResponse(saved);
    }

    @Transactional
    public RemediationCaseResponse approvePlan(Long caseId, RemediationCaseActionRequest request, UserPrincipal actor) {
        RemediationCaseEntity c = loadCaseForMutation(caseId, request.expectedVersion(), actor);
        if (Objects.equals(actor.getId(), c.getPrincipalId()) || Objects.equals(actor.getId(), c.getOwnerId())) {
            throw new AccessDeniedException("Independent approval required; subject or owner cannot approve remediation plan");
        }
        if (c.getStatus() != RemediationCaseStatus.PLAN_SUBMITTED && c.getStatus() != RemediationCaseStatus.OPEN) {
            throw new BadRequestException("Case must be OPEN or PLAN_SUBMITTED before plan approval");
        }
        String prev = c.getStatus().name();
        Instant now = clock.instant();
        c.setPlanApprovedBy(actor.getId());
        c.setPlanApprovedAt(now);
        c.setStatus(RemediationCaseStatus.PLAN_APPROVED);
        RemediationCaseEntity saved = cases.save(c);
        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "PLAN_APPROVED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        return toCaseResponse(saved);
    }

    @Transactional
    public RemediationCaseResponse executeRemediation(Long caseId, RemediationCaseActionRequest request, UserPrincipal actor) {
        RemediationCaseEntity c = loadCaseForMutation(caseId, request.expectedVersion(), actor);
        if (c.getStatus() != RemediationCaseStatus.PLAN_APPROVED && c.getStatus() != RemediationCaseStatus.ESCALATED) {
            throw new BadRequestException("Remediation plan must be approved before execution");
        }
        if (c.getPlanApprovedBy() == null) {
            throw new BadRequestException("Missing plan approval metadata");
        }
        if (Objects.equals(actor.getId(), c.getPrincipalId()) || Objects.equals(actor.getId(), c.getPlanApprovedBy())) {
            throw new AccessDeniedException("Maker-checker separation requires executor != approver and executor != principal");
        }

        Instant now = clock.instant();
        String prev = c.getStatus().name();
        revokeTargetAccess(c, actor, request.notes().trim(), now);

        c.setExecutedBy(actor.getId());
        c.setExecutedAt(now);
        c.setStatus(RemediationCaseStatus.EXECUTED);
        c.setResidualRiskNotes(request.notes().trim());
        RemediationCaseEntity saved = cases.save(c);
        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "REMEDIATION_EXECUTED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        publishOutbox("IAM_REMEDIATION_EXECUTED", saved.getId(), saved.getTenantId(), saved.getPrincipalId(), now);
        return toCaseResponse(saved);
    }

    @Transactional
    public RemediationCaseResponse verifyRemediation(Long caseId, RemediationCaseActionRequest request, UserPrincipal actor) {
        RemediationCaseEntity c = loadCaseForMutation(caseId, request.expectedVersion(), actor);
        if (c.getStatus() != RemediationCaseStatus.EXECUTED) {
            throw new BadRequestException("Remediation must be EXECUTED before independent verification");
        }
        if (Objects.equals(actor.getId(), c.getExecutedBy()) || Objects.equals(actor.getId(), c.getPrincipalId())) {
            throw new AccessDeniedException("Independent verifier required; executor or principal cannot self-verify");
        }
        if (isTargetStillActive(c)) {
            c.setStatus(RemediationCaseStatus.EXECUTION_BLOCKED);
            RemediationCaseEntity blocked = cases.save(c);
            recordHistory(blocked.getId(), null, null, blocked.getPrincipalId(), blocked.getTenantId(),
                    "VERIFICATION_FAILED", RemediationCaseStatus.EXECUTED.name(), blocked.getStatus().name(),
                    actor, "Target access is still ACTIVE; remediation verification failed", clock.instant());
            return toCaseResponse(blocked);
        }

        Instant now = clock.instant();
        String prev = c.getStatus().name();
        c.setVerifiedBy(actor.getId());
        c.setVerifiedAt(now);
        c.setStatus(RemediationCaseStatus.VERIFIED_CLOSED);
        c.setResidualRiskNotes(request.notes().trim());
        RemediationCaseEntity saved = cases.save(c);
        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "REMEDIATION_VERIFIED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        return toCaseResponse(saved);
    }

    @Transactional
    public RemediationCaseResponse reopenCase(Long caseId, RemediationCaseActionRequest request, UserPrincipal actor) {
        RemediationCaseEntity c = loadCaseForMutation(caseId, request.expectedVersion(), actor);
        String prev = c.getStatus().name();
        c.setStatus(RemediationCaseStatus.REOPENED);
        c.setReopenCount(c.getReopenCount() + 1);
        c.setResidualRiskNotes(request.notes().trim());
        RemediationCaseEntity saved = cases.save(c);
        recordHistory(saved.getId(), null, null, saved.getPrincipalId(), saved.getTenantId(),
                "CASE_REOPENED", prev, saved.getStatus().name(), actor, request.notes().trim(), clock.instant());
        return toCaseResponse(saved);
    }

    @Transactional
    public GovernanceExceptionResponse requestException(RequestExceptionRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<GovernanceExceptionEntity> existing = exceptions.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) return toExceptionResponse(existing.get());
        }
        if (!request.expiresAt().isAfter(request.effectiveFrom())) {
            throw new BadRequestException("Exception expiresAt must be after effectiveFrom");
        }
        boolean isProtected = permissionRegistry.definitions().stream()
                .anyMatch(p -> p.canonicalId().equalsIgnoreCase(request.canonicalIdentifier().trim())
                        && p.sensitivity() == PermissionRegistryModels.Sensitivity.PROTECTED);
        if (isProtected) {
            throw new AccessDeniedException("Protected permissions are prohibited from governance exceptions");
        }

        Instant now = clock.instant();
        GovernanceExceptionEntity saved = exceptions.save(GovernanceExceptionEntity.builder()
                .exceptionCode("EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .remediationCaseId(request.remediationCaseId())
                .policyReference(request.policyReference().trim())
                .principalId(request.principalId())
                .tenantId(request.tenantId())
                .scopeType(request.scopeType())
                .targetType(request.targetType())
                .canonicalIdentifier(request.canonicalIdentifier().trim())
                .resourceScope(request.resourceScope().trim())
                .requesterId(actor.getId())
                .businessJustification(request.businessJustification().trim())
                .compensatingControl(request.compensatingControl().trim())
                .evidenceReference(request.evidenceReference().trim())
                .riskLevel(request.riskLevel())
                .status(ExceptionStatus.REQUESTED)
                .effectiveFrom(request.effectiveFrom())
                .expiresAt(request.expiresAt())
                .reassessmentDueAt(request.reassessmentDueAt())
                .idempotencyKey(request.idempotencyKey() == null ? null : request.idempotencyKey().trim())
                .createdAt(now)
                .updatedAt(now)
                .build());

        recordHistory(saved.getRemediationCaseId(), saved.getId(), null, saved.getPrincipalId(), saved.getTenantId(),
                "EXCEPTION_REQUESTED", null, ExceptionStatus.REQUESTED.name(), actor,
                "Requested exception " + saved.getExceptionCode() + " for " + saved.getCanonicalIdentifier(), now);
        return toExceptionResponse(saved);
    }

    @Transactional
    public GovernanceExceptionResponse decideException(Long exceptionId, ExceptionDecisionRequest request, UserPrincipal actor) {
        rejectReadOnlyActor(actor);
        GovernanceExceptionEntity ex = exceptions.findByIdForUpdate(exceptionId)
                .orElseThrow(() -> new BadRequestException("Governance exception not found: " + exceptionId));
        requireWriteAuthority(ex.getScopeType(), ex.getTenantId(), actor);
        if (ex.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on exception #" + exceptionId);
        }
        if (Objects.equals(actor.getId(), ex.getRequesterId()) || Objects.equals(actor.getId(), ex.getPrincipalId())) {
            throw new AccessDeniedException("Independent approval required; requester or subject cannot approve exception");
        }
        if (ex.getStatus() != ExceptionStatus.REQUESTED) {
            throw new BadRequestException("Exception must be in REQUESTED state");
        }

        Instant now = clock.instant();
        String prev = ex.getStatus().name();
        if (Boolean.TRUE.equals(request.approved())) {
            if (!ex.getExpiresAt().isAfter(now)) {
                ex.setStatus(ExceptionStatus.EXPIRED);
            } else {
                ex.setStatus(ex.getEffectiveFrom().isAfter(now) ? ExceptionStatus.APPROVED : ExceptionStatus.ACTIVE);
            }
            ex.setApprovedBy(actor.getId());
            ex.setApprovedAt(now);
        } else {
            ex.setStatus(ExceptionStatus.REJECTED);
        }
        GovernanceExceptionEntity saved = exceptions.save(ex);
        recordHistory(saved.getRemediationCaseId(), saved.getId(), null, saved.getPrincipalId(), saved.getTenantId(),
                "EXCEPTION_DECIDED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        return toExceptionResponse(saved);
    }

    @Transactional
    public GovernanceExceptionResponse renewException(Long exceptionId, RenewExceptionRequest request, UserPrincipal actor) {
        rejectReadOnlyActor(actor);
        GovernanceExceptionEntity ex = exceptions.findByIdForUpdate(exceptionId)
                .orElseThrow(() -> new BadRequestException("Governance exception not found: " + exceptionId));
        requireWriteAuthority(ex.getScopeType(), ex.getTenantId(), actor);
        if (ex.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on exception #" + exceptionId);
        }
        if (!request.newExpiresAt().isAfter(clock.instant())) {
            throw new BadRequestException("Renewal newExpiresAt must be in the future");
        }
        String prev = ex.getStatus().name();
        ex.setStatus(ExceptionStatus.REQUESTED);
        ex.setApprovedBy(null);
        ex.setApprovedAt(null);
        ex.setExpiresAt(request.newExpiresAt());
        ex.setBusinessJustification(request.businessJustification().trim());
        ex.setRenewalCount(ex.getRenewalCount() + 1);
        GovernanceExceptionEntity saved = exceptions.save(ex);
        recordHistory(saved.getRemediationCaseId(), saved.getId(), null, saved.getPrincipalId(), saved.getTenantId(),
                "EXCEPTION_RENEWAL_REQUESTED", prev, saved.getStatus().name(), actor,
                "Fresh approval required for renewal #" + saved.getRenewalCount(), clock.instant());
        return toExceptionResponse(saved);
    }

    @Transactional
    public GovernanceExceptionResponse revokeException(Long exceptionId, RemediationCaseActionRequest request, UserPrincipal actor) {
        rejectReadOnlyActor(actor);
        GovernanceExceptionEntity ex = exceptions.findByIdForUpdate(exceptionId)
                .orElseThrow(() -> new BadRequestException("Governance exception not found: " + exceptionId));
        requireWriteAuthority(ex.getScopeType(), ex.getTenantId(), actor);
        if (ex.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on exception #" + exceptionId);
        }
        String prev = ex.getStatus().name();
        Instant now = clock.instant();
        ex.setStatus(ExceptionStatus.REVOKED);
        ex.setRevokedBy(actor.getId());
        ex.setRevokedAt(now);
        ex.setRevocationReason(request.notes().trim());
        GovernanceExceptionEntity saved = exceptions.save(ex);
        recordHistory(saved.getRemediationCaseId(), saved.getId(), null, saved.getPrincipalId(), saved.getTenantId(),
                "EXCEPTION_REVOKED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        return toExceptionResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<GovernanceExceptionResponse> listExceptions(Long tenantId, ExceptionStatus status, int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<GovernanceExceptionEntity> result = exceptions.findFiltered(tenantId, status, PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toExceptionResponse);
    }

    @Transactional
    public RiskAcceptanceResponse requestRiskAcceptance(RequestRiskAcceptanceRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());
        Instant now = clock.instant();
        RiskAcceptanceEntity saved = acceptances.save(RiskAcceptanceEntity.builder()
                .acceptanceCode("RA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .remediationCaseId(request.remediationCaseId())
                .exceptionId(request.exceptionId())
                .principalId(request.principalId())
                .tenantId(request.tenantId())
                .scopeType(request.scopeType())
                .residualRiskLevel(request.residualRiskLevel())
                .businessJustification(request.businessJustification().trim())
                .compensatingControl(request.compensatingControl().trim())
                .requestedBy(actor.getId())
                .reviewDueAt(request.reviewDueAt())
                .expiresAt(request.expiresAt())
                .status(RiskAcceptanceStatus.PENDING_APPROVAL)
                .createdAt(now)
                .updatedAt(now)
                .build());
        recordHistory(saved.getRemediationCaseId(), saved.getExceptionId(), saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "RISK_ACCEPTANCE_REQUESTED", null, saved.getStatus().name(), actor,
                "Requested formal risk acceptance " + saved.getAcceptanceCode(), now);
        return toAcceptanceResponse(saved);
    }

    @Transactional
    public RiskAcceptanceResponse approveRiskAcceptance(Long acceptanceId, ExceptionDecisionRequest request, UserPrincipal actor) {
        rejectReadOnlyActor(actor);
        RiskAcceptanceEntity ra = acceptances.findByIdForUpdate(acceptanceId)
                .orElseThrow(() -> new BadRequestException("Risk acceptance not found: " + acceptanceId));
        requireWriteAuthority(ra.getScopeType(), ra.getTenantId(), actor);
        if (ra.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on risk acceptance #" + acceptanceId);
        }
        if (Objects.equals(actor.getId(), ra.getRequestedBy()) || Objects.equals(actor.getId(), ra.getPrincipalId())) {
            throw new AccessDeniedException("Independent approver required; requester or subject cannot self-accept risk");
        }
        String prev = ra.getStatus().name();
        Instant now = clock.instant();
        ra.setStatus(Boolean.TRUE.equals(request.approved()) ? RiskAcceptanceStatus.ACCEPTED : RiskAcceptanceStatus.REJECTED);
        ra.setApprovedBy(actor.getId());
        ra.setApprovedAt(now);
        RiskAcceptanceEntity saved = acceptances.save(ra);
        recordHistory(saved.getRemediationCaseId(), saved.getExceptionId(), saved.getId(), saved.getPrincipalId(), saved.getTenantId(),
                "RISK_ACCEPTANCE_DECIDED", prev, saved.getStatus().name(), actor, request.notes().trim(), now);
        return toAcceptanceResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<RiskAcceptanceResponse> listRiskAcceptances(Long tenantId, RiskAcceptanceStatus status, int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<RiskAcceptanceEntity> result = acceptances.findFiltered(tenantId, status, PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toAcceptanceResponse);
    }

    @Transactional(readOnly = true)
    public List<RemediationHistoryResponse> getCaseHistory(Long caseId, UserPrincipal actor) {
        RemediationCaseEntity c = cases.findById(caseId)
                .orElseThrow(() -> new BadRequestException("Remediation case not found: " + caseId));
        requireReadAuthority(c.getTenantId(), actor);
        return history.findByRemediationCaseIdOrderByCreatedAtDescIdDesc(caseId).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional
    public int processScheduledExpirationsAndEscalations(Instant now) {
        Optional<ProcessingScheduledLockEntity> existingLock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY);
        if (existingLock.isPresent() && existingLock.get().getLockExpiresAt() != null
                && existingLock.get().getLockExpiresAt().isAfter(now)) {
            return 0;
        }
        ProcessingScheduledLockEntity lock = existingLock.orElseGet(() -> ProcessingScheduledLockEntity.builder()
                .lockKey(SCHEDULER_LOCK_KEY)
                .taskName("REMEDIATION_EXCEPTION_MONITOR")
                .build());
        lock.setLockedBy("iam-remediation-" + ProcessHandle.current().pid());
        lock.setLockExpiresAt(now.plus(LOCK_LEASE_DURATION));
        lock.setLastExecutionStart(now);
        lock.setUpdatedAt(now);
        scheduledLocks.saveAndFlush(lock);

        int count = 0;
        for (GovernanceExceptionEntity ex : exceptions.findByStatusInAndExpiresAtBefore(
                List.of(ExceptionStatus.APPROVED, ExceptionStatus.ACTIVE), now).stream().limit(SCHEDULER_BATCH_SIZE).toList()) {
            String prev = ex.getStatus().name();
            ex.setStatus(ExceptionStatus.EXPIRED);
            exceptions.save(ex);
            recordHistory(ex.getRemediationCaseId(), ex.getId(), null, ex.getPrincipalId(), ex.getTenantId(),
                    "EXCEPTION_EXPIRED", prev, ExceptionStatus.EXPIRED.name(), null,
                    "Scheduled expiration of exception " + ex.getExceptionCode(), now);
            count++;
        }
        for (RemediationCaseEntity c : cases.findByStatusInAndDueAtBefore(
                List.of(RemediationCaseStatus.OPEN, RemediationCaseStatus.PLAN_SUBMITTED, RemediationCaseStatus.PLAN_APPROVED),
                now).stream().limit(SCHEDULER_BATCH_SIZE).toList()) {
            String prev = c.getStatus().name();
            c.setStatus(RemediationCaseStatus.ESCALATED);
            c.setEscalatedAt(now);
            cases.save(c);
            recordHistory(c.getId(), null, null, c.getPrincipalId(), c.getTenantId(),
                    "CASE_ESCALATED", prev, RemediationCaseStatus.ESCALATED.name(), null,
                    "Overdue remediation case escalated", now);
            count++;
        }
        return count;
    }

    private void revokeTargetAccess(RemediationCaseEntity c, UserPrincipal actor, String notes, Instant now) {
        if (c.getTargetRecordId() == null) return;
        switch (c.getTargetType()) {
            case ROLE_ASSIGNMENT -> roleAssignments.findById(c.getTargetRecordId()).ifPresent(ra -> {
                if (ra.getStatus() == AssignmentStatus.ACTIVE) {
                    ra.setStatus(AssignmentStatus.REVOKED);
                    roleAssignments.save(ra);
                    assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                            .targetType("ROLE_ASSIGNMENT").targetId(ra.getId())
                            .principalId(ra.getPrincipalId()).tenantId(ra.getTenantId())
                            .action("REVOKE").actor(actor.getUsername())
                            .details("Module 50 case " + c.getCaseCode() + ": " + notes).createdAt(now).build());
                }
            });
            case PERMISSION_GRANT -> permissionGrants.findById(c.getTargetRecordId()).ifPresent(pg -> {
                if (pg.getStatus() == AssignmentStatus.ACTIVE) {
                    pg.setStatus(AssignmentStatus.REVOKED);
                    permissionGrants.save(pg);
                    assignmentAudit.save(AccessAssignmentAuditEntity.builder()
                            .targetType("PERMISSION_GRANT").targetId(pg.getId())
                            .principalId(pg.getPrincipalId()).tenantId(pg.getTenantId())
                            .action("REVOKE").actor(actor.getUsername())
                            .details("Module 50 case " + c.getCaseCode() + ": " + notes).createdAt(now).build());
                }
            });
            case TEMPORAL_ACCESS -> temporalRequests.findById(c.getTargetRecordId()).ifPresent(tr -> {
                if (tr.getStatus() == TemporalStatus.ACTIVE) {
                    tr.setStatus(TemporalStatus.EXPIRED);
                    tr.setRevocationReason("Module 50 case " + c.getCaseCode() + ": " + notes);
                    temporalRequests.save(tr);
                }
            });
            case PRIVILEGED_SESSION -> pamSessions.findById(c.getTargetRecordId()).ifPresent(ps -> {
                if (ps.getStatus() == PamSessionStatus.ACTIVE || ps.getStatus() == PamSessionStatus.APPROVED_AWAITING_STEP_UP) {
                    ps.setStatus(PamSessionStatus.REVOKED);
                    ps.setRevokedBy(actor.getId());
                    ps.setRevokedAt(now);
                    ps.setRevocationReason("Module 50 case " + c.getCaseCode() + ": " + notes);
                    pamSessions.save(ps);
                }
            });
            case POLICY_CONTROL -> { /* Governance-only control remediation */ }
        }
    }

    private boolean isTargetStillActive(RemediationCaseEntity c) {
        if (c.getTargetRecordId() == null) return false;
        return switch (c.getTargetType()) {
            case ROLE_ASSIGNMENT -> roleAssignments.findById(c.getTargetRecordId())
                    .map(ra -> ra.getStatus() == AssignmentStatus.ACTIVE).orElse(false);
            case PERMISSION_GRANT -> permissionGrants.findById(c.getTargetRecordId())
                    .map(pg -> pg.getStatus() == AssignmentStatus.ACTIVE).orElse(false);
            case TEMPORAL_ACCESS -> temporalRequests.findById(c.getTargetRecordId())
                    .map(tr -> tr.getStatus() == TemporalStatus.ACTIVE).orElse(false);
            case PRIVILEGED_SESSION -> pamSessions.findById(c.getTargetRecordId())
                    .map(ps -> ps.getStatus() == PamSessionStatus.ACTIVE).orElse(false);
            case POLICY_CONTROL -> false;
        };
    }

    private RemediationCaseEntity loadCaseForMutation(Long caseId, Long expectedVersion, UserPrincipal actor) {
        RemediationCaseEntity c = cases.findByIdForUpdate(caseId)
                .orElseThrow(() -> new BadRequestException("Remediation case not found: " + caseId));
        requireWriteAuthority(c.getScopeType(), c.getTenantId(), actor);
        if (!Objects.equals(c.getVersion(), expectedVersion)) {
            throw new BadRequestException("Optimistic concurrency conflict on remediation case #" + caseId);
        }
        return c;
    }

    private List<String> collectRecoveryBlockers() {
        List<String> blockers = new ArrayList<>(new DelegationAuthorityEvaluator().activationBlockers(false, false));
        if (!roleRegistry.policy().productionActivationEnabled()) blockers.add("IAM_R1_ROLE_REGISTRY_UNVERIFIED");
        if (!permissionRegistry.policy().productionActivationEnabled()) blockers.add("IAM_R2_PERMISSION_REGISTRY_UNVERIFIED");
        return blockers;
    }

    private long countCases(Long tenantId, RemediationCaseStatus status) {
        return tenantId == null ? cases.countByStatus(status) : cases.countByTenantIdAndStatus(tenantId, status);
    }

    private long countExceptions(Long tenantId, ExceptionStatus status) {
        return tenantId == null ? exceptions.countByStatus(status) : exceptions.countByTenantIdAndStatus(tenantId, status);
    }

    private void validateScopeAndTenant(GovernanceScopeType scopeType, Long tenantId) {
        if (scopeType == GovernanceScopeType.PLATFORM && tenantId != null) {
            throw new BadRequestException("PLATFORM scope must not specify tenantId");
        }
        if (scopeType == GovernanceScopeType.COMPANY && tenantId == null) {
            throw new BadRequestException("COMPANY scope requires tenantId");
        }
    }

    private void requireReadAuthority(Long tenantId, UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        Role role = actor.getRole();
        if (role == Role.SYSTEM_ADMIN || role == Role.SECURITY_ADMIN || role == Role.AUDIT_ADMIN || role == Role.COMPLIANCE_ADMIN) {
            return;
        }
        if (tenantId == null) throw new AccessDeniedException("Platform remediation scope requires platform security/audit/compliance role");
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private void rejectReadOnlyActor(UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        if (actor.getRole() == Role.AUDIT_ADMIN || actor.getRole() == Role.COMPLIANCE_ADMIN) {
            throw new AccessDeniedException("Read-only audit/compliance roles cannot mutate remediation or exception state");
        }
    }

    private void requireWriteAuthority(GovernanceScopeType scopeType, Long tenantId, UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        if (actor.getRole() == Role.AUDIT_ADMIN || actor.getRole() == Role.COMPLIANCE_ADMIN) {
            throw new AccessDeniedException("Read-only audit/compliance roles cannot mutate remediation or exception state");
        }
        if (actor.getRole() == Role.SYSTEM_ADMIN || actor.getRole() == Role.SECURITY_ADMIN) return;
        if (scopeType == GovernanceScopeType.PLATFORM || tenantId == null) {
            throw new AccessDeniedException("Platform remediation mutations require SYSTEM_ADMIN or SECURITY_ADMIN");
        }
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private void recordHistory(Long caseId, Long exceptionId, Long acceptanceId, Long principalId, Long tenantId,
                               String eventType, String prevStatus, String newStatus, UserPrincipal actor,
                               String details, Instant now) {
        history.save(RemediationHistoryEntity.builder()
                .remediationCaseId(caseId).exceptionId(exceptionId).riskAcceptanceId(acceptanceId)
                .principalId(principalId).tenantId(tenantId).eventType(eventType)
                .previousStatus(prevStatus).newStatus(newStatus)
                .actorId(actor == null ? null : actor.getId())
                .actorUsername(actor == null ? "SYSTEM_SCHEDULER" : actor.getUsername())
                .details(details.length() > 500 ? details.substring(0, 500) : details)
                .correlationId(MDC.get("correlationId")).createdAt(now).build());
    }

    private void publishOutbox(String eventType, Long aggregateId, Long tenantId, Long principalId, Instant now) {
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString()).aggregateType("REMEDIATION_CASE")
                .aggregateId(String.valueOf(aggregateId)).eventType(eventType)
                .payloadJson("{\"caseId\":" + aggregateId + ",\"tenantId\":" + tenantId + ",\"principalId\":" + principalId + "}")
                .status("PENDING").attemptCount(0).nextAttemptAt(now).createdAt(now).build());
    }

    private int clampSize(int size) { return Math.max(1, Math.min(size, MAX_PAGE_SIZE)); }

    private RemediationCaseResponse toCaseResponse(RemediationCaseEntity e) {
        return new RemediationCaseResponse(e.getId(), e.getCaseCode(), e.getSourceType(), e.getSourceRecordId(),
                e.getPrincipalId(), e.getTenantId(), e.getScopeType(), e.getTargetType(), e.getTargetRecordId(),
                e.getCanonicalIdentifier(), e.getSeverity(), e.getOwnerId(), e.getPlanSummary(),
                e.getPlanApprovedBy(), e.getPlanApprovedAt(), e.getExecutedBy(), e.getExecutedAt(),
                e.getVerifiedBy(), e.getVerifiedAt(), e.getDueAt(), e.getEscalatedAt(), e.getStatus(),
                e.getResidualRiskNotes(), e.getReopenCount(), e.getSnapshotSecurityRevision(), e.getVersion(), e.getCreatedAt());
    }

    private GovernanceExceptionResponse toExceptionResponse(GovernanceExceptionEntity e) {
        return new GovernanceExceptionResponse(e.getId(), e.getExceptionCode(), e.getRemediationCaseId(),
                e.getPolicyReference(), e.getPrincipalId(), e.getTenantId(), e.getScopeType(), e.getTargetType(),
                e.getCanonicalIdentifier(), e.getResourceScope(), e.getRequesterId(), e.getBusinessJustification(),
                e.getCompensatingControl(), e.getEvidenceReference(), e.getRiskLevel(), e.getStatus(),
                e.getApprovedBy(), e.getApprovedAt(), e.getRevokedBy(), e.getRevokedAt(), e.getRevocationReason(),
                e.getEffectiveFrom(), e.getExpiresAt(), e.getReassessmentDueAt(), e.getRenewalCount(),
                e.getVersion(), e.getCreatedAt());
    }

    private RiskAcceptanceResponse toAcceptanceResponse(RiskAcceptanceEntity e) {
        return new RiskAcceptanceResponse(e.getId(), e.getAcceptanceCode(), e.getRemediationCaseId(),
                e.getExceptionId(), e.getPrincipalId(), e.getTenantId(), e.getScopeType(),
                e.getResidualRiskLevel(), e.getBusinessJustification(), e.getCompensatingControl(),
                e.getRequestedBy(), e.getApprovedBy(), e.getApprovedAt(), e.getReviewDueAt(),
                e.getExpiresAt(), e.getStatus(), e.getVersion(), e.getCreatedAt());
    }

    private RemediationHistoryResponse toHistoryResponse(RemediationHistoryEntity e) {
        return new RemediationHistoryResponse(e.getId(), e.getRemediationCaseId(), e.getExceptionId(),
                e.getRiskAcceptanceId(), e.getPrincipalId(), e.getTenantId(), e.getEventType(),
                e.getPreviousStatus(), e.getNewStatus(), e.getActorId(), e.getActorUsername(),
                e.getDetails(), e.getCreatedAt());
    }
}
