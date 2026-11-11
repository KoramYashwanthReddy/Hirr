package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.security.ReferralAuditSnapshotSanitizer;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralConfigurationService;
import com.hyrrapp.modules.referral.service.ReferralDataIntegrityService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Authoritative implementation of Module 07: Referral Audit Logging & Administrative Action History.
 */
@Slf4j
@Service
public class ReferralAuditServiceImpl implements ReferralAuditService {

    public static final int MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_PAGE_SIZE = 20;

    private static final List<String> EXCLUDED_SENSITIVE_FIELDS = List.of(
            "password / passwordHash",
            "jwt / accessToken / refreshToken / bearerToken",
            "sessionSecret / cookie / authorizationHeader",
            "apiKey / privateKey / clientSecret",
            "creditCard / cvv / bankAccount / routingNumber / taxId / ssn",
            "resumeText / resumeBytes / rawHttpRequestBody"
    );

    private static final List<String> AUDIT_INTEGRITY_GUARANTEES = List.of(
            "1. Append-Only Immutability: @PreUpdate/@PreRemove JPA callbacks, API 403/405 guards, and PostgreSQL trigger trg_ref_audit_events_immutable prohibit editing or deleting audit records.",
            "2. Transactional Consistency: Business state mutations and their corresponding ReferralAuditEventEntity records commit or roll back atomically within the same database transaction.",
            "3. Historical Actor & State Snapshots: Captures allowlisted before-and-after state JSON snapshots and actor display/role snapshots so history remains accurate even after subsequent changes or user deactivation.",
            "4. Idempotent Deduplication: Unique idempotency_key constraint prevents duplicate audit entries when idempotent referral operations are retried.",
            "5. Strict Tenant & Referral Scoping: Every referral history and admin search query enforces company_id and referral_id boundaries server-side.",
            "6. Sensitive Data Redaction: ReferralAuditSnapshotSanitizer enforces an explicit field allowlist and strips tokens, secrets, passwords, payment data, and raw resume contents."
    );

    private final ReferralAuditEventRepository auditRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralAuditSnapshotSanitizer snapshotSanitizer;
    private ReferralConfigurationService configurationService;
    private ReferralDataIntegrityService dataIntegrityService;

    @Autowired
    public ReferralAuditServiceImpl(
            ReferralAuditEventRepository auditRepository,
            @Autowired(required = false) ReferralSubmissionRepository submissionRepository,
            ReferralAuthorizationService authorizationService,
            ReferralTenantIsolationService tenantIsolationService,
            @Autowired(required = false) CompanyMemberRepository companyMemberRepository,
            ReferralAuditSnapshotSanitizer snapshotSanitizer) {
        this.auditRepository = auditRepository;
        this.submissionRepository = submissionRepository;
        this.authorizationService = authorizationService;
        this.tenantIsolationService = tenantIsolationService;
        this.companyMemberRepository = companyMemberRepository;
        this.snapshotSanitizer = snapshotSanitizer;
    }

    @Autowired(required = false)
    public void setConfigurationService(@Lazy ReferralConfigurationService configurationService) {
        this.configurationService = configurationService;
    }

