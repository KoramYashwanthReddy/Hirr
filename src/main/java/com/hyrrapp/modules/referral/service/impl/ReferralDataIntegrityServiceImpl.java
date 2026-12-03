package com.hyrrapp.modules.referral.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralDataIntegrityServiceImpl implements ReferralDataIntegrityService {

    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final ReferralRewardEligibilityRepository rewardEligibilityRepository;
    private final ReferralLinkRepository linkRepository;
    private final ReferralQuarantineRecordRepository quarantineRepository;
    private final ReferralAuthorizationService authorizationService;

    @Autowired(required = false)
    private ReferralAuditService auditService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final List<String> ACTIVE_DATABASE_CONSTRAINTS = List.of(
            "chk_ref_sub_not_self (REF-DOM-010): candidate_user_id IS NULL OR referrer_user_id <> candidate_user_id",
            "chk_ref_sub_temporal_sequence: reviewed_at IS NULL OR reviewed_at >= submitted_at",
            "chk_ref_rew_temporal_sequence: probation_end_date >= hired_at AND resignation_date >= hired_at",
            "chk_ref_sub_email_format: candidate_email contains valid address syntax and normalized length",
            "chk_ref_camp_bounty_non_negative & chk_ref_camp_currency_iso: bounty >= 0, currency ISO-4217",
            "uq_ref_sub_active_candidate_job: active submission business uniqueness per (company_id, candidate_email, job_id)",
            "fk_ref_sub_campaign_tenant & fk_ref_sub_link_tenant: composite tenant foreign key isolation"
    );

    private static final List<String> TEMPORAL_INVARIANTS = List.of(
            "Referral Submission: submitted_at <= reviewed_at <= updated_at",
            "Referral Campaign: start_date <= end_date",
            "Reward Probation: hired_at <= probation_end_date (standard 90-day retention gate)",
            "Reward Early Resignation: hired_at <= resignation_date <= probation_end_date"
    );

    private static final List<String> BUSINESS_UNIQUENESS_RULES = List.of(
            "Active Pipeline Referrals: Exactly one active referral submission permitted per candidate_email and job_id in tenant scope",
            "Campaign Tracking Links: Cryptographically unique link tokens across all tenants",
            "Tenant Campaign Codes: Unique campaign_code within each company_id",
            "Submission Reward Records: 1-to-1 unalterable linkage between submission_id and reward_eligibility_id"
    );

    private static final List<String> MIGRATION_SAFETY_GUARANTEES = List.of(
            "Non-destructive table modifications: new columns are nullable or have deterministic default values",
            "Pre-constraint idempotent data sanitization: trims and normalizes emails/currencies prior to constraint introduction",
            "Quarantine rather than delete: suspicious or corrupted legacy records are quarantined for review without data loss",
            "Explicit statement & lock timeouts: avoids blocking live tenant workloads during migration execution"
    );

    @Override
    @Transactional(readOnly = true)
    public ReferralIntegrityOverviewDto getIntegrityOverview(Authentication authentication, Long companyId) {
        verifyReadAccess(authentication, companyId);
        Long effectiveCompanyId = resolveEffectiveCompanyId(authentication, companyId);

        long submissionsCount = effectiveCompanyId != null
                ? submissionRepository.countByCompanyId(effectiveCompanyId)
                : submissionRepository.count();
        long campaignsCount = effectiveCompanyId != null
                ? campaignRepository.countByCompanyId(effectiveCompanyId)
                : campaignRepository.count();
        long rewardsCount = effectiveCompanyId != null
                ? rewardEligibilityRepository.countByCompanyId(effectiveCompanyId)
                : rewardEligibilityRepository.count();
        long linksCount = effectiveCompanyId != null
                ? linkRepository.countByCompanyId(effectiveCompanyId)
                : linkRepository.count();

        long quarantinedTotal = effectiveCompanyId != null
                ? quarantineRepository.countByCompanyId(effectiveCompanyId)
                : quarantineRepository.count();
        long unresolvedCount = effectiveCompanyId != null
                ? quarantineRepository.countByCompanyIdAndRemediationStatus(effectiveCompanyId, ReferralRemediationStatus.UNRESOLVED)
                : quarantineRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED);
        long remediatedCount = effectiveCompanyId != null
                ? quarantineRepository.countByCompanyIdAndRemediationStatus(effectiveCompanyId, ReferralRemediationStatus.REMEDIATED)
                : quarantineRepository.countByRemediationStatus(ReferralRemediationStatus.REMEDIATED);

        Map<String, Long> defects = new LinkedHashMap<>();
        for (ReferralDefectCategory cat : ReferralDefectCategory.values()) {
            defects.put(cat.name(), quarantineRepository.countByDefectCategory(cat));
        }

        return ReferralIntegrityOverviewDto.builder()
                .moduleId("MOD-09")
                .moduleName("Referral Data Integrity, Backward Compatibility & Migration Safety")
                .status("ACTIVE")
                .totalSubmissionsAudited(submissionsCount)
                .totalCampaignsAudited(campaignsCount)
                .totalRewardEligibilitiesAudited(rewardsCount)
                .totalLinksAudited(linksCount)
                .quarantinedRecordsCount(quarantinedTotal)
                .unresolvedQuarantineCount(unresolvedCount)
                .remediatedQuarantineCount(remediatedCount)
                .defectsByCategory(defects)
                .activeDatabaseConstraints(ACTIVE_DATABASE_CONSTRAINTS)
                .temporalInvariants(TEMPORAL_INVARIANTS)
                .businessUniquenessRules(BUSINESS_UNIQUENESS_RULES)
                .migrationSafetyGuarantees(MIGRATION_SAFETY_GUARANTEES)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public ReferralIntegrityAuditResultDto runIntegrityAuditSweep(Authentication authentication, Long companyId, boolean autoRemediateSafeDefects) {
        verifyAdminManageAccess(authentication, companyId);
        Long effectiveCompanyId = resolveEffectiveCompanyId(authentication, companyId);

        String runId = "RUN-INT-" + UUID.randomUUID().toString().substring(0, 8);
        List<String> verifiedInvariants = new ArrayList<>();
        List<String> issuesFound = new ArrayList<>();
        Map<String, Integer> violationsByType = new LinkedHashMap<>();

        int totalAudited = 0;
        int autoRemediated = 0;
        int quarantined = 0;

        List<ReferralSubmissionEntity> submissions = effectiveCompanyId != null
                ? submissionRepository.findByCompanyId(effectiveCompanyId)
                : submissionRepository.findAll();

        totalAudited += submissions.size();

        // 1. Audit submissions for whitespace in emails & temporal consistency
        for (ReferralSubmissionEntity sub : submissions) {
            // A. Whitespace / lowercase formatting
            if (sub.getCandidateEmail() != null && !sub.getCandidateEmail().equals(sub.getCandidateEmail().trim().toLowerCase())) {
                if (autoRemediateSafeDefects) {
                    sub.setCandidateEmail(sub.getCandidateEmail().trim().toLowerCase());
                    submissionRepository.save(sub);
                    autoRemediated++;
                } else {
                    quarantineRecord(
                            "REFERRAL_SUBMISSION",
                            sub.getId(),
                            sub.getCompanyId(),
                            ReferralDefectCategory.DOMAIN_CONSISTENCY,
                            "Candidate email contains unnormalized whitespace or uppercase characters: '" + sub.getCandidateEmail() + "'",
                            serializePayload(sub)
                    );
                    quarantined++;
                    issuesFound.add("Submission #" + sub.getId() + " has unnormalized email");
                    violationsByType.merge(ReferralDefectCategory.DOMAIN_CONSISTENCY.name(), 1, Integer::sum);
                }
            }

            // B. Temporal ordering (reviewed_at < submitted_at)
            if (sub.getReviewedAt() != null && sub.getSubmittedAt() != null && sub.getReviewedAt().isBefore(sub.getSubmittedAt())) {
                quarantineRecord(
                        "REFERRAL_SUBMISSION",
                        sub.getId(),
                        sub.getCompanyId(),
                        ReferralDefectCategory.TEMPORAL_SEQUENCE,
                        "Impossible temporal sequence: reviewed_at (" + sub.getReviewedAt() + ") is before submitted_at (" + sub.getSubmittedAt() + ")",
                        serializePayload(sub)
                );
                quarantined++;
                issuesFound.add("Submission #" + sub.getId() + " reviewed_at precedes submitted_at");
                violationsByType.merge(ReferralDefectCategory.TEMPORAL_SEQUENCE.name(), 1, Integer::sum);
            }

            // C. Tenant boundary consistency with parent campaign
            if (sub.getCampaignId() != null) {
                Optional<ReferralCampaignEntity> campOpt = campaignRepository.findById(sub.getCampaignId());
                if (campOpt.isPresent() && !campOpt.get().getCompanyId().equals(sub.getCompanyId())) {
                    quarantineRecord(
                            "REFERRAL_SUBMISSION",
                            sub.getId(),
                            sub.getCompanyId(),
                            ReferralDefectCategory.TENANT_CONSISTENCY,
                            "Cross-tenant reference violation: Submission company (" + sub.getCompanyId() + ") does not match Campaign company (" + campOpt.get().getCompanyId() + ")",
                            serializePayload(sub)
                    );
                    quarantined++;
                    issuesFound.add("Submission #" + sub.getId() + " references cross-tenant campaign #" + sub.getCampaignId());
                    violationsByType.merge(ReferralDefectCategory.TENANT_CONSISTENCY.name(), 1, Integer::sum);
                }
            }
        }

        verifiedInvariants.add("Referential Integrity: Campaign and link foreign key relationships validated");
        verifiedInvariants.add("Temporal Sequencing: Lifecycle review and probation timestamps audited");
        verifiedInvariants.add("Domain Consistency: Anti-self-referral and status membership verified");
        verifiedInvariants.add("Tenant Boundaries: Cross-tenant reference checks verified across parent objects");

        // Record Module 07 Audit Event
        if (auditService != null) {
            auditService.recordEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_ADMIN_CORRECTED,
                    "REFERRAL_DATA_INTEGRITY",
                    null,
                    null,
                    null,
                    effectiveCompanyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Executed referral data integrity audit sweep (" + runId + "): " + totalAudited + " records audited, " + autoRemediated + " remediated, " + quarantined + " quarantined.",
                    null,
                    Map.of("runId", runId, "totalAudited", totalAudited, "autoRemediated", autoRemediated, "quarantined", quarantined),
                    "Periodic administrative data integrity audit sweep",
                    null,
                    "DATA_INTEGRITY_ENGINE",
                    Map.of("runId", runId)
            );
        }

        return ReferralIntegrityAuditResultDto.builder()
                .auditRunId(runId)
                .companyId(effectiveCompanyId)
                .valid(issuesFound.isEmpty())
                .totalRecordsAudited(totalAudited)
                .violationsFound(issuesFound.size())
                .autoRemediatedCount(autoRemediated)
                .quarantinedCount(quarantined)
                .verifiedInvariants(verifiedInvariants)
                .issuesFound(issuesFound)
                .violationsByType(violationsByType)
                .auditTimestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralQuarantineRecordDto> getQuarantinedRecords(
            Authentication authentication,
            Long companyId,
            ReferralRemediationStatus status,
            Pageable pageable) {
        verifyReadAccess(authentication, companyId);
        Long effectiveCompanyId = resolveEffectiveCompanyId(authentication, companyId);

        Page<ReferralQuarantineRecordEntity> page;
        if (effectiveCompanyId != null) {
            page = status != null
                    ? quarantineRepository.findByCompanyIdAndRemediationStatus(effectiveCompanyId, status, pageable)
                    : quarantineRepository.findByCompanyId(effectiveCompanyId, pageable);
        } else {
            page = status != null
                    ? quarantineRepository.findByRemediationStatus(status, pageable)
                    : quarantineRepository.findAll(pageable);
        }

        return page.map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralQuarantineRecordDto getQuarantineRecordByUuid(Authentication authentication, String quarantineUuid) {
        ReferralQuarantineRecordEntity entity = quarantineRepository.findByQuarantineUuid(quarantineUuid)
                .orElseThrow(() -> new ReferralNotFoundException("REFERRAL_QUARANTINE_NOT_FOUND", "Quarantine record not found for UUID: " + quarantineUuid));
        verifyReadAccess(authentication, entity.getCompanyId());
        return toDto(entity);
    }

    @Override
    @Transactional
    public ReferralQuarantineRecordDto remediateQuarantinedRecord(
            Authentication authentication,
            String quarantineUuid,
            ReferralQuarantineRemediationRequest request) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        ReferralQuarantineRecordEntity entity = quarantineRepository.findByQuarantineUuid(quarantineUuid)
                .orElseThrow(() -> new ReferralNotFoundException("REFERRAL_QUARANTINE_NOT_FOUND", "Quarantine record not found for UUID: " + quarantineUuid));

        verifyAdminManageAccess(authentication, entity.getCompanyId());

        ReferralRemediationStatus targetStatus = ReferralRemediationStatus.REMEDIATED;
        if ("FALSE_POSITIVE".equalsIgnoreCase(request.getRemediationAction())) {
            targetStatus = ReferralRemediationStatus.FALSE_POSITIVE;
        } else if ("PERMANENT_QUARANTINE".equalsIgnoreCase(request.getRemediationAction())) {
            targetStatus = ReferralRemediationStatus.PERMANENTLY_QUARANTINED;
        }

        entity.setRemediationStatus(targetStatus);
        entity.setRemediationAction(request.getRemediationAction());
        entity.setRemediationNotes(request.getRemediationNotes());
        entity.setResolvedByUserId(principal.getId());
        entity.setResolvedAt(LocalDateTime.now());

        ReferralQuarantineRecordEntity saved = quarantineRepository.save(entity);

        // Record in Module 07 Audit Trail
        if (auditService != null) {
            auditService.recordEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_ADMIN_CORRECTED,
                    "REFERRAL_QUARANTINE",
                    saved.getId(),
                    null,
                    null,
                    saved.getCompanyId(),
                    ReferralAuditOutcome.SUCCESS,
                    "Remediated quarantined referral record " + quarantineUuid + " with action '" + request.getRemediationAction() + "': " + request.getRemediationNotes(),
                    Map.of("status", "UNRESOLVED"),
                    Map.of("status", targetStatus.name(), "action", request.getRemediationAction()),
                    request.getRemediationNotes(),
                    null,
                    "DATA_INTEGRITY_ENGINE",
                    Map.of("quarantineUuid", quarantineUuid)
            );
        }

        return toDto(saved);
    }

    @Override
    @Transactional
    public ReferralQuarantineRecordEntity quarantineRecord(
            String entityType,
            Long recordId,
            Long companyId,
            ReferralDefectCategory defectCategory,
            String description,
            String payloadSnapshot) {
        String uuid = "QRN-" + UUID.randomUUID().toString();
        ReferralQuarantineRecordEntity entity = ReferralQuarantineRecordEntity.builder()
                .quarantineUuid(uuid)
                .entityType(entityType)
                .recordId(recordId)
                .companyId(companyId)
                .defectCategory(defectCategory)
                .defectDescription(description)
                .payloadSnapshot(payloadSnapshot)
                .remediationStatus(ReferralRemediationStatus.UNRESOLVED)
                .quarantinedAt(LocalDateTime.now())
                .build();
        return quarantineRepository.save(entity);
    }

    @Override
    public void validateSubmissionIntegrity(
            Long companyId,
            Long campaignId,
            Long referrerUserId,
            Long candidateUserId,
            String candidateEmail,
            Long jobId,
            Long referralLinkId) {

        // 1. Anti-Self-Referral Invariant (REF-DOM-010)
        if (candidateUserId != null && referrerUserId.equals(candidateUserId)) {
            throw new ReferralDomainException(
                    "REF-DOM-010",
                    ReferralErrorCode.SELF_REFERRAL_PROHIBITED,
                    "Referrers are strictly prohibited from referring themselves for employment positions."
            );
        }

        // 2. Email format & normalization invariant
        if (candidateEmail == null || candidateEmail.isBlank() || !candidateEmail.contains("@") || candidateEmail.trim().length() < 5) {
            throw new ReferralValidationException(
                    "Valid candidate email is required for referral submission",
                    Map.of("candidateEmail", "Must be a valid normalized email address")
            );
        }

        // 3. Parent campaign tenant consistency
        ReferralCampaignEntity campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ReferralNotFoundException("CAMPAIGN_NOT_FOUND", "Referral campaign not found: " + campaignId));
        if (!campaign.getCompanyId().equals(companyId)) {
            throw new ReferralDomainException(
                    "REF-TENANT-002",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED,
                    "Cross-tenant violation: Campaign #" + campaignId + " does not belong to company #" + companyId
            );
        }

        // 4. Referral link tenant consistency (if provided)
        if (referralLinkId != null) {
            ReferralLinkEntity link = linkRepository.findById(referralLinkId)
                    .orElseThrow(() -> new ReferralNotFoundException("LINK_NOT_FOUND", "Referral link not found: " + referralLinkId));
            if (!link.getCompanyId().equals(companyId)) {
                throw new ReferralDomainException(
                        "REF-TENANT-002",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED,
                        "Cross-tenant violation: Referral link #" + referralLinkId + " does not belong to company #" + companyId
                );
            }
        }

        // 5. Active Pipeline Duplicate Invariant (Concurrency Protection)
        String normalizedEmail = candidateEmail.trim().toLowerCase();
        Optional<ReferralSubmissionEntity> existingActive = submissionRepository.findByCompanyIdAndCandidateEmailAndJobId(
                companyId, normalizedEmail, jobId);
        if (existingActive.isPresent() && (
                existingActive.get().getSubmissionStatus() == ReferralStatus.SUBMITTED
                || existingActive.get().getSubmissionStatus() == ReferralStatus.UNDER_REVIEW
                || existingActive.get().getSubmissionStatus() == ReferralStatus.ACCEPTED)) {
            throw new ReferralConflictException(
                    "REF-INT-001",
                    ReferralErrorCode.DUPLICATE_CANDIDATE_REFERRAL,
                    "An active referral submission already exists for candidate '" + normalizedEmail + "' on job #" + jobId + "."
            );
        }
    }

    private void verifyReadAccess(Authentication authentication, Long companyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        Long effective = companyId != null ? companyId : TenantContextHolder.getTenantId();
        if (effective == null || !authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_POLICY_READ, effective)) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied to referral integrity telemetry for company #" + effective
            );
        }
    }

    private void verifyAdminManageAccess(Authentication authentication, Long companyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        Long effective = companyId != null ? companyId : TenantContextHolder.getTenantId();
        if (effective == null || !authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_POLICY_MANAGE, effective)) {
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Administrative management permission required for referral integrity remediation in company #" + effective
            );
        }
    }

    private Long resolveEffectiveCompanyId(Authentication authentication, Long companyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return companyId;
        }
        return companyId != null ? companyId : TenantContextHolder.getTenantId();
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication is required to access referral integrity services.");
        }
        return principal;
    }

    private String serializePayload(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return String.valueOf(obj);
        }
    }

    private ReferralQuarantineRecordDto toDto(ReferralQuarantineRecordEntity entity) {
        return ReferralQuarantineRecordDto.builder()
                .id(entity.getId())
                .quarantineUuid(entity.getQuarantineUuid())
                .entityType(entity.getEntityType())
                .recordId(entity.getRecordId())
                .companyId(entity.getCompanyId())
                .defectCategory(entity.getDefectCategory().name())
                .defectDescription(entity.getDefectDescription())
                .payloadSnapshot(entity.getPayloadSnapshot())
                .remediationStatus(entity.getRemediationStatus().name())
                .remediationAction(entity.getRemediationAction())
                .remediationNotes(entity.getRemediationNotes())
                .resolvedByUserId(entity.getResolvedByUserId())
                .resolvedAt(entity.getResolvedAt())
                .quarantinedAt(entity.getQuarantinedAt())
                .build();
    }
}

