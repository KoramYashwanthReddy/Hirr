package com.hyrrapp.common.iam.compliance;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.certification.CertificationCampaignRepository;
import com.hyrrapp.common.iam.delegation.DelegationAuthorityEvaluator;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.risk.AccessRiskFindingRepository;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@Service
public class ComplianceGovernanceService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int SCHEDULER_BATCH_SIZE = 50;
    private static final String SCHEDULER_LOCK_KEY = "IAM_COMPLIANCE_GOVERNANCE_PROCESSOR";
    private static final Duration LOCK_LEASE_DURATION = Duration.ofSeconds(55);

    private final CompliancePolicyRepository policies;
    private final ComplianceControlRepository controls;
    private final ComplianceEvidenceRepository evidenceRepo;
    private final ComplianceAssessmentRepository assessments;
    private final ComplianceAuditHistoryRepository history;
    private final UserRepository users;
    private final RoleRegistryService roleRegistry;
    private final PermissionRegistryService permissionRegistry;
    private final GovernanceEnrollmentRepository governanceEnrollments;
    private final TemporalAccessRequestRepository temporalRequests;
    private final PrivilegedSessionRepository pamSessions;
    private final SodRuleRepository sodRules;
    private final CertificationCampaignRepository certCampaigns;
    private final AccessRiskFindingRepository riskFindings;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ProcessingScheduledLockRepository scheduledLocks;
    private final TenantAuthorizationService tenantAuthorization;
    private final Clock clock;

    @Autowired
    public ComplianceGovernanceService(
            CompliancePolicyRepository policies,
            ComplianceControlRepository controls,
            ComplianceEvidenceRepository evidenceRepo,
            ComplianceAssessmentRepository assessments,
            ComplianceAuditHistoryRepository history,
            UserRepository users,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            GovernanceEnrollmentRepository governanceEnrollments,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            SodRuleRepository sodRules,
            CertificationCampaignRepository certCampaigns,
            AccessRiskFindingRepository riskFindings,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization) {
        this(policies, controls, evidenceRepo, assessments, history, users, roleRegistry, permissionRegistry,
                governanceEnrollments, temporalRequests, pamSessions, sodRules, certCampaigns, riskFindings,
                outboxEvents, scheduledLocks, tenantAuthorization, Clock.systemUTC());
    }

    ComplianceGovernanceService(
            CompliancePolicyRepository policies,
            ComplianceControlRepository controls,
            ComplianceEvidenceRepository evidenceRepo,
            ComplianceAssessmentRepository assessments,
            ComplianceAuditHistoryRepository history,
            UserRepository users,
            RoleRegistryService roleRegistry,
            PermissionRegistryService permissionRegistry,
            GovernanceEnrollmentRepository governanceEnrollments,
            TemporalAccessRequestRepository temporalRequests,
            PrivilegedSessionRepository pamSessions,
            SodRuleRepository sodRules,
            CertificationCampaignRepository certCampaigns,
            AccessRiskFindingRepository riskFindings,
            ProcessingOutboxEventRepository outboxEvents,
            ProcessingScheduledLockRepository scheduledLocks,
            TenantAuthorizationService tenantAuthorization,
            Clock clock) {
        this.policies = policies;
        this.controls = controls;
        this.evidenceRepo = evidenceRepo;
        this.assessments = assessments;
        this.history = history;
        this.users = users;
        this.roleRegistry = roleRegistry;
        this.permissionRegistry = permissionRegistry;
        this.governanceEnrollments = governanceEnrollments;
        this.temporalRequests = temporalRequests;
        this.pamSessions = pamSessions;
        this.sodRules = sodRules;
        this.certCampaigns = certCampaigns;
        this.riskFindings = riskFindings;
        this.outboxEvents = outboxEvents;
        this.scheduledLocks = scheduledLocks;
        this.tenantAuthorization = tenantAuthorization;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ComplianceDashboardResponse dashboard(Long tenantId, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        long configured = tenantId == null
                ? controls.countByImplementationState(ImplementationState.CONFIGURED)
                : controls.countByTenantIdAndImplementationState(tenantId, ImplementationState.CONFIGURED);
        long implemented = tenantId == null
                ? controls.countByImplementationState(ImplementationState.IMPLEMENTED)
                : controls.countByTenantIdAndImplementationState(tenantId, ImplementationState.IMPLEMENTED);
        long verified = tenantId == null
                ? controls.countByImplementationState(ImplementationState.VERIFIED)
                : controls.countByTenantIdAndImplementationState(tenantId, ImplementationState.VERIFIED);
        long unverified = tenantId == null
                ? controls.countByImplementationState(ImplementationState.UNVERIFIED)
                : controls.countByTenantIdAndImplementationState(tenantId, ImplementationState.UNVERIFIED);
        long effective = tenantId == null
                ? controls.countByEffectivenessStatus(EffectivenessStatus.EFFECTIVE)
                : controls.countByTenantIdAndEffectivenessStatus(tenantId, EffectivenessStatus.EFFECTIVE);
        long gaps = tenantId == null
                ? controls.countByEffectivenessStatus(EffectivenessStatus.GAP_IDENTIFIED)
                : controls.countByTenantIdAndEffectivenessStatus(tenantId, EffectivenessStatus.GAP_IDENTIFIED);
        List<EvidenceStatus> staleStates = List.of(EvidenceStatus.MISSING, EvidenceStatus.OUTDATED, EvidenceStatus.FAILED, EvidenceStatus.INCOMPLETE);
        long missingOrOutdated = tenantId == null
                ? evidenceRepo.countByEvidenceStatusIn(staleStates)
                : evidenceRepo.countByTenantIdAndEvidenceStatusIn(tenantId, staleStates);
        long validated = tenantId == null
                ? evidenceRepo.countByEvidenceStatus(EvidenceStatus.VALIDATED)
                : evidenceRepo.countByTenantIdAndEvidenceStatus(tenantId, EvidenceStatus.VALIDATED);
        long legalHold = tenantId == null
                ? evidenceRepo.countByLegalHoldTrue()
                : evidenceRepo.countByTenantIdAndLegalHoldTrue(tenantId);

        List<String> blockers = collectRecoveryBlockers();
        return new ComplianceDashboardResponse(
                configured, implemented, verified, unverified, effective, gaps,
                missingOrOutdated, validated, legalHold, false, false, blockers
        );
    }

    @Transactional(readOnly = true)
    public List<PolicyResponse> listPolicies(Long tenantId, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        return policies.findFiltered(tenantId).stream().map(this::toPolicyResponse).toList();
    }

    @Transactional
    public PolicyResponse createPolicy(CreatePolicyRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());
        Instant now = clock.instant();
        CompliancePolicyEntity saved = policies.save(CompliancePolicyEntity.builder()
                .policyCode(request.policyCode().trim().toUpperCase(Locale.ROOT))
                .title(request.title().trim())
                .policyVersion(request.policyVersion().trim())
                .scopeType(request.scopeType())
                .tenantId(request.tenantId())
                .status(PolicyStatus.DRAFT)
                .retentionDays(request.retentionDays())
                .reviewFrequencyDays(request.reviewFrequencyDays())
                .ownerId(actor.getId())
                .createdAt(now)
                .updatedAt(now)
                .build());
        recordHistory(saved.getId(), null, null, null, request.tenantId(), "POLICY_CREATED",
                null, PolicyStatus.DRAFT.name(), actor, "Created compliance policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion(), now);
        return toPolicyResponse(saved);
    }

    @Transactional
    public PolicyResponse approvePolicy(Long policyId, long expectedVersion, UserPrincipal actor) {
        CompliancePolicyEntity policy = policies.findByIdForUpdate(policyId)
                .orElseThrow(() -> new BadRequestException("Compliance policy not found: " + policyId));
        requireWriteAuthority(policy.getScopeType(), policy.getTenantId(), actor);
        if (policy.getVersion() != expectedVersion) {
            throw new BadRequestException("Optimistic concurrency conflict on policy #" + policyId);
        }
        if (Objects.equals(actor.getId(), policy.getOwnerId())) {
            throw new AccessDeniedException("Independent approval required; policy owner cannot self-approve");
        }
        String prev = policy.getStatus().name();
        Instant now = clock.instant();
        policy.setStatus(PolicyStatus.ACTIVE);
        policy.setApprovedBy(actor.getId());
        policy.setApprovedAt(now);
        CompliancePolicyEntity saved = policies.save(policy);
        recordHistory(saved.getId(), null, null, null, saved.getTenantId(), "POLICY_APPROVED",
                prev, PolicyStatus.ACTIVE.name(), actor, "Approved policy " + saved.getPolicyCode(), now);
        return toPolicyResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ControlResponse> listControls(Long tenantId, FrameworkCode frameworkCode, ImplementationState state,
                                                      int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<ComplianceControlEntity> result = controls.findFiltered(tenantId, frameworkCode, state,
                PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toControlResponse);
    }

    @Transactional
    public ControlResponse createControl(CreateControlRequest request, UserPrincipal actor) {
        requireWriteAuthority(request.scopeType(), request.tenantId(), actor);
        validateScopeAndTenant(request.scopeType(), request.tenantId());
        if (users.findById(request.ownerId()).isEmpty()) {
            throw new BadRequestException("Control owner user not found: " + request.ownerId());
        }
        if (request.policyId() != null && policies.findById(request.policyId()).isEmpty()) {
            throw new BadRequestException("Referenced compliance policy not found: " + request.policyId());
        }
        Instant now = clock.instant();
        ComplianceControlEntity saved = controls.save(ComplianceControlEntity.builder()
                .controlCode(request.controlCode().trim().toUpperCase(Locale.ROOT))
                .frameworkCode(request.frameworkCode())
                .frameworkVersion(request.frameworkVersion().trim())
                .requirementRef(request.requirementRef().trim())
                .title(request.title().trim())
                .description(request.description().trim())
                .controlDomain(request.controlDomain().trim())
                .scopeType(request.scopeType())
                .tenantId(request.tenantId())
                .policyId(request.policyId())
                .ownerId(request.ownerId())
                .implementationState(ImplementationState.CONFIGURED)
                .effectivenessStatus(EffectivenessStatus.NOT_ASSESSED)
                .reviewDueAt(request.reviewDueAt())
                .createdAt(now)
                .updatedAt(now)
                .build());
        recordHistory(request.policyId(), saved.getId(), null, null, request.tenantId(), "CONTROL_CREATED",
                null, ImplementationState.CONFIGURED.name(), actor,
                "Mapped control " + saved.getControlCode() + " -> " + saved.getFrameworkCode() + " " + saved.getRequirementRef(), now);
        return toControlResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<EvidenceResponse> listEvidence(Long tenantId, Long controlId, EvidenceStatus status,
                                                        int page, int size, UserPrincipal actor) {
        requireReadAuthority(tenantId, actor);
        Page<ComplianceEvidenceEntity> result = evidenceRepo.findFiltered(tenantId, controlId, status,
                PageRequest.of(Math.max(0, page), clampSize(size)));
        return PageResponse.of(result, this::toEvidenceResponse);
    }

    @Transactional
    public EvidenceResponse collectAutomatedEvidence(CollectEvidenceRequest request, UserPrincipal actor) {
        ComplianceControlEntity control = controls.findByIdForUpdate(request.controlId())
                .orElseThrow(() -> new BadRequestException("Compliance control not found: " + request.controlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);

        Instant now = clock.instant();
        String payloadJson = buildAutomatedEvidencePayload(request.sourceModule(), now);
        List<String> blockers = collectRecoveryBlockers();
        EvidenceStatus initialStatus = ((request.sourceModule() == SourceModule.IAM_REGISTRY
                || request.sourceModule() == SourceModule.GRANT_BOUNDARY) && !blockers.isEmpty())
                ? EvidenceStatus.INCOMPLETE
                : EvidenceStatus.COLLECTED;

        Instant expiresAt = request.freshnessDays() == null ? null : now.plus(request.freshnessDays(), ChronoUnit.DAYS);
        Instant retentionUntil = resolvePolicyRetentionUntil(control.getPolicyId(), now);

        ComplianceEvidenceEntity saved = evidenceRepo.save(ComplianceEvidenceEntity.builder()
                .evidenceCode("EVD-AUTO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .controlId(control.getId())
                .tenantId(control.getTenantId())
                .collectionMode(CollectionMode.AUTOMATED_IAM)
                .sourceModule(request.sourceModule())
                .provenanceRef("iam://" + request.sourceModule().name().toLowerCase(Locale.ROOT) + "/snapshot")
                .payloadJson(payloadJson)
                .sha256Digest(sha256(payloadJson))
                .evidenceStatus(initialStatus)
                .submittedBy(actor.getId())
                .collectedAt(now)
                .expiresAt(expiresAt)
                .retentionUntil(retentionUntil)
                .createdAt(now)
                .build());

        if (control.getImplementationState() == ImplementationState.CONFIGURED) {
            control.setImplementationState(ImplementationState.IMPLEMENTED);
            controls.save(control);
        }
        recordHistory(control.getPolicyId(), control.getId(), saved.getId(), null, control.getTenantId(),
                "EVIDENCE_COLLECTED", null, initialStatus.name(), actor,
                "Collected automated evidence from " + request.sourceModule(), now);
        return toEvidenceResponse(saved);
    }

    @Transactional
    public EvidenceResponse submitManualEvidence(SubmitManualEvidenceRequest request, UserPrincipal actor) {
        ComplianceControlEntity control = controls.findByIdForUpdate(request.controlId())
                .orElseThrow(() -> new BadRequestException("Compliance control not found: " + request.controlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);

        Instant now = clock.instant();
        String maskedPayload = maskSensitivePayload(request.payloadJson().trim());
        Instant expiresAt = request.freshnessDays() == null ? null : now.plus(request.freshnessDays(), ChronoUnit.DAYS);
        Instant retentionUntil = resolvePolicyRetentionUntil(control.getPolicyId(), now);

        ComplianceEvidenceEntity saved = evidenceRepo.save(ComplianceEvidenceEntity.builder()
                .evidenceCode("EVD-MAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .controlId(control.getId())
                .tenantId(control.getTenantId())
                .collectionMode(CollectionMode.MANUAL_SUBMISSION)
                .sourceModule(SourceModule.MANUAL)
                .provenanceRef(request.provenanceRef().trim())
                .payloadJson(maskedPayload)
                .sha256Digest(sha256(maskedPayload))
                .evidenceStatus(EvidenceStatus.COLLECTED)
                .submittedBy(actor.getId())
                .collectedAt(now)
                .expiresAt(expiresAt)
                .retentionUntil(retentionUntil)
                .maskedFieldsNote(request.maskedFieldsNote())
                .createdAt(now)
                .build());

        recordHistory(control.getPolicyId(), control.getId(), saved.getId(), null, control.getTenantId(),
                "MANUAL_EVIDENCE_SUBMITTED", null, EvidenceStatus.COLLECTED.name(), actor,
                "Submitted manual evidence " + saved.getEvidenceCode(), now);
        return toEvidenceResponse(saved);
    }

    @Transactional
    public EvidenceResponse validateEvidence(Long evidenceId, ValidateEvidenceRequest request, UserPrincipal actor) {
        ComplianceEvidenceEntity evidence = evidenceRepo.findByIdForUpdate(evidenceId)
                .orElseThrow(() -> new BadRequestException("Compliance evidence not found: " + evidenceId));
        ComplianceControlEntity control = controls.findById(evidence.getControlId())
                .orElseThrow(() -> new BadRequestException("Parent control not found: " + evidence.getControlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);

        if (evidence.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on evidence #" + evidenceId);
        }
        if (Objects.equals(actor.getId(), evidence.getSubmittedBy()) || Objects.equals(actor.getId(), control.getOwnerId())) {
            throw new AccessDeniedException("Independent validation required; submitter or control owner cannot self-certify evidence");
        }

        Instant now = clock.instant();
        String prev = evidence.getEvidenceStatus().name();
        if (!sha256(evidence.getPayloadJson()).equals(evidence.getSha256Digest())) {
            evidence.setEvidenceStatus(EvidenceStatus.FAILED);
            evidenceRepo.save(evidence);
            recordHistory(control.getPolicyId(), control.getId(), evidence.getId(), null, control.getTenantId(),
                    "EVIDENCE_INTEGRITY_FAILED", prev, EvidenceStatus.FAILED.name(), actor,
                    "SHA-256 tamper detection failed", now);
            throw new BadRequestException("Evidence integrity verification failed: SHA-256 digest mismatch");
        }
        if (evidence.getExpiresAt() != null && evidence.getExpiresAt().isBefore(now)) {
            evidence.setEvidenceStatus(EvidenceStatus.OUTDATED);
            ComplianceEvidenceEntity outdated = evidenceRepo.save(evidence);
            recordHistory(control.getPolicyId(), control.getId(), evidence.getId(), null, control.getTenantId(),
                    "EVIDENCE_OUTDATED", prev, EvidenceStatus.OUTDATED.name(), actor, "Evidence expired before validation", now);
            return toEvidenceResponse(outdated);
        }

        EvidenceStatus nextStatus = Boolean.TRUE.equals(request.approved()) ? EvidenceStatus.VALIDATED : EvidenceStatus.REJECTED;
        evidence.setEvidenceStatus(nextStatus);
        evidence.setValidatedBy(actor.getId());
        evidence.setValidatedAt(now);
        ComplianceEvidenceEntity saved = evidenceRepo.save(evidence);
        recordHistory(control.getPolicyId(), control.getId(), saved.getId(), null, control.getTenantId(),
                "EVIDENCE_VALIDATED", prev, nextStatus.name(), actor, request.notes().trim(), now);
        return toEvidenceResponse(saved);
    }

    @Transactional
    public EvidenceResponse updateLegalHold(Long evidenceId, LegalHoldRequest request, UserPrincipal actor) {
        ComplianceEvidenceEntity evidence = evidenceRepo.findByIdForUpdate(evidenceId)
                .orElseThrow(() -> new BadRequestException("Compliance evidence not found: " + evidenceId));
        ComplianceControlEntity control = controls.findById(evidence.getControlId())
                .orElseThrow(() -> new BadRequestException("Parent control not found: " + evidence.getControlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);
        if (evidence.getVersion() != request.expectedVersion()) {
            throw new BadRequestException("Optimistic concurrency conflict on evidence #" + evidenceId);
        }
        evidence.setLegalHold(Boolean.TRUE.equals(request.enabled()));
        evidence.setLegalHoldReason(request.reason().trim());
        ComplianceEvidenceEntity saved = evidenceRepo.save(evidence);
        recordHistory(control.getPolicyId(), control.getId(), saved.getId(), null, control.getTenantId(),
                "LEGAL_HOLD_UPDATED", saved.getEvidenceStatus().name(), saved.getEvidenceStatus().name(), actor,
                "Legal hold=" + saved.isLegalHold() + ": " + request.reason().trim(), clock.instant());
        return toEvidenceResponse(saved);
    }

    @Transactional
    public void deleteEvidence(Long evidenceId, UserPrincipal actor) {
        ComplianceEvidenceEntity evidence = evidenceRepo.findByIdForUpdate(evidenceId)
                .orElseThrow(() -> new BadRequestException("Compliance evidence not found: " + evidenceId));
        ComplianceControlEntity control = controls.findById(evidence.getControlId())
                .orElseThrow(() -> new BadRequestException("Parent control not found: " + evidence.getControlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);
        Instant now = clock.instant();
        if (evidence.isLegalHold() || (evidence.getRetentionUntil() != null && evidence.getRetentionUntil().isAfter(now))
                || evidence.getEvidenceStatus() == EvidenceStatus.VALIDATED) {
            throw new AccessDeniedException("Evidence under legal hold, active retention, or validated state cannot be deleted");
        }
        evidenceRepo.delete(evidence);
        recordHistory(control.getPolicyId(), control.getId(), evidenceId, null, control.getTenantId(),
                "EVIDENCE_DELETED", evidence.getEvidenceStatus().name(), "DELETED", actor,
                "Deleted unvalidated/expired evidence " + evidence.getEvidenceCode(), now);
    }

    @Transactional
    public AssessmentResponse assessControl(AssessControlRequest request, UserPrincipal actor) {
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<ComplianceAssessmentEntity> existing = assessments.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                return toAssessmentResponse(existing.get());
            }
        }
        ComplianceControlEntity control = controls.findByIdForUpdate(request.controlId())
                .orElseThrow(() -> new BadRequestException("Compliance control not found: " + request.controlId()));
        requireWriteAuthority(control.getScopeType(), control.getTenantId(), actor);
        if (Objects.equals(actor.getId(), control.getOwnerId())) {
            throw new AccessDeniedException("Control owner cannot self-assess compliance effectiveness");
        }

        Instant now = clock.instant();
        List<ComplianceEvidenceEntity> controlEvidence = evidenceRepo.findByControlIdOrderByCollectedAtDescIdDesc(control.getId());
        boolean hasValidFreshEvidence = controlEvidence.stream()
                .anyMatch(e -> e.getEvidenceStatus() == EvidenceStatus.VALIDATED
                        && (e.getExpiresAt() == null || !e.getExpiresAt().isBefore(now))
                        && sha256(e.getPayloadJson()).equals(e.getSha256Digest()));

        EffectivenessStatus effectiveResult = request.effectivenessResult();
        AssessmentStatus assessmentStatus = AssessmentStatus.COMPLETED;
        String gapSummary = request.gapSummary();

        if (!hasValidFreshEvidence || !collectRecoveryBlockers().isEmpty() && control.getControlDomain().startsWith("IAM_R")) {
            effectiveResult = EffectivenessStatus.GAP_IDENTIFIED;
            assessmentStatus = AssessmentStatus.GAP_OPEN;
            control.setImplementationState(ImplementationState.UNVERIFIED);
            if (gapSummary == null || gapSummary.isBlank()) {
                gapSummary = "Missing, outdated, or unverified supporting evidence / unresolved IAM recovery gates";
            }
        } else if (effectiveResult == EffectivenessStatus.EFFECTIVE) {
            control.setImplementationState(ImplementationState.VERIFIED);
        } else {
            assessmentStatus = AssessmentStatus.GAP_OPEN;
        }

        control.setEffectivenessStatus(effectiveResult);
        control.setLastAssessedAt(now);
        controls.save(control);

        String snapshotDigest = sha256(controlEvidence.stream().map(ComplianceEvidenceEntity::getSha256Digest)
                .reduce("", (a, b) -> a + "|" + b));
        ComplianceAssessmentEntity saved = assessments.save(ComplianceAssessmentEntity.builder()
                .assessmentCode("ASM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .controlId(control.getId())
                .tenantId(control.getTenantId())
                .assessorId(actor.getId())
                .assessmentStatus(assessmentStatus)
                .effectivenessResult(effectiveResult)
                .gapSummary(gapSummary)
                .remediationPlan(request.remediationPlan())
                .evidenceSnapshotDigest(snapshotDigest)
                .assessedAt(now)
                .idempotencyKey(request.idempotencyKey() == null ? null : request.idempotencyKey().trim())
                .createdAt(now)
                .updatedAt(now)
                .build());

        recordHistory(control.getPolicyId(), control.getId(), null, saved.getId(), control.getTenantId(),
                "CONTROL_ASSESSED", null, effectiveResult.name(), actor,
                "Assessed control " + control.getControlCode() + " as " + effectiveResult, now);
        publishOutbox("IAM_COMPLIANCE_ASSESSED", saved.getId(), control.getTenantId(), control.getId(), now);
        return toAssessmentResponse(saved);
    }

    @Transactional
    public EvidencePackageExportResponse exportEvidencePackage(Long controlId, UserPrincipal actor) {
        ComplianceControlEntity control = controls.findById(controlId)
                .orElseThrow(() -> new BadRequestException("Compliance control not found: " + controlId));
        requireReadAuthority(control.getTenantId(), actor);
        Instant now = clock.instant();
        List<EvidenceResponse> items = evidenceRepo.findByControlIdOrderByCollectedAtDescIdDesc(controlId).stream()
                .map(this::toEvidenceResponse)
                .toList();
        String pkgDigest = sha256(control.getControlCode() + "|" + items.size() + "|" + now);
        recordHistory(control.getPolicyId(), controlId, null, null, control.getTenantId(),
                "EVIDENCE_PACKAGE_EXPORTED", control.getImplementationState().name(), control.getImplementationState().name(),
                actor, "Exported audit evidence package (" + items.size() + " items, digest=" + pkgDigest.substring(0, 12) + ")", now);
        return new EvidencePackageExportResponse(control.getId(), control.getControlCode(), control.getFrameworkCode(),
                control.getFrameworkVersion(), actor.getUsername(), now, pkgDigest, items.size(), items);
    }

    @Transactional(readOnly = true)
    public List<ComplianceHistoryResponse> getControlHistory(Long controlId, UserPrincipal actor) {
        ComplianceControlEntity control = controls.findById(controlId)
                .orElseThrow(() -> new BadRequestException("Compliance control not found: " + controlId));
        requireReadAuthority(control.getTenantId(), actor);
        return history.findByControlIdOrderByCreatedAtDescIdDesc(controlId).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional
    public int processScheduledFreshnessAndReviews(Instant now) {
        Optional<ProcessingScheduledLockEntity> existingLock = scheduledLocks.findByLockKey(SCHEDULER_LOCK_KEY);
        if (existingLock.isPresent() && existingLock.get().getLockExpiresAt() != null
                && existingLock.get().getLockExpiresAt().isAfter(now)) {
            return 0;
        }
        ProcessingScheduledLockEntity lock = existingLock.orElseGet(() -> ProcessingScheduledLockEntity.builder()
                .lockKey(SCHEDULER_LOCK_KEY)
                .taskName("COMPLIANCE_GOVERNANCE_MONITOR")
                .build());
        lock.setLockedBy("iam-compliance-" + ProcessHandle.current().pid());
        lock.setLockExpiresAt(now.plus(LOCK_LEASE_DURATION));
        lock.setLastExecutionStart(now);
        lock.setUpdatedAt(now);
        scheduledLocks.saveAndFlush(lock);

        int updated = 0;
        List<ComplianceEvidenceEntity> expired = evidenceRepo.findByEvidenceStatusInAndExpiresAtBefore(
                List.of(EvidenceStatus.COLLECTED, EvidenceStatus.VALIDATED), now);
        for (ComplianceEvidenceEntity ev : expired.stream().limit(SCHEDULER_BATCH_SIZE).toList()) {
            String prev = ev.getEvidenceStatus().name();
            ev.setEvidenceStatus(EvidenceStatus.OUTDATED);
            evidenceRepo.save(ev);
            recordHistory(null, ev.getControlId(), ev.getId(), null, ev.getTenantId(),
                    "EVIDENCE_EXPIRED", prev, EvidenceStatus.OUTDATED.name(), null,
                    "Scheduled freshness monitor marked evidence OUTDATED", now);
            updated++;
        }
        return updated;
    }

    private String buildAutomatedEvidencePayload(SourceModule sourceModule, Instant now) {
        return switch (sourceModule) {
            case IAM_REGISTRY, GRANT_BOUNDARY -> "{\"roleDefinitions\":" + roleRegistry.definitions().size()
                    + ",\"permissionDefinitions\":" + permissionRegistry.definitions().size()
                    + ",\"roleProdActivation\":" + roleRegistry.policy().productionActivationEnabled()
                    + ",\"permProdActivation\":" + permissionRegistry.policy().productionActivationEnabled()
                    + ",\"capturedAt\":\"" + now + "\"}";
            case TEMPORAL_M43 -> "{\"temporalRequests\":" + temporalRequests.count() + ",\"capturedAt\":\"" + now + "\"}";
            case PAM_M44 -> "{\"privilegedSessions\":" + pamSessions.count() + ",\"capturedAt\":\"" + now + "\"}";
            case SOD_M45 -> "{\"sodRules\":" + sodRules.count() + ",\"capturedAt\":\"" + now + "\"}";
            case CERTIFICATION_M47 -> "{\"certificationCampaigns\":" + certCampaigns.count() + ",\"capturedAt\":\"" + now + "\"}";
            case ACCESS_RISK_M48 -> "{\"riskFindings\":" + riskFindings.count() + ",\"capturedAt\":\"" + now + "\"}";
            case JML_M46 -> "{\"governanceEnrollments\":" + governanceEnrollments.count() + ",\"capturedAt\":\"" + now + "\"}";
            case MANUAL -> "{\"capturedAt\":\"" + now + "\"}";
        };
    }

    private List<String> collectRecoveryBlockers() {
        List<String> blockers = new ArrayList<>(new DelegationAuthorityEvaluator().activationBlockers(false, false));
        if (!roleRegistry.policy().productionActivationEnabled()) {
            blockers.add("IAM_R1_ROLE_REGISTRY_UNVERIFIED");
        }
        if (!permissionRegistry.policy().productionActivationEnabled()) {
            blockers.add("IAM_R2_PERMISSION_REGISTRY_UNVERIFIED");
        }
        return blockers;
    }

    private Instant resolvePolicyRetentionUntil(Long policyId, Instant now) {
        if (policyId == null) return null;
        return policies.findById(policyId)
                .map(CompliancePolicyEntity::getRetentionDays)
                .map(days -> now.plus(days, ChronoUnit.DAYS))
                .orElse(null);
    }

    private String maskSensitivePayload(String payload) {
        return payload.replaceAll("(?i)(password|secret|token|apikey)\"\\s*:\\s*\"[^\"]+\"", "$1\":\"***MASKED***\"");
    }

    private void validateScopeAndTenant(ComplianceScopeType scopeType, Long tenantId) {
        if (scopeType == ComplianceScopeType.PLATFORM && tenantId != null) {
            throw new BadRequestException("PLATFORM scope must not specify tenantId");
        }
        if (scopeType == ComplianceScopeType.COMPANY && tenantId == null) {
            throw new BadRequestException("COMPANY scope requires tenantId");
        }
    }

    private void requireReadAuthority(Long tenantId, UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        Role role = actor.getRole();
        if (role == Role.SYSTEM_ADMIN || role == Role.SECURITY_ADMIN || role == Role.AUDIT_ADMIN || role == Role.COMPLIANCE_ADMIN) {
            return;
        }
        if (tenantId == null) {
            throw new AccessDeniedException("Platform compliance governance requires platform security/audit/compliance role");
        }
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private void requireWriteAuthority(ComplianceScopeType scopeType, Long tenantId, UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        if (actor.getRole() == Role.AUDIT_ADMIN) {
            throw new AccessDeniedException("AUDIT_ADMIN is strictly read-only");
        }
        if (actor.getRole() == Role.SYSTEM_ADMIN || actor.getRole() == Role.SECURITY_ADMIN || actor.getRole() == Role.COMPLIANCE_ADMIN) {
            return;
        }
        if (scopeType == ComplianceScopeType.PLATFORM || tenantId == null) {
            throw new AccessDeniedException("Platform compliance mutations require SYSTEM_ADMIN, SECURITY_ADMIN, or COMPLIANCE_ADMIN");
        }
        tenantAuthorization.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private void recordHistory(Long policyId, Long controlId, Long evidenceId, Long assessmentId, Long tenantId,
                               String eventType, String prevStatus, String newStatus, UserPrincipal actor,
                               String details, Instant now) {
        history.save(ComplianceAuditHistoryEntity.builder()
                .policyId(policyId).controlId(controlId).evidenceId(evidenceId).assessmentId(assessmentId)
                .tenantId(tenantId).eventType(eventType).previousStatus(prevStatus).newStatus(newStatus)
                .actorId(actor == null ? null : actor.getId())
                .actorUsername(actor == null ? "SYSTEM_SCHEDULER" : actor.getUsername())
                .details(details.length() > 500 ? details.substring(0, 500) : details)
                .correlationId(MDC.get("correlationId")).createdAt(now).build());
    }

    private void publishOutbox(String eventType, Long aggregateId, Long tenantId, Long controlId, Instant now) {
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString()).aggregateType("COMPLIANCE_ASSESSMENT")
                .aggregateId(String.valueOf(aggregateId)).eventType(eventType)
                .payloadJson("{\"assessmentId\":" + aggregateId + ",\"controlId\":" + controlId + ",\"tenantId\":" + tenantId + "}")
                .status("PENDING").attemptCount(0).nextAttemptAt(now).createdAt(now).build());
    }

    private int clampSize(int size) { return Math.max(1, Math.min(size, MAX_PAGE_SIZE)); }

    private String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private PolicyResponse toPolicyResponse(CompliancePolicyEntity e) {
        return new PolicyResponse(e.getId(), e.getPolicyCode(), e.getTitle(), e.getPolicyVersion(),
                e.getScopeType(), e.getTenantId(), e.getStatus(), e.getRetentionDays(),
                e.getReviewFrequencyDays(), e.getOwnerId(), e.getApprovedBy(), e.getApprovedAt(),
                e.getVersion(), e.getCreatedAt());
    }

    private ControlResponse toControlResponse(ComplianceControlEntity e) {
        return new ControlResponse(e.getId(), e.getControlCode(), e.getFrameworkCode(), e.getFrameworkVersion(),
                e.getRequirementRef(), e.getTitle(), e.getDescription(), e.getControlDomain(),
                e.getScopeType(), e.getTenantId(), e.getPolicyId(), e.getOwnerId(),
                e.getImplementationState(), e.getEffectivenessStatus(), e.getReviewDueAt(),
                e.getLastAssessedAt(), e.getVersion(), e.getCreatedAt());
    }

    private EvidenceResponse toEvidenceResponse(ComplianceEvidenceEntity e) {
        return new EvidenceResponse(e.getId(), e.getEvidenceCode(), e.getControlId(), e.getTenantId(),
                e.getCollectionMode(), e.getSourceModule(), e.getProvenanceRef(), e.getPayloadJson(),
                e.getSha256Digest(), e.getEvidenceStatus(), e.getSubmittedBy(), e.getValidatedBy(),
                e.getValidatedAt(), e.getCollectedAt(), e.getExpiresAt(), e.isLegalHold(),
                e.getLegalHoldReason(), e.getRetentionUntil(), e.getMaskedFieldsNote(), e.getVersion());
    }

    private AssessmentResponse toAssessmentResponse(ComplianceAssessmentEntity e) {
        return new AssessmentResponse(e.getId(), e.getAssessmentCode(), e.getControlId(), e.getTenantId(),
                e.getAssessorId(), e.getAssessmentStatus(), e.getEffectivenessResult(), e.getGapSummary(),
                e.getRemediationPlan(), e.getEvidenceSnapshotDigest(), e.getAssessedAt(), e.getVersion());
    }

    private ComplianceHistoryResponse toHistoryResponse(ComplianceAuditHistoryEntity e) {
        return new ComplianceHistoryResponse(e.getId(), e.getPolicyId(), e.getControlId(), e.getEvidenceId(),
                e.getAssessmentId(), e.getTenantId(), e.getEventType(), e.getPreviousStatus(),
                e.getNewStatus(), e.getActorId(), e.getActorUsername(), e.getDetails(), e.getCreatedAt());
    }
}