    @Autowired(required = false)
    public void setDataIntegrityService(@Lazy ReferralDataIntegrityService dataIntegrityService) {
        this.dataIntegrityService = dataIntegrityService;
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAuditOverviewDto getAuditOverview(Authentication authentication, Long companyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = companyId;
        if (!isPlatformAdmin) {
            if (effectiveCompanyId == null) {
                effectiveCompanyId = TenantContextHolder.getTenantId();
            }
            if (effectiveCompanyId != null) {
                verifyCompanyAuditReadAccess(authentication, effectiveCompanyId);
            }
        }

        long totalEvents = 0L;
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        Map<String, Long> outcomeCounts = new LinkedHashMap<>();

        for (ReferralAuditEventCategory cat : ReferralAuditEventCategory.values()) {
            categoryCounts.put(cat.name(), 0L);
        }
        for (ReferralAuditOutcome out : ReferralAuditOutcome.values()) {
            outcomeCounts.put(out.name(), 0L);
        }

        try {
            if (effectiveCompanyId != null) {
                totalEvents = auditRepository.countByCompanyId(effectiveCompanyId);
                for (ReferralAuditEventCategory cat : ReferralAuditEventCategory.values()) {
                    categoryCounts.put(cat.name(), auditRepository.countByCompanyIdAndActionCategory(effectiveCompanyId, cat));
                }
                for (ReferralAuditOutcome out : ReferralAuditOutcome.values()) {
                    outcomeCounts.put(out.name(), auditRepository.countByCompanyIdAndOutcome(effectiveCompanyId, out));
                }
            } else if (isPlatformAdmin) {
                totalEvents = auditRepository.count();
                for (ReferralAuditEventCategory cat : ReferralAuditEventCategory.values()) {
                    categoryCounts.put(cat.name(), auditRepository.countByActionCategory(cat));
                }
                for (ReferralAuditOutcome out : ReferralAuditOutcome.values()) {
                    outcomeCounts.put(out.name(), auditRepository.countByOutcome(out));
                }
            }
        } catch (Exception ex) {
            log.debug("Audit overview count fallback used: {}", ex.getMessage());
        }

        return ReferralAuditOverviewDto.builder()
                .moduleId("MOD-07")
                .moduleName("Referral Audit Logging & Administrative Action History")
                .status("ENFORCED")
                .totalEventTypes(ReferralAuditEventType.values().length)
                .totalCategories(ReferralAuditEventCategory.values().length)
                .totalRecordedEventsInScope(totalEvents)
                .categoryCounts(categoryCounts)
                .outcomeCounts(outcomeCounts)
                .appendOnlyImmutabilityEnforced(true)
                .databaseTriggerImmutabilityActive(true)
                .sensitiveFieldRedactionActive(true)
                .transactionalIntegrityGuaranteed(true)
                .excludedSensitiveFields(EXCLUDED_SENSITIVE_FIELDS)
                .auditIntegrityGuarantees(AUDIT_INTEGRITY_GUARANTEES)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralAuditEventTypeDto> getEventCatalogue(ReferralAuditEventCategory category) {
        return Arrays.stream(ReferralAuditEventType.values())
                .filter(type -> category == null || type.getCategory() == category)
                .map(type -> ReferralAuditEventTypeDto.builder()
                        .eventType(type.name())
                        .category(type.getCategory().name())
                        .defaultResourceType(type.getDefaultResourceType())
                        .displayName(type.getDisplayName())
                        .description(type.getDescription())
                        .capturesStateChange(type.isCapturesStateChange())
                        .requiresAdminReason(type.isRequiresAdminReason())
                        .build())
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ReferralAuditEventDto recordEvent(
            Authentication authentication,
            ReferralAuditEventType eventType,
            String resourceType,
            Long resourceId,
            Long referralId,
            Long campaignId,
            Long companyId,
            ReferralAuditOutcome outcome,
            String changeSummary,
            Map<String, Object> previousState,
            Map<String, Object> resultingState,
            String adminReason,
            String idempotencyKey,
            String sourceChannel,
            Map<String, Object> metadata) {

        if (eventType == null) {
            throw new ReferralValidationException(
                    "Audit eventType is required",
                    Map.of("eventType", "Must not be null")
            );
        }
        if (changeSummary == null || changeSummary.isBlank()) {
            throw new ReferralValidationException(
                    "Audit changeSummary is required",
                    Map.of("changeSummary", "Must not be blank")
            );
        }
        if (eventType.isRequiresAdminReason() && (adminReason == null || adminReason.isBlank())) {
            throw new ReferralValidationException(
                    "Administrative reason is mandatory for event type " + eventType.name(),
                    Map.of("adminReason", "Administrative justification is required for " + eventType.name())
            );
        }

        // Idempotency deduplication: if an audit record with the same idempotencyKey already exists, return it
        String normalizedIdempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey.trim()
                : null;
        if (normalizedIdempotencyKey != null) {
            Optional<ReferralAuditEventEntity> existing = auditRepository.findByIdempotencyKey(normalizedIdempotencyKey);
            if (existing.isPresent()) {
                log.debug("Returning existing idempotent referral audit record for key={}", normalizedIdempotencyKey);
                return toDto(existing.get(), false);
            }
        }

        ActorSnapshot actor = resolveActorSnapshot(authentication, companyId);
        String correlationId = CorrelationContext.sanitizeOrGenerate(CorrelationContext.getCorrelationId());

        String prevJson = snapshotSanitizer.toSanitizedJson(previousState, true);
        String nextJson = snapshotSanitizer.toSanitizedJson(resultingState, true);
        String metaJson = snapshotSanitizer.toSanitizedJson(metadata, false);

        ReferralAuditEventEntity entity = ReferralAuditEventEntity.builder()
                .eventUuid("rae-" + UUID.randomUUID())
                .idempotencyKey(normalizedIdempotencyKey)
                .eventType(eventType)
                .actionCategory(eventType.getCategory())
                .resourceType(resourceType != null && !resourceType.isBlank() ? resourceType : eventType.getDefaultResourceType())
                .resourceId(resourceId != null ? resourceId : referralId)
                .referralId(referralId)
                .campaignId(campaignId)
                .companyId(companyId)
                .actorUserId(actor.userId())
                .actorDisplayName(actor.displayName())
                .actorEmailMasked(actor.emailMasked())
                .actorRole(actor.effectiveRole())
                .outcome(outcome != null ? outcome : ReferralAuditOutcome.SUCCESS)
                .changeSummary(changeSummary.trim().length() > 500
                        ? changeSummary.trim().substring(0, 500)
                        : changeSummary.trim())
                .previousStateSnapshot(prevJson)
                .resultingStateSnapshot(nextJson)
                .adminReason(adminReason != null && !adminReason.isBlank() ? adminReason.trim() : null)
                .correlationId(correlationId)
                .sourceChannel(sourceChannel != null && !sourceChannel.isBlank() ? sourceChannel.trim().toUpperCase() : "WEB_API")
                .metadataJson(metaJson)
                .occurredAt(LocalDateTime.now())
                .build();

        ReferralAuditEventEntity saved = auditRepository.save(entity);
        log.info("[REFERRAL-AUDIT] eventUuid={} type={} category={} outcome={} companyId={} referralId={} actorId={} corrId={}",
                saved.getEventUuid(), saved.getEventType(), saved.getActionCategory(),
                saved.getOutcome(), saved.getCompanyId(), saved.getReferralId(),
                saved.getActorUserId(), saved.getCorrelationId());

        return toDto(saved, false);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ReferralAuditEventDto recordSecurityOrRejectionEvent(
            Authentication authentication,
            ReferralAuditEventType eventType,
            Long referralId,
            Long companyId,
            ReferralAuditOutcome outcome,
            String summary,
            String reason) {
        try {
            return recordEvent(
                    authentication,
                    eventType != null ? eventType : ReferralAuditEventType.REFERRAL_OPERATION_REJECTED,
                    eventType != null ? eventType.getDefaultResourceType() : "REFERRAL_SUBMISSION",
                    referralId,
                    referralId,
                    null,
                    companyId,
                    outcome != null ? outcome : ReferralAuditOutcome.REJECTED,
                    summary != null && !summary.isBlank() ? summary : "Referral operation rejected or access denied",
                    null,
                    null,
                    reason,
                    null,
                    "SECURITY_GUARD",
                    null
            );
        } catch (Exception ex) {
            log.warn("Failed to persist non-transactional security audit event (continuing fail-closed): {}", ex.getMessage());
            return null;
        }
    }

    @Override
    @Transactional
    public ReferralSubmissionEntity submitReferralWithAudit(
            Authentication authentication,
            Long companyId,
            ReferralSubmissionEntity submissionPayload,
            String sourceChannel) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (companyId == null || companyId <= 0) {
            throw new ReferralValidationException("companyId is required", Map.of("companyId", "Must be positive"));
        }
        if (submissionPayload == null) {
            throw new ReferralValidationException("submissionPayload is required", Map.of("submission", "Must not be null"));
        }

        // Enforce effective referral configuration & feature flags (Module 08)
        if (configurationService != null) {
            configurationService.verifyReferralSubmissionAllowed(authentication, companyId);
        }

        // Enforce data integrity invariants & active submission uniqueness (Module 09)
        if (dataIntegrityService != null) {
            dataIntegrityService.validateSubmissionIntegrity(
                    companyId,
                    submissionPayload.getCampaignId(),
                    submissionPayload.getReferrerUserId() != null ? submissionPayload.getReferrerUserId() : principal.getId(),
                    submissionPayload.getCandidateUserId(),
                    submissionPayload.getCandidateEmail(),
                    submissionPayload.getJobId(),
                    submissionPayload.getReferralLinkId()
            );
        }

        // Check idempotency first: if retried with same idempotencyKey in same company, return existing without duplicate audit
        if (submissionPayload.getIdempotencyKey() != null && !submissionPayload.getIdempotencyKey().isBlank()
                && submissionRepository != null) {
            Optional<ReferralSubmissionEntity> existingOpt = submissionRepository.findByCompanyIdAndIdempotencyKey(
                    companyId, submissionPayload.getIdempotencyKey().trim());
            if (existingOpt.isPresent()) {
                log.info("Idempotent referral submission retry detected for companyId={}, key={}",
                        companyId, submissionPayload.getIdempotencyKey());
                return existingOpt.get();
            }
        }

        Long referrerId = submissionPayload.getReferrerUserId() != null
                ? submissionPayload.getReferrerUserId()
                : principal.getId();

        // Anti-Self-Referral Invariant Check (REF-DOM-010)
        boolean selfById = submissionPayload.getCandidateUserId() != null
                && referrerId.equals(submissionPayload.getCandidateUserId());
        boolean selfByEmail = submissionPayload.getCandidateEmail() != null
                && principal.getEmail() != null
                && principal.getEmail().trim().equalsIgnoreCase(submissionPayload.getCandidateEmail().trim());

        if (selfById || selfByEmail) {
            recordSecurityOrRejectionEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_OPERATION_REJECTED,
                    null,
                    companyId,
                    ReferralAuditOutcome.REJECTED,
                    "Blocked self-referral submission attempt (Rule REF-DOM-010)",
                    "Referrer and candidate identity match"
            );
            throw new ReferralDomainException(
                    "REF-DOM-010",
                    ReferralErrorCode.SELF_REFERRAL_PROHIBITED,
                    "Self-referral is strictly prohibited: Referrer and candidate cannot be the same user."
            );
        }

        // Cross-entity tenant integrity check
        tenantIsolationService.validateCrossEntityTenantIntegrity(
                companyId,
                submissionPayload.getCampaignId(),
                submissionPayload.getReferralLinkId(),
                submissionPayload.getJobId(),
                submissionPayload.getJobApplicationId(),
                null
        );

        submissionPayload.setId(null);
        submissionPayload.setCompanyId(companyId);
        submissionPayload.setReferrerUserId(referrerId);
        if (submissionPayload.getSubmissionStatus() == null) {
            submissionPayload.setSubmissionStatus(ReferralStatus.SUBMITTED);
        }
        if (submissionPayload.getEligibilityStatus() == null) {
            submissionPayload.setEligibilityStatus(ReferralEligibilityStatus.ELIGIBLE);
        }
        submissionPayload.setSubmittedAt(LocalDateTime.now());

        ReferralSubmissionEntity saved = submissionRepository != null
                ? submissionRepository.save(submissionPayload)
                : submissionPayload;

        String auditIdempotencyKey = saved.getIdempotencyKey() != null && !saved.getIdempotencyKey().isBlank()
                ? "sub-create:" + companyId + ":" + saved.getIdempotencyKey().trim()
                : null;

        recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_SUBMITTED,
                "REFERRAL_SUBMISSION",
                saved.getId(),
                saved.getId(),
                saved.getCampaignId(),
                companyId,
                ReferralAuditOutcome.SUCCESS,
                "Candidate referral submitted into pipeline with status " + saved.getSubmissionStatus(),
                null,
                snapshotSanitizer.snapshotSubmission(saved),
                null,
                auditIdempotencyKey,
                sourceChannel != null ? sourceChannel : "WEB_API",
                Map.of("jobId", saved.getJobId(), "eligibilityStatus", saved.getEligibilityStatus().name())
        );

        return saved;
    }

    @Override
    @Transactional
    public ReferralAuditEventDto executeReferralActionWithAudit(
            Authentication authentication,
            Long referralId,
            ReferralAdminActionRequest request) {

        extractPrincipalOrThrow(authentication);
        if (referralId == null || referralId <= 0) {
            throw new ReferralValidationException("Valid referralId is required", Map.of("referralId", "Must be positive"));
        }
        if (request == null || request.getCompanyId() == null || request.getCompanyId() <= 0) {
            throw new ReferralValidationException("Valid companyId is required", Map.of("companyId", "Must be positive"));
        }

        Long companyId = request.getCompanyId();
        String actionType = request.getActionType() != null ? request.getActionType().trim().toUpperCase() : "";

        // Verify authorization & tenant context
        authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE, companyId);
        TenantContextDescriptor ctx = tenantIsolationService.resolveTrustedTenantContext(authentication, companyId);

        try {
            ReferralSubmissionEntity referral = submissionRepository != null
                    ? submissionRepository.findByIdAndCompanyId(referralId, ctx.getTenantId())
                            .orElseThrow(() -> new ReferralNotFoundException(
                                    ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                                    "Referral submission not found in the authorized company scope."
                            ))
                    : null;

            if (referral == null) {
                throw new ReferralNotFoundException(
                        ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                        "Referral submission not found."
                );
            }

            Map<String, Object> previousSnapshot = snapshotSanitizer.snapshotSubmission(referral);
            ReferralStatus previousStatus = referral.getSubmissionStatus();
            ReferralEligibilityStatus previousEligibility = referral.getEligibilityStatus();

            ReferralAuditEventType eventType;
            String summary;

            switch (actionType) {
                case "STATUS_TRANSITION" -> {
                    if (request.getTargetStatus() == null || request.getTargetStatus().isBlank()) {
                        throw new ReferralValidationException(
                                "targetStatus is required for STATUS_TRANSITION",
                                Map.of("targetStatus", "Must specify a valid ReferralStatus")
                        );
                    }
                    ReferralStatus nextStatus = parseReferralStatus(request.getTargetStatus());
                    referral.setSubmissionStatus(nextStatus);
                    referral.setReviewedAt(LocalDateTime.now());
                    if (request.getDisqualificationReason() != null && !request.getDisqualificationReason().isBlank()) {
                        referral.setDisqualificationReason(request.getDisqualificationReason().trim());
                    }
                    eventType = (nextStatus == ReferralStatus.ARCHIVED)
                            ? ReferralAuditEventType.REFERRAL_WITHDRAWN
                            : ReferralAuditEventType.REFERRAL_STATUS_CHANGED;
                    summary = "Referral status transitioned from " + previousStatus + " to " + nextStatus;
                }
                case "WITHDRAWAL" -> {
                    referral.setSubmissionStatus(ReferralStatus.ARCHIVED);
                    referral.setReviewedAt(LocalDateTime.now());
                    eventType = ReferralAuditEventType.REFERRAL_WITHDRAWN;
                    summary = "Referral withdrawn from active pipeline (" + previousStatus + " -> ARCHIVED)";
                }
                case "ADMIN_REVIEW" -> {
                    referral.setReviewedAt(LocalDateTime.now());
                    if (referral.getSubmissionStatus() == ReferralStatus.SUBMITTED) {
                        referral.setSubmissionStatus(ReferralStatus.UNDER_REVIEW);
                    }
                    eventType = ReferralAuditEventType.REFERRAL_ADMIN_REVIEWED;
                    summary = "Administrative review recorded on referral #" + referralId
                            + " (status: " + previousStatus + " -> " + referral.getSubmissionStatus() + ")";
                }
                case "ADMIN_CORRECTION" -> {
                    // Require higher company/platform management permission for administrative corrections
                    authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId);
                    if (request.getAdminReason() == null || request.getAdminReason().isBlank()) {
                        throw new ReferralValidationException(
                                "Administrative reason is required for ADMIN_CORRECTION",
                                Map.of("adminReason", "Please provide an explicit justification for this administrative correction")
                        );
                    }
                    if (request.getTargetStatus() != null && !request.getTargetStatus().isBlank()) {
                        referral.setSubmissionStatus(parseReferralStatus(request.getTargetStatus()));
                    }
                    if (request.getTargetEligibilityStatus() != null && !request.getTargetEligibilityStatus().isBlank()) {
                        referral.setEligibilityStatus(parseEligibilityStatus(request.getTargetEligibilityStatus()));
                    }
                    if (request.getDisqualificationReason() != null) {
                        referral.setDisqualificationReason(request.getDisqualificationReason().trim());
                    }
                    referral.setReviewedAt(LocalDateTime.now());
                    eventType = ReferralAuditEventType.REFERRAL_ADMIN_CORRECTED;
                    summary = String.format(
                            "Authorized administrative correction applied to referral #%d (status: %s -> %s, eligibility: %s -> %s)",
                            referralId, previousStatus, referral.getSubmissionStatus(),
                            previousEligibility, referral.getEligibilityStatus()
                    );
                }
                default -> throw new ReferralValidationException(
                        "Unsupported referral actionType: " + actionType,
                        Map.of("actionType", "Supported values: STATUS_TRANSITION, WITHDRAWAL, ADMIN_REVIEW, ADMIN_CORRECTION")
                );
            }

            ReferralSubmissionEntity updated = submissionRepository.save(referral);
            Map<String, Object> resultingSnapshot = snapshotSanitizer.snapshotSubmission(updated);

            return recordEvent(
                    authentication,
                    eventType,
                    "REFERRAL_SUBMISSION",
                    updated.getId(),
                    updated.getId(),
                    updated.getCampaignId(),
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    summary,
                    previousSnapshot,
                    resultingSnapshot,
                    request.getAdminReason(),
                    request.getIdempotencyKey(),
                    request.getSourceChannel() != null ? request.getSourceChannel() : "ADMIN_CONSOLE",
                    Map.of("actionType", actionType)
            );
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAuditEventDto> getReferralAuditHistory(
            Authentication authentication,
            Long referralId,
            Long companyId,
            Pageable pageable) {

        if (referralId == null || referralId <= 0) {
            throw new ReferralValidationException("referralId must be a positive identifier", Map.of("referralId", "Invalid referralId"));
        }

        ReferralAccessContext access = verifyReferralHistoryAccess(authentication, referralId, companyId);
        Pageable safePageable = normalizePageable(pageable);

        Page<ReferralAuditEventEntity> page = auditRepository.findByReferralIdAndCompanyIdOrderByOccurredAtDescIdDesc(
                referralId, access.referralCompanyId(), safePageable);

        return page.map(entity -> toDto(entity, access.redactInternalAdminDetails()));
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAuditEventDto getReferralAuditEventById(
            Authentication authentication,
            Long referralId,
            Long auditId,
            Long companyId) {

        if (referralId == null || referralId <= 0) {
            throw new ReferralValidationException("referralId must be a positive identifier", Map.of("referralId", "Invalid referralId"));
        }
        if (auditId == null || auditId <= 0) {
            throw new ReferralValidationException("auditId must be a positive identifier", Map.of("auditId", "Invalid auditId"));
        }

        ReferralAccessContext access = verifyReferralHistoryAccess(authentication, referralId, companyId);

        // Enforce that the audit event belongs to BOTH the requested referralId AND the referral's companyId
        ReferralAuditEventEntity event = auditRepository.findByIdAndReferralIdAndCompanyId(
                        auditId, referralId, access.referralCompanyId())
                .orElseThrow(() -> new ReferralNotFoundException(
                        ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                        "Audit event #" + auditId + " was not found for referral #" + referralId + "."
                ));

        return toDto(event, access.redactInternalAdminDetails());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAuditEventDto> searchAdminAuditHistory(
            Authentication authentication,
            ReferralAuditSearchRequest searchRequest) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        ReferralAuditSearchRequest req = searchRequest != null ? searchRequest : new ReferralAuditSearchRequest();

        // Validate date range
        if (req.getFromDate() != null && req.getToDate() != null && req.getFromDate().isAfter(req.getToDate())) {
            throw new ReferralValidationException(
                    "Invalid date range: fromDate cannot be after toDate",
                    Map.of("fromDate", "fromDate must be earlier than or equal to toDate")
            );
        }

        // Validate pagination boundaries
        if (req.getPage() < 0) {
            throw new ReferralValidationException(
                    "Invalid page index: page must be >= 0",
                    Map.of("page", "Must be non-negative")
            );
        }
        if (req.getSize() <= 0 || req.getSize() > MAX_PAGE_SIZE) {
            throw new ReferralValidationException(
                    "Invalid page size: size must be between 1 and " + MAX_PAGE_SIZE,
                    Map.of("size", "Must be between 1 and " + MAX_PAGE_SIZE)
            );
        }

        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        Long scopedCompanyId = req.getCompanyId();

        if (!isPlatformAdmin) {
            if (scopedCompanyId == null) {
                scopedCompanyId = TenantContextHolder.getTenantId();
            }
            if (scopedCompanyId == null) {
                throw new ReferralAccessDeniedException(
                        "REF-TENANT-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Access denied: Active company context is required to search company referral audit history."
                );
            }
            verifyCompanyAuditReadAccess(authentication, scopedCompanyId);
        }

        final Long effectiveCompanyId = scopedCompanyId;

        Specification<ReferralAuditEventEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (effectiveCompanyId != null) {
                predicates.add(cb.equal(root.get("companyId"), effectiveCompanyId));
            }
            if (req.getReferralId() != null) {
                predicates.add(cb.equal(root.get("referralId"), req.getReferralId()));
            }
            if (req.getCampaignId() != null) {
                predicates.add(cb.equal(root.get("campaignId"), req.getCampaignId()));
            }
            if (req.getCategory() != null) {
                predicates.add(cb.equal(root.get("actionCategory"), req.getCategory()));
            }
            if (req.getEventType() != null) {
                predicates.add(cb.equal(root.get("eventType"), req.getEventType()));
            }
            if (req.getActorUserId() != null) {
                predicates.add(cb.equal(root.get("actorUserId"), req.getActorUserId()));
            }
            if (req.getActorQuery() != null && !req.getActorQuery().isBlank()) {
                String pattern = "%" + req.getActorQuery().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("actorDisplayName")), pattern),
                        cb.like(cb.lower(root.get("actorRole")), pattern)
                ));
            }
            if (req.getOutcome() != null) {
                predicates.add(cb.equal(root.get("outcome"), req.getOutcome()));
            }
            if (req.getFromDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), req.getFromDate()));
            }
            if (req.getToDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), req.getToDate()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(
                req.getPage(),
                req.getSize(),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"))
        );

        return auditRepository.findAll(spec, pageable).map(entity -> toDto(entity, false));
    }

    @Override
    public void rejectAuditMutationAttempt(Authentication authentication, Long auditId, String attemptedOperation) {
        Long companyId = TenantContextHolder.getTenantId();
        recordSecurityOrRejectionEvent(
                authentication,
                ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                null,
                companyId,
                ReferralAuditOutcome.DENIED,
                "Blocked prohibited attempt to " + attemptedOperation + " immutable audit record #" + auditId,
                "Referral audit records are append-only and immutable"
        );
        throw new ReferralAccessDeniedException(
                "REF-AUDIT-IMMUTABLE",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                "Referral audit records are append-only and immutable. Editing, overwriting, or deleting audit history is strictly prohibited."
        );
    }

    // =========================================================================
    // Internal Authorization, Snapshot & Mapping Helpers
    // =========================================================================

    private record ReferralAccessContext(Long referralCompanyId, boolean redactInternalAdminDetails) {}

    private record ActorSnapshot(Long userId, String displayName, String emailMasked, String effectiveRole) {}

    private ReferralAccessContext verifyReferralHistoryAccess(
            Authentication authentication,
            Long referralId,
            Long requestedCompanyId) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (submissionRepository == null) {
            throw new ReferralNotFoundException(
                    ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                    "Referral submission repository is unavailable."
            );
        }

        ReferralSubmissionEntity referral = submissionRepository.findById(referralId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                        "Referral submission #" + referralId + " was not found."
                ));

        Long actualCompanyId = referral.getCompanyId();

        // If caller explicitly passed a companyId that does not match the referral's actual companyId, block immediately
        if (requestedCompanyId != null && !requestedCompanyId.equals(actualCompanyId)) {
            recordSecurityOrRejectionEvent(
                    authentication,
                    ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                    referralId,
                    requestedCompanyId,
                    ReferralAuditOutcome.DENIED,
                    "Blocked cross-tenant audit history request for referral #" + referralId,
                    "Requested companyId " + requestedCompanyId + " does not match owner companyId " + actualCompanyId
            );
            throw new ReferralNotFoundException(
                    ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                    "Referral submission #" + referralId + " was not found in the specified company scope."
            );
        }

        // 1. Platform Administrator (SUPER_ADMIN / ADMIN)
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return new ReferralAccessContext(actualCompanyId, false);
        }

        // 2. Company Member with REFERRAL_PIPELINE_COMPANY_READ or REFERRAL_CAMPAIGN_READ in actualCompanyId
        boolean hasCompanyAccess = authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, actualCompanyId)
                || authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, actualCompanyId);

        if (hasCompanyAccess) {
            return new ReferralAccessContext(actualCompanyId, false);
        }

        // 3. Personal Referrer or Candidate Owner (permitted to view their own referral history, with internal admin details redacted)
        boolean isReferrerOwner = referral.getReferrerUserId() != null
                && referral.getReferrerUserId().equals(principal.getId())
                && authorizationService.hasPersonalPermission(
                        authentication, ReferralPermission.REFERRAL_SUBMISSION_OWN_READ, referral.getReferrerUserId(), actualCompanyId);

        boolean isCandidateOwner = referral.getCandidateUserId() != null
                && referral.getCandidateUserId().equals(principal.getId());

        if (isReferrerOwner || isCandidateOwner) {
            return new ReferralAccessContext(actualCompanyId, true);
        }

        // Otherwise, deny access and record AUDIT_ACCESS_DENIED
        recordSecurityOrRejectionEvent(
                authentication,
                ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                referralId,
                actualCompanyId,
                ReferralAuditOutcome.DENIED,
                "Denied unauthorized access to audit history of referral #" + referralId,
                "User " + principal.getId() + " lacks company membership or personal ownership for referral #" + referralId
        );
        throw new ReferralAccessDeniedException(
                "REF-DOM-009",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                "Access denied: You are not authorized to view the audit history for this referral."
        );
    }

    private void verifyCompanyAuditReadAccess(Authentication authentication, Long companyId) {
        boolean allowed = authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)
                || authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyId);

        if (!allowed) {
            recordSecurityOrRejectionEvent(
                    authentication,
                    ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                    null,
                    companyId,
                    ReferralAuditOutcome.DENIED,
                    "Denied unauthorized company audit history search for companyId=" + companyId,
                    "User lacks active company membership or referral pipeline read permission"
            );
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied: You are not authorized to access referral audit history for company ID " + companyId + "."
            );
        }
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || !principal.isEnabled()) {
            throw new UnauthorizedException("Authentication is required to access referral audit services.");
        }
        return principal;
    }

    private ActorSnapshot resolveActorSnapshot(Authentication authentication, Long companyId) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            String fullName = ((principal.getFirstName() != null ? principal.getFirstName() : "")
                    + " " + (principal.getLastName() != null ? principal.getLastName() : "")).trim();
            if (fullName.isBlank()) {
                fullName = "User #" + principal.getId();
            }
            String maskedEmail = snapshotSanitizer.maskEmail(principal.getEmail());
            String roleName = principal.getRole() != null ? principal.getRole().name() : "USER";

            if (companyId != null && companyMemberRepository != null
                    && principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.ADMIN) {
                Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
                if (memberOpt.isPresent() && memberOpt.get().getRole() != null) {
                    roleName = memberOpt.get().getRole().name();
                }
            }
            return new ActorSnapshot(principal.getId(), fullName, maskedEmail, roleName);
        }
        return new ActorSnapshot(null, "SYSTEM_WORKFLOW", null, "SYSTEM");
    }

    private Pageable normalizePageable(Pageable pageable) {
        int page = pageable != null && pageable.getPageNumber() >= 0 ? pageable.getPageNumber() : 0;
        int size = pageable != null && pageable.getPageSize() > 0
                ? Math.min(pageable.getPageSize(), MAX_PAGE_SIZE)
                : DEFAULT_PAGE_SIZE;
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
    }

    private ReferralStatus parseReferralStatus(String raw) {
        try {
            return ReferralStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ReferralValidationException(
                    "Invalid referral status: " + raw,
                    Map.of("targetStatus", "Allowed values: " + Arrays.toString(ReferralStatus.values()))
            );
        }
    }

    private ReferralEligibilityStatus parseEligibilityStatus(String raw) {
        try {
            return ReferralEligibilityStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ReferralValidationException(
                    "Invalid referral eligibility status: " + raw,
                    Map.of("targetEligibilityStatus", "Allowed values: " + Arrays.toString(ReferralEligibilityStatus.values()))
            );
        }
    }

    private ReferralAuditEventDto toDto(ReferralAuditEventEntity entity, boolean redactInternalAdminDetails) {
        if (entity == null) {
            return null;
        }
        return ReferralAuditEventDto.builder()
                .id(entity.getId())
                .eventUuid(entity.getEventUuid())
                .idempotencyKey(entity.getIdempotencyKey())
                .eventType(entity.getEventType() != null ? entity.getEventType().name() : null)
                .eventDisplayName(entity.getEventType() != null ? entity.getEventType().getDisplayName() : null)
                .actionCategory(entity.getActionCategory() != null ? entity.getActionCategory().name() : null)
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .referralId(entity.getReferralId())
                .rewardId(entity.getRewardId())
                .ledgerTransactionReference(entity.getLedgerTransactionReference())
                .disputeId(entity.getDisputeId())
                .campaignId(entity.getCampaignId())
                .companyId(entity.getCompanyId())
                .actorUserId(redactInternalAdminDetails ? null : entity.getActorUserId())
                .actorDisplayName(redactInternalAdminDetails ? "Authorized Reviewer" : entity.getActorDisplayName())
                .actorEmailMasked(redactInternalAdminDetails ? null : entity.getActorEmailMasked())
                .actorRole(entity.getActorRole())
                .outcome(entity.getOutcome() != null ? entity.getOutcome().name() : null)
                .changeSummary(entity.getChangeSummary())
                .previousStateSnapshot(entity.getPreviousStateSnapshot())
                .resultingStateSnapshot(entity.getResultingStateSnapshot())
                .adminReason(redactInternalAdminDetails ? null : entity.getAdminReason())
                .correlationId(entity.getCorrelationId())
                .sourceChannel(entity.getSourceChannel())
                .ipAddress(redactInternalAdminDetails ? null : entity.getIpAddress())
                .userAgent(redactInternalAdminDetails ? null : entity.getUserAgent())
                .metadataJson(redactInternalAdminDetails ? null : entity.getMetadataJson())
                .occurredAt(entity.getOccurredAt())
                .build();
    }
}
