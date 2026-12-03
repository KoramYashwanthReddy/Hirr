package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.CompanyReferralPolicyEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignApprovalEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralEligibilityPolicyService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralEligibilityPolicyServiceImpl implements ReferralEligibilityPolicyService {

    private final ReferralPolicyVersionRepository policyVersionRepository;
    private final ReferralCampaignApprovalRepository campaignApprovalRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final ReferralCampaignJobRepository campaignJobRepository;
    private final CompanyReferralPolicyRepository companyPolicyRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuditService auditService;

    // =========================================================================
    // 1. POLICY VERSION MANAGEMENT
    // =========================================================================

    @Override
    @Transactional
    public ReferralPolicyVersionDto createPolicyVersion(
            Authentication authentication, Long companyId, CreatePolicyVersionRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_MANAGE);

        String code = request.getPolicyCode().trim().toUpperCase();

        // Sequential auto-increment per company & policy code
        int nextVersionNumber = policyVersionRepository
                .findFirstByCompanyIdAndPolicyCodeOrderByVersionNumberDesc(effectiveCompanyId, code)
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);

        ReferralPolicyVersionEntity entity = ReferralPolicyVersionEntity.builder()
                .companyId(effectiveCompanyId)
                .policyCode(code)
                .policyName(request.getPolicyName().trim())
                .versionNumber(nextVersionNumber)
                .status(PolicyVersionStatus.DRAFT)
                .description(request.getDescription())
                .coolingOffPeriodDays(request.getCoolingOffPeriodDays() != null ? request.getCoolingOffPeriodDays() : 180)
                .attributionWindowDays(request.getAttributionWindowDays() != null ? request.getAttributionWindowDays() : 90)
                .probationPeriodDays(request.getProbationPeriodDays() != null ? request.getProbationPeriodDays() : 90)
                .requireCampaignApproval(request.getRequireCampaignApproval() != null ? request.getRequireCampaignApproval() : true)
                .enforceSeparationOfDuties(request.getEnforceSeparationOfDuties() != null ? request.getEnforceSeparationOfDuties() : true)
                .allowExternalSourcers(request.getAllowExternalSourcers() != null ? request.getAllowExternalSourcers() : false)
                .requireEmailDomainMatch(request.getRequireEmailDomainMatch() != null ? request.getRequireEmailDomainMatch() : true)
                .maxAnnualBountyPayout(request.getMaxAnnualBountyPayout())
                .maxCampaignDurationDays(request.getMaxCampaignDurationDays() != null ? request.getMaxCampaignDurationDays() : 365)
                .requireJobAssociation(request.getRequireJobAssociation() != null ? request.getRequireJobAssociation() : true)
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveTo(request.getEffectiveTo())
                .createdByUserId(principal.getId())
                .build();

        ReferralPolicyVersionEntity saved = policyVersionRepository.save(entity);
        log.info("Created referral policy version #{}.v{} for company #{}", code, nextVersionNumber, effectiveCompanyId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ReferralPolicyVersionDto updateDraftPolicyVersion(
            Authentication authentication, Long companyId, Long policyId, UpdatePolicyVersionRequest request) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_MANAGE);

        ReferralPolicyVersionEntity entity = findPolicyOrThrow(policyId, effectiveCompanyId);

        // Strict Immutability Guard: Only DRAFT policies can be modified
        if (entity.getStatus() != PolicyVersionStatus.DRAFT) {
            throw new ReferralValidationException(
                    "Policy version #" + policyId + " is in status " + entity.getStatus() +
                    " and is strictly immutable. Only DRAFT policy versions can be edited.",
                    Map.of("policyId", String.valueOf(policyId), "status", entity.getStatus().name())
            );
        }

        if (request.getPolicyName() != null && !request.getPolicyName().isBlank()) {
            entity.setPolicyName(request.getPolicyName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getCoolingOffPeriodDays() != null) {
            entity.setCoolingOffPeriodDays(request.getCoolingOffPeriodDays());
        }
        if (request.getAttributionWindowDays() != null) {
            entity.setAttributionWindowDays(request.getAttributionWindowDays());
        }
        if (request.getProbationPeriodDays() != null) {
            entity.setProbationPeriodDays(request.getProbationPeriodDays());
        }
        if (request.getRequireCampaignApproval() != null) {
            entity.setRequireCampaignApproval(request.getRequireCampaignApproval());
        }
        if (request.getEnforceSeparationOfDuties() != null) {
            entity.setEnforceSeparationOfDuties(request.getEnforceSeparationOfDuties());
        }
        if (request.getAllowExternalSourcers() != null) {
            entity.setAllowExternalSourcers(request.getAllowExternalSourcers());
        }
        if (request.getRequireEmailDomainMatch() != null) {
            entity.setRequireEmailDomainMatch(request.getRequireEmailDomainMatch());
        }
        if (request.getMaxAnnualBountyPayout() != null) {
            entity.setMaxAnnualBountyPayout(request.getMaxAnnualBountyPayout());
        }
        if (request.getMaxCampaignDurationDays() != null) {
            entity.setMaxCampaignDurationDays(request.getMaxCampaignDurationDays());
        }
        if (request.getRequireJobAssociation() != null) {
            entity.setRequireJobAssociation(request.getRequireJobAssociation());
        }
        if (request.getEffectiveFrom() != null) {
            entity.setEffectiveFrom(request.getEffectiveFrom());
        }
        if (request.getEffectiveTo() != null) {
            entity.setEffectiveTo(request.getEffectiveTo());
        }

        ReferralPolicyVersionEntity updated = policyVersionRepository.save(entity);
        return toDto(updated);
    }

    @Override
    @Transactional
    public ReferralPolicyVersionDto publishPolicyVersion(
            Authentication authentication, Long companyId, Long policyId) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_MANAGE);

        ReferralPolicyVersionEntity entity = findPolicyOrThrow(policyId, effectiveCompanyId);

        if (entity.getStatus() == PolicyVersionStatus.RETIRED) {
            throw new ReferralValidationException(
                    "Cannot publish retired policy version #" + policyId,
                    Map.of("policyId", String.valueOf(policyId), "status", entity.getStatus().name())
            );
        }

        LocalDateTime now = LocalDateTime.now();
        entity.setStatus(PolicyVersionStatus.PUBLISHED);
        entity.setPublishedAt(now);
        entity.setPublishedByUserId(principal.getId());
        if (entity.getEffectiveFrom() == null) {
            entity.setEffectiveFrom(now);
        }

        // Compute and lock SHA-256 cryptographic checksum
        String checksum = entity.calculateChecksum();
        entity.setPolicyChecksum(checksum);

        ReferralPolicyVersionEntity published = policyVersionRepository.save(entity);
        log.info("Published referral policy version #{}.v{} (Checksum: {}) for company #{}",
                published.getPolicyCode(), published.getVersionNumber(), checksum, effectiveCompanyId);

        // Record Audit Event
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.POLICY_VERSION_PUBLISHED,
                "REFERRAL_POLICY_VERSION",
                published.getId(),
                null,
                null,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Published referral eligibility policy " + published.getPolicyCode() + " v" + published.getVersionNumber(),
                null,
                mapPolicySnapshot(published),
                null,
                null,
                "POLICY_GOVERNANCE_ENGINE",
                null
        );

        return toDto(published);
    }

    @Override
    @Transactional
    public ReferralPolicyVersionDto retirePolicyVersion(
            Authentication authentication, Long companyId, Long policyId) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_MANAGE);

        ReferralPolicyVersionEntity entity = findPolicyOrThrow(policyId, effectiveCompanyId);

        entity.setStatus(PolicyVersionStatus.RETIRED);
        entity.setRetiredAt(LocalDateTime.now());
        entity.setRetiredByUserId(principal.getId());

        ReferralPolicyVersionEntity retired = policyVersionRepository.save(entity);
        log.info("Retired referral policy version #{}.v{} for company #{}",
                retired.getPolicyCode(), retired.getVersionNumber(), effectiveCompanyId);

        // Record Audit Event
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.POLICY_VERSION_RETIRED,
                "REFERRAL_POLICY_VERSION",
                retired.getId(),
                null,
                null,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Retired referral eligibility policy " + retired.getPolicyCode() + " v" + retired.getVersionNumber(),
                null,
                mapPolicySnapshot(retired),
                null,
                null,
                "POLICY_GOVERNANCE_ENGINE",
                null
        );

        return toDto(retired);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralPolicyVersionDto getPolicyVersion(
            Authentication authentication, Long companyId, Long policyId) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_READ);

        ReferralPolicyVersionEntity entity = findPolicyOrThrow(policyId, effectiveCompanyId);
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralPolicyVersionDto> listPolicyVersions(
            Authentication authentication, Long companyId, PolicyVersionStatus status) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_READ);

        List<ReferralPolicyVersionEntity> entities = (status != null)
                ? policyVersionRepository.findByCompanyIdAndStatusOrderByPolicyCodeAscVersionNumberDesc(effectiveCompanyId, status)
                : policyVersionRepository.findByCompanyIdOrderByPolicyCodeAscVersionNumberDesc(effectiveCompanyId);

        return entities.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public ReferralPolicyVersionDto getActivePublishedPolicy(
            Authentication authentication, Long companyId, String policyCode) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_READ);

        Optional<ReferralPolicyVersionEntity> policyOpt = (policyCode != null && !policyCode.isBlank())
                ? policyVersionRepository.findByCompanyIdAndStatusOrderByPolicyCodeAscVersionNumberDesc(
                        effectiveCompanyId, PolicyVersionStatus.PUBLISHED).stream()
                        .filter(p -> p.getPolicyCode().equalsIgnoreCase(policyCode.trim()))
                        .findFirst()
                : policyVersionRepository.findFirstByCompanyIdAndStatusOrderByVersionNumberDesc(
                        effectiveCompanyId, PolicyVersionStatus.PUBLISHED);

        if (policyOpt.isPresent()) {
            return toDto(policyOpt.get());
        }

        // Backward compatibility fallback: create and seed baseline policy if none published
        return toDto(createAndSeedBaselinePolicy(effectiveCompanyId));
    }

    // =========================================================================
    // 2. CAMPAIGN APPROVAL WORKFLOW
    // =========================================================================

    @Override
    @Transactional
    public CampaignApprovalDto submitCampaignForApproval(
            Authentication authentication, Long companyId, Long campaignId, SubmitCampaignForApprovalRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        // Precondition: Only DRAFT or REJECTED campaigns can be submitted
        if (campaign.getStatus() != ReferralCampaignStatus.DRAFT &&
            campaign.getStatus() != ReferralCampaignStatus.REJECTED) {
            throw new ReferralDomainException(
                    "REF-CAMP-019",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Campaign in status '" + campaign.getStatus() + "' cannot be submitted for approval. " +
                    "Only DRAFT or REJECTED campaigns can be submitted."
            );
        }

        // Resolve or bind governing policy version
        ReferralPolicyVersionEntity policy;
        if (request != null && request.getPolicyVersionId() != null) {
            policy = findPolicyOrThrow(request.getPolicyVersionId(), effectiveCompanyId);
        } else if (campaign.getPolicyVersionId() != null) {
            policy = findPolicyOrThrow(campaign.getPolicyVersionId(), effectiveCompanyId);
        } else {
            policy = getOrCreatePublishedPolicyEntity(effectiveCompanyId);
        }

        if (policy.getStatus() != PolicyVersionStatus.PUBLISHED) {
            throw new ReferralValidationException(
                    "Cannot bind to policy version in status " + policy.getStatus() + ". Only PUBLISHED policies are eligible.",
                    Map.of("policyVersionId", String.valueOf(policy.getId()))
            );
        }

        campaign.setPolicyVersionId(policy.getId());
        campaign.setStatus(ReferralCampaignStatus.PENDING_APPROVAL);
        campaignRepository.save(campaign);

        ReferralCampaignApprovalEntity approval = ReferralCampaignApprovalEntity.builder()
                .companyId(effectiveCompanyId)
                .campaignId(campaignId)
                .policyVersionId(policy.getId())
                .decision(CampaignApprovalDecision.SUBMITTED)
                .submittedByUserId(principal.getId())
                .decisionNotes(request != null ? request.getSubmissionNotes() : null)
                .build();

        ReferralCampaignApprovalEntity savedApproval = campaignApprovalRepository.save(approval);
        log.info("Campaign #{} submitted for approval by user #{} under policy {}.v{}",
                campaignId, principal.getId(), policy.getPolicyCode(), policy.getVersionNumber());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.CAMPAIGN_SUBMITTED_FOR_APPROVAL,
                "REFERRAL_CAMPAIGN",
                campaignId,
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Campaign '" + campaign.getName() + "' submitted for policy approval under " + policy.getPolicyCode(),
                null,
                Map.of("campaignId", campaignId, "status", campaign.getStatus().name(), "policyVersionId", policy.getId()),
                null,
                null,
                "CAMPAIGN_APPROVAL_ENGINE",
                null
        );

        return toApprovalDto(savedApproval);
    }

    @Override
    @Transactional
    public CampaignApprovalDto approveCampaign(
            Authentication authentication, Long companyId, Long campaignId, ApproveCampaignRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        if (campaign.getStatus() != ReferralCampaignStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException(
                    "REF-CAMP-020",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Campaign #" + campaignId + " is in status '" + campaign.getStatus() +
                    "'. Only campaigns in PENDING_APPROVAL status can be approved."
            );
        }

        ReferralPolicyVersionEntity policy = (campaign.getPolicyVersionId() != null)
                ? findPolicyOrThrow(campaign.getPolicyVersionId(), effectiveCompanyId)
                : getOrCreatePublishedPolicyEntity(effectiveCompanyId);

        // SEPARATION OF DUTIES ENFORCEMENT
        if (Boolean.TRUE.equals(policy.getEnforceSeparationOfDuties())) {
            Long approverUserId = principal.getId();

            Optional<ReferralCampaignApprovalEntity> lastSubmission = campaignApprovalRepository
                    .findFirstByCampaignIdAndCompanyIdOrderByCreatedAtDesc(campaignId, effectiveCompanyId);

            Long submitterUserId = lastSubmission.map(ReferralCampaignApprovalEntity::getSubmittedByUserId).orElse(null);

            if (approverUserId.equals(submitterUserId) ||
                approverUserId.equals(campaign.getOwnerUserId()) ||
                approverUserId.equals(campaign.getCreatedByUserId())) {

                throw new ReferralDomainException(
                        "REF-APP-002",
                        ReferralErrorCode.REFERRAL_VALIDATION_FAILED,
                        "Separation of duties violation: Submitter/owner (User #" + approverUserId +
                        ") cannot self-approve campaign #" + campaignId + " under policy '" + policy.getPolicyCode() +
                        "'. An independent authorized reviewer must approve."
                );
            }
        }

        LocalDateTime now = LocalDateTime.now();
        campaign.setStatus(ReferralCampaignStatus.APPROVED);
        campaignRepository.save(campaign);

        ReferralCampaignApprovalEntity approval = ReferralCampaignApprovalEntity.builder()
                .companyId(effectiveCompanyId)
                .campaignId(campaignId)
                .policyVersionId(policy.getId())
                .decision(CampaignApprovalDecision.APPROVED)
                .submittedByUserId(campaign.getCreatedByUserId() != null ? campaign.getCreatedByUserId() : principal.getId())
                .decidedByUserId(principal.getId())
                .decidedAt(now)
                .decisionNotes(request != null ? request.getApprovalNotes() : "Approved by administrator")
                .build();

        ReferralCampaignApprovalEntity savedApproval = campaignApprovalRepository.save(approval);
        log.info("Campaign #{} approved by user #{} under policy {}.v{}",
                campaignId, principal.getId(), policy.getPolicyCode(), policy.getVersionNumber());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.CAMPAIGN_APPROVED,
                "REFERRAL_CAMPAIGN",
                campaignId,
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Campaign '" + campaign.getName() + "' approved by User #" + principal.getId(),
                null,
                Map.of("campaignId", campaignId, "status", campaign.getStatus().name(), "decidedByUserId", principal.getId()),
                request != null ? request.getApprovalNotes() : "Approved",
                null,
                "CAMPAIGN_APPROVAL_ENGINE",
                null
        );

        return toApprovalDto(savedApproval);
    }

    @Override
    @Transactional
    public CampaignApprovalDto rejectCampaign(
            Authentication authentication, Long companyId, Long campaignId, RejectCampaignRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        if (campaign.getStatus() != ReferralCampaignStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException(
                    "REF-CAMP-021",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Campaign #" + campaignId + " is in status '" + campaign.getStatus() +
                    "'. Only campaigns in PENDING_APPROVAL status can be rejected."
            );
        }

        if (request.getRejectionReasonCode() == null || request.getRejectionReasonCode().isBlank()) {
            throw new ReferralValidationException(
                    "Rejection reason code is mandatory",
                    Map.of("rejectionReasonCode", "Cannot be empty")
            );
        }

        LocalDateTime now = LocalDateTime.now();
        campaign.setStatus(ReferralCampaignStatus.REJECTED);
        campaignRepository.save(campaign);

        ReferralCampaignApprovalEntity approval = ReferralCampaignApprovalEntity.builder()
                .companyId(effectiveCompanyId)
                .campaignId(campaignId)
                .policyVersionId(campaign.getPolicyVersionId())
                .decision(CampaignApprovalDecision.REJECTED)
                .submittedByUserId(campaign.getCreatedByUserId() != null ? campaign.getCreatedByUserId() : principal.getId())
                .decidedByUserId(principal.getId())
                .decidedAt(now)
                .rejectionReasonCode(request.getRejectionReasonCode().trim().toUpperCase())
                .decisionNotes(request.getRejectionNotes())
                .build();

        ReferralCampaignApprovalEntity savedApproval = campaignApprovalRepository.save(approval);
        log.info("Campaign #{} rejected by user #{} with reason code '{}'",
                campaignId, principal.getId(), request.getRejectionReasonCode());

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.CAMPAIGN_REJECTED,
                "REFERRAL_CAMPAIGN",
                campaignId,
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Campaign '" + campaign.getName() + "' rejected: " + request.getRejectionReasonCode(),
                null,
                Map.of("campaignId", campaignId, "status", campaign.getStatus().name(),
                        "rejectionReasonCode", request.getRejectionReasonCode()),
                request.getRejectionNotes(),
                null,
                "CAMPAIGN_APPROVAL_ENGINE",
                null
        );

        return toApprovalDto(savedApproval);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CampaignApprovalDto> getCampaignApprovalHistory(
            Authentication authentication, Long companyId, Long campaignId) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);

        findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<ReferralCampaignApprovalEntity> history = campaignApprovalRepository
                .findByCampaignIdAndCompanyIdOrderByCreatedAtDesc(campaignId, effectiveCompanyId);

        return history.stream().map(this::toApprovalDto).toList();
    }

    // =========================================================================
    // 3. POLICY EVALUATION ENGINE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public PolicyEvaluationResultDto evaluateCampaignEligibility(
            Authentication authentication, Long companyId, Long campaignId) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        ReferralPolicyVersionEntity policy = (campaign.getPolicyVersionId() != null)
                ? findPolicyOrThrow(campaign.getPolicyVersionId(), effectiveCompanyId)
                : getOrCreatePublishedPolicyEntity(effectiveCompanyId);

        List<PolicyCheckItemDto> checks = new ArrayList<>();
        List<String> blockingReasonCodes = new ArrayList<>();
        boolean overallEligible = true;

        // Check 1: Approval Status
        boolean approvalRequired = Boolean.TRUE.equals(policy.getRequireCampaignApproval());
        boolean isApprovedOrLive = campaign.getStatus() == ReferralCampaignStatus.APPROVED ||
                                   campaign.getStatus() == ReferralCampaignStatus.ACTIVE ||
                                   campaign.getStatus() == ReferralCampaignStatus.SCHEDULED;

        boolean approvalPassed = !approvalRequired || isApprovedOrLive;
        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("POLICY_APPROVAL_STATUS")
                .ruleName("Campaign Approval Gate")
                .passed(approvalPassed)
                .details(approvalPassed
                        ? "Campaign approval requirement satisfied (Status: " + campaign.getStatus() + ")."
                        : "Campaign requires administrative approval before activation as mandated by policy.")
                .reasonCode(approvalPassed ? null : "CAMPAIGN_NOT_APPROVED")
                .build());

        if (!approvalPassed) {
            overallEligible = false;
            blockingReasonCodes.add("CAMPAIGN_NOT_APPROVED");
        }

        // Check 2: Policy Version Validity
        boolean policyValid = policy.getStatus() == PolicyVersionStatus.PUBLISHED;
        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("POLICY_VERSION_VALIDITY")
                .ruleName("Governing Policy Status")
                .passed(policyValid)
                .details(policyValid
                        ? "Governing policy version '" + policy.getPolicyCode() + ".v" + policy.getVersionNumber() + "' is active and published."
                        : "Governing policy version is in status '" + policy.getStatus() + "' (must be PUBLISHED).")
                .reasonCode(policyValid ? null : "POLICY_VERSION_UNAVAILABLE")
                .build());

        if (!policyValid) {
            overallEligible = false;
            blockingReasonCodes.add("POLICY_VERSION_UNAVAILABLE");
        }

        // Check 3: Job Association Requirement
        boolean requireJobs = Boolean.TRUE.equals(policy.getRequireJobAssociation());
        long activeJobsCount = campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(
                campaignId, effectiveCompanyId, ReferralCampaignJobStatus.ACTIVE);
        boolean jobsPassed = !requireJobs || activeJobsCount > 0;

        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("JOB_ASSOCIATION_REQUIREMENT")
                .ruleName("Associated Job Vacancies")
                .passed(jobsPassed)
                .details(jobsPassed
                        ? "Found " + activeJobsCount + " active job association(s)."
                        : "Policy mandates at least one active job association for this campaign.")
                .reasonCode(jobsPassed ? null : "JOB_CONFIGURATION_INVALID")
                .build());

        if (!jobsPassed) {
            overallEligible = false;
            blockingReasonCodes.add("JOB_CONFIGURATION_INVALID");
        }

        // Check 4: Campaign Duration Limit
        boolean durationPassed = true;
        if (campaign.getStartDate() != null && campaign.getEndDate() != null && policy.getMaxCampaignDurationDays() != null) {
            long durationDays = ChronoUnit.DAYS.between(campaign.getStartDate(), campaign.getEndDate());
            durationPassed = durationDays <= policy.getMaxCampaignDurationDays();
        }

        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("CAMPAIGN_DURATION_LIMIT")
                .ruleName("Maximum Campaign Duration")
                .passed(durationPassed)
                .details(durationPassed
                        ? "Campaign duration within policy limit of " + policy.getMaxCampaignDurationDays() + " days."
                        : "Campaign duration exceeds maximum allowed limit of " + policy.getMaxCampaignDurationDays() + " days.")
                .reasonCode(durationPassed ? null : "CAMPAIGN_DURATION_EXCEEDED")
                .build());

        if (!durationPassed) {
            overallEligible = false;
            blockingReasonCodes.add("CAMPAIGN_DURATION_EXCEEDED");
        }

        // Check 5: Bounty Cap Limit
        boolean bountyPassed = true;
        if (policy.getMaxAnnualBountyPayout() != null && campaign.getBountyAmount() != null) {
            bountyPassed = campaign.getBountyAmount().compareTo(policy.getMaxAnnualBountyPayout()) <= 0;
        }

        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("BOUNTY_CAP_LIMIT")
                .ruleName("Bounty Amount Policy Bounds")
                .passed(bountyPassed)
                .details(bountyPassed
                        ? "Campaign bounty amount within acceptable policy boundaries."
                        : "Campaign bounty (" + campaign.getBountyAmount() + ") exceeds policy cap of " + policy.getMaxAnnualBountyPayout())
                .reasonCode(bountyPassed ? null : "BOUNTY_CAP_EXCEEDED")
                .build());

        if (!bountyPassed) {
            overallEligible = false;
            blockingReasonCodes.add("BOUNTY_CAP_EXCEEDED");
        }

        PolicyEvaluationOutcome outcome;
        if (overallEligible) {
            outcome = PolicyEvaluationOutcome.ELIGIBLE;
        } else if (blockingReasonCodes.size() == 1 && blockingReasonCodes.contains("CAMPAIGN_NOT_APPROVED")) {
            outcome = PolicyEvaluationOutcome.REQUIRES_REVIEW;
        } else {
            outcome = PolicyEvaluationOutcome.INELIGIBLE;
        }

        return PolicyEvaluationResultDto.builder()
                .campaignId(campaignId)
                .campaignCode(campaign.getCampaignCode())
                .policyVersionId(policy.getId())
                .policyCode(policy.getPolicyCode())
                .policyVersionNumber(policy.getVersionNumber())
                .outcome(outcome)
                .eligible(overallEligible)
                .checkedAt(LocalDateTime.now())
                .checks(checks)
                .blockingReasonCodes(blockingReasonCodes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyEvaluationResultDto evaluateReferralSubmissionEligibility(
            Authentication authentication, Long companyId, Long campaignId, String candidateEmail, Long referrerUserId) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        ReferralPolicyVersionEntity policy = (campaign.getPolicyVersionId() != null)
                ? findPolicyOrThrow(campaign.getPolicyVersionId(), effectiveCompanyId)
                : getOrCreatePublishedPolicyEntity(effectiveCompanyId);

        List<PolicyCheckItemDto> checks = new ArrayList<>();
        List<String> blockingReasons = new ArrayList<>();
        boolean eligible = true;

        // 1. Campaign Active Check
        boolean campaignActive = campaign.getStatus() == ReferralCampaignStatus.ACTIVE;
        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("CAMPAIGN_ACTIVE")
                .ruleName("Campaign Active Traffic Gate")
                .passed(campaignActive)
                .details(campaignActive ? "Campaign is active." : "Campaign is currently " + campaign.getStatus())
                .reasonCode(campaignActive ? null : "CAMPAIGN_NOT_ACTIVE")
                .build());
        if (!campaignActive) {
            eligible = false;
            blockingReasons.add("CAMPAIGN_NOT_ACTIVE");
        }

        // 2. Candidate Email Presence
        boolean emailProvided = candidateEmail != null && !candidateEmail.isBlank() && candidateEmail.contains("@");
        checks.add(PolicyCheckItemDto.builder()
                .ruleCode("CANDIDATE_EMAIL_VALID")
                .ruleName("Candidate Email Invariant")
                .passed(emailProvided)
                .details(emailProvided ? "Valid candidate email format provided." : "Missing or invalid candidate email.")
                .reasonCode(emailProvided ? null : "INVALID_CANDIDATE_EMAIL")
                .build());
        if (!emailProvided) {
            eligible = false;
            blockingReasons.add("INVALID_CANDIDATE_EMAIL");
        }

        return PolicyEvaluationResultDto.builder()
                .campaignId(campaignId)
                .campaignCode(campaign.getCampaignCode())
                .policyVersionId(policy.getId())
                .policyCode(policy.getPolicyCode())
                .policyVersionNumber(policy.getVersionNumber())
                .outcome(eligible ? PolicyEvaluationOutcome.ELIGIBLE : PolicyEvaluationOutcome.INELIGIBLE)
                .eligible(eligible)
                .checkedAt(LocalDateTime.now())
                .checks(checks)
                .blockingReasonCodes(blockingReasons)
                .build();
    }

    // =========================================================================
    // 4. POLICY REVALIDATION IMPACT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public PolicyRevalidationImpactDto analyzePolicyImpact(
            Authentication authentication, Long companyId, Long policyVersionId) {

        extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_POLICY_READ);

        ReferralPolicyVersionEntity policy = findPolicyOrThrow(policyVersionId, effectiveCompanyId);

        List<ReferralCampaignEntity> boundCampaigns = campaignRepository
                .findByCompanyIdAndPolicyVersionId(effectiveCompanyId, policyVersionId);

        int active = 0;
        int scheduled = 0;
        int pending = 0;
        List<Long> campaignIds = new ArrayList<>();

        for (ReferralCampaignEntity c : boundCampaigns) {
            campaignIds.add(c.getId());
            if (c.getStatus() == ReferralCampaignStatus.ACTIVE) {
                active++;
            } else if (c.getStatus() == ReferralCampaignStatus.SCHEDULED) {
                scheduled++;
            } else if (c.getStatus() == ReferralCampaignStatus.PENDING_APPROVAL) {
                pending++;
            }
        }

        String summary = String.format(
                "Policy version %s.v%d is bound to %d campaign(s) (%d active, %d scheduled, %d pending approval).",
                policy.getPolicyCode(), policy.getVersionNumber(), boundCampaigns.size(), active, scheduled, pending
        );

        return PolicyRevalidationImpactDto.builder()
                .policyVersionId(policyVersionId)
                .policyCode(policy.getPolicyCode())
                .versionNumber(policy.getVersionNumber())
                .totalBoundCampaigns(boundCampaigns.size())
                .activeBoundCampaigns(active)
                .scheduledBoundCampaigns(scheduled)
                .pendingApprovalCampaigns(pending)
                .impactedCampaignIds(campaignIds)
                .summary(summary)
                .build();
    }

    // =========================================================================
    // PRIVATE HELPER METHODS & CONVERTERS
    // =========================================================================

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated user principal is required for referral operations");
        }
        return principal;
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin targeting referral policy operations",
                        Map.of("companyId", "Must provide target companyId")
                );
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "No active company tenant context found"
            );
        }

        if (!isPlatformAdmin) {
            if (tenantIsolationService != null) {
                tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            }
            if (permission != null && authorizationService != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private ReferralPolicyVersionEntity findPolicyOrThrow(Long policyId, Long companyId) {
        return policyVersionRepository.findByIdAndCompanyId(policyId, companyId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral policy version #" + policyId + " not found for company #" + companyId));
    }

    private ReferralCampaignEntity findCampaignOrThrow(Long campaignId, Long companyId) {
        return campaignRepository.findByIdAndCompanyId(campaignId, companyId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral campaign #" + campaignId + " not found for company #" + companyId));
    }

    private ReferralPolicyVersionEntity getOrCreatePublishedPolicyEntity(Long companyId) {
        return policyVersionRepository.findFirstByCompanyIdAndStatusOrderByVersionNumberDesc(
                companyId, PolicyVersionStatus.PUBLISHED)
                .orElseGet(() -> createAndSeedBaselinePolicy(companyId));
    }

    private ReferralPolicyVersionEntity createAndSeedBaselinePolicy(Long companyId) {
        CompanyReferralPolicyEntity legacyPolicy = companyPolicyRepository.findByCompanyId(companyId).orElse(null);

        ReferralPolicyVersionEntity baseline = ReferralPolicyVersionEntity.builder()
                .companyId(companyId)
                .policyCode("DEFAULT_POLICY")
                .policyName("Standard Corporate Referral Policy (Baseline)")
                .versionNumber(1)
                .status(PolicyVersionStatus.PUBLISHED)
                .description("System-generated default referral policy version providing backward compatibility.")
                .coolingOffPeriodDays(legacyPolicy != null ? legacyPolicy.getCoolingOffPeriodDays() : 180)
                .attributionWindowDays(legacyPolicy != null ? legacyPolicy.getAttributionWindowDays() : 90)
                .probationPeriodDays(legacyPolicy != null ? legacyPolicy.getProbationPeriodDays() : 90)
                .requireCampaignApproval(false) // permissive default for legacy backward compatibility
                .enforceSeparationOfDuties(true)
                .allowExternalSourcers(legacyPolicy != null && Boolean.TRUE.equals(legacyPolicy.getAllowExternalSourcers()))
                .requireEmailDomainMatch(legacyPolicy == null || Boolean.TRUE.equals(legacyPolicy.getRequireEmailDomainMatch()))
                .maxAnnualBountyPayout(legacyPolicy != null ? legacyPolicy.getMaxAnnualBountyPayout() : null)
                .maxCampaignDurationDays(365)
                .requireJobAssociation(true)
                .effectiveFrom(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build();

        baseline.setPolicyChecksum(baseline.calculateChecksum());
        return policyVersionRepository.save(baseline);
    }

    private ReferralPolicyVersionDto toDto(ReferralPolicyVersionEntity entity) {
        return ReferralPolicyVersionDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .policyCode(entity.getPolicyCode())
                .policyName(entity.getPolicyName())
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .description(entity.getDescription())
                .coolingOffPeriodDays(entity.getCoolingOffPeriodDays())
                .attributionWindowDays(entity.getAttributionWindowDays())
                .probationPeriodDays(entity.getProbationPeriodDays())
                .requireCampaignApproval(entity.getRequireCampaignApproval())
                .enforceSeparationOfDuties(entity.getEnforceSeparationOfDuties())
                .allowExternalSourcers(entity.getAllowExternalSourcers())
                .requireEmailDomainMatch(entity.getRequireEmailDomainMatch())
                .maxAnnualBountyPayout(entity.getMaxAnnualBountyPayout())
                .maxCampaignDurationDays(entity.getMaxCampaignDurationDays())
                .requireJobAssociation(entity.getRequireJobAssociation())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveTo(entity.getEffectiveTo())
                .publishedByUserId(entity.getPublishedByUserId())
                .publishedAt(entity.getPublishedAt())
                .retiredByUserId(entity.getRetiredByUserId())
                .retiredAt(entity.getRetiredAt())
                .policyChecksum(entity.getPolicyChecksum())
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CampaignApprovalDto toApprovalDto(ReferralCampaignApprovalEntity entity) {
        return CampaignApprovalDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .policyVersionId(entity.getPolicyVersionId())
                .decision(entity.getDecision())
                .submittedByUserId(entity.getSubmittedByUserId())
                .decidedByUserId(entity.getDecidedByUserId())
                .rejectionReasonCode(entity.getRejectionReasonCode())
                .decisionNotes(entity.getDecisionNotes())
                .decidedAt(entity.getDecidedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private Map<String, Object> mapPolicySnapshot(ReferralPolicyVersionEntity entity) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("policyCode", entity.getPolicyCode());
        map.put("versionNumber", entity.getVersionNumber());
        map.put("status", entity.getStatus().name());
        map.put("requireCampaignApproval", entity.getRequireCampaignApproval());
        map.put("enforceSeparationOfDuties", entity.getEnforceSeparationOfDuties());
        map.put("policyChecksum", entity.getPolicyChecksum());
        return map;
    }
}
