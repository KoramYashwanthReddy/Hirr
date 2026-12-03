package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.entity.ReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralPolicyVersionRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralCampaignLifecycleService;
import com.hyrrapp.modules.referral.service.ReferralConfigurationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Authoritative implementation of Module 10 & Module 78:
 * Enterprise Referral Campaign Lifecycle Management & Recruiter Referral Workspace.
 */
@Slf4j
@Service
public class ReferralCampaignLifecycleServiceImpl implements ReferralCampaignLifecycleService {

    private final ReferralCampaignRepository campaignRepository;
    private final ReferralCampaignLifecycleHistoryRepository historyRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuditService auditService;
    private final ReferralConfigurationService configurationService;
    private final ReferralCampaignJobRepository campaignJobRepository;
    private final ReferralPolicyVersionRepository policyVersionRepository;

    @Setter(onMethod_ = @Autowired(required = false))
    private ReferralSubmissionRepository submissionRepository;

    @Setter(onMethod_ = @Autowired(required = false))
    private ReferralTokenRepository tokenRepository;

    @Setter(onMethod_ = @Autowired(required = false))
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;

    @Autowired
    public ReferralCampaignLifecycleServiceImpl(
            ReferralCampaignRepository campaignRepository,
            ReferralCampaignLifecycleHistoryRepository historyRepository,
            ReferralAuthorizationService authorizationService,
            ReferralTenantIsolationService tenantIsolationService,
            ReferralAuditService auditService,
            ReferralConfigurationService configurationService,
            ReferralCampaignJobRepository campaignJobRepository,
            ReferralPolicyVersionRepository policyVersionRepository) {
        this.campaignRepository = campaignRepository;
        this.historyRepository = historyRepository;
        this.authorizationService = authorizationService;
        this.tenantIsolationService = tenantIsolationService;
        this.auditService = auditService;
        this.configurationService = configurationService;
        this.campaignJobRepository = campaignJobRepository;
        this.policyVersionRepository = policyVersionRepository;
    }

    @Override
    @Transactional
    public ReferralCampaignDto createCampaign(
            Authentication authentication,
            Long companyId,
            ReferralCampaignCreateRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        // 1. Subsystem & Feature Flag Verification
        verifyCampaignCreationAllowed(authentication, effectiveCompanyId, request.getStartDate(), request.getEndDate());

        // 2. Validate Dates
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startDate = request.getStartDate() != null ? request.getStartDate() : now;
        LocalDateTime endDate = request.getEndDate();
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new ReferralValidationException(
                    "Campaign end date must be on or after the start date",
                    Map.of("endDate", "Cannot precede startDate: " + startDate)
            );
        }

        // 3. Resolve or Generate Safe Unique Campaign Code
        String code = request.getCampaignCode();
        if (code == null || code.isBlank()) {
            code = "CAMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } else {
            code = code.trim().toUpperCase();
            if (campaignRepository.existsByCompanyIdAndCampaignCode(effectiveCompanyId, code)) {
                throw new ReferralConflictException(
                        "REF-CAMP-001",
                        ReferralErrorCode.REFERRAL_VALIDATION_FAILED,
                        "A campaign with code '" + code + "' already exists for company #" + effectiveCompanyId
                );
            }
        }

        // 4. Construct Entity (Initial Status DRAFT)
        RewardUnitType resolvedUnitType = request.getRewardUnitType() != null
                ? request.getRewardUnitType()
                : RewardUnitType.HIRR_CREDITS;
        BigDecimal resolvedDefaultCreditReward = request.getDefaultCreditReward() != null
                ? request.getDefaultCreditReward()
                : (request.getBountyAmount() != null ? request.getBountyAmount() : BigDecimal.ZERO);
        BigDecimal resolvedBountyAmount = request.getBountyAmount() != null && request.getBountyAmount().compareTo(BigDecimal.ZERO) > 0
                ? request.getBountyAmount()
                : resolvedDefaultCreditReward;

        if (request.getMaxCreditRewardCap() != null
                && request.getMaxCreditRewardCap().compareTo(resolvedDefaultCreditReward) < 0) {
            throw new ReferralValidationException(
                    "Maximum credit reward cap cannot be less than default credit reward",
                    Map.of("maxCreditRewardCap", "Must be >= defaultCreditReward")
            );
        }

        ReferralCampaignEntity entity = ReferralCampaignEntity.builder()
                .companyId(effectiveCompanyId)
                .campaignCode(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .referralType(request.getReferralType() != null ? request.getReferralType() : ReferralType.EMPLOYEE_INTERNAL)
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(resolvedBountyAmount)
                .currency(request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "USD")
                .maxBountyCap(request.getMaxBountyCap() != null ? request.getMaxBountyCap() : request.getMaxCreditRewardCap())
                .rewardUnitType(resolvedUnitType)
                .defaultCreditReward(resolvedDefaultCreditReward)
                .maxCreditRewardCap(request.getMaxCreditRewardCap())
                .startDate(startDate)
                .endDate(endDate)
                .ownerUserId(request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId())
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .adminNotes(request.getAdminNotes())
                .version(0L)
                .build();

        ReferralCampaignEntity saved = campaignRepository.save(entity);

        // 5. Persist Lifecycle History Record
        recordLifecycleHistory(saved, null, ReferralCampaignStatus.DRAFT, principal, "Campaign created in DRAFT status");

        // 6. Record Module 07 Audit Event
        Map<String, Object> afterSnapshot = mapCampaignSnapshot(saved);
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_CREATED,
                "REFERRAL_CAMPAIGN",
                saved.getId(),
                null,
                null,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Created referral campaign '" + saved.getName() + "' (" + saved.getCampaignCode() + ")",
                null,
                afterSnapshot,
                null,
                null,
                "CAMPAIGN_LIFECYCLE_ENGINE",
                null
        );

        log.info("Created referral campaign id={}, code={}, companyId={}", saved.getId(), saved.getCampaignCode(), effectiveCompanyId);
        return toDto(saved, authentication);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralCampaignDto> listCampaigns(
            Authentication authentication,
            Long companyId,
            ReferralCampaignStatus status,
            String searchQuery,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        String queryPattern = (searchQuery != null && !searchQuery.isBlank()) ? "%" + searchQuery.trim().toLowerCase() + "%" : null;

        Page<ReferralCampaignEntity> page = campaignRepository.searchCampaigns(
                effectiveCompanyId, status, queryPattern, pageable);

        return page.map(c -> toDto(c, authentication));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralCampaignDto> listCampaigns(
            Authentication authentication,
            Long companyId,
            ReferralCampaignStatus status,
            String searchQuery,
            Long jobId,
            Pageable pageable) {

        if (jobId == null) {
            return listCampaigns(authentication, companyId, status, searchQuery, pageable);
        }

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        String queryPattern = (searchQuery != null && !searchQuery.isBlank()) ? "%" + searchQuery.trim().toLowerCase() + "%" : null;

        Page<ReferralCampaignEntity> page = campaignRepository.searchCampaignsByJob(
                effectiveCompanyId, status, queryPattern, jobId, pageable);

        return page.map(c -> toDto(c, authentication));
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCampaignDto getCampaignById(
            Authentication authentication,
            Long companyId,
            Long campaignId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity entity = findCampaignOrThrow(campaignId, effectiveCompanyId);
        return toDto(entity, authentication);
    }

    @Override
    @Transactional
    public ReferralCampaignDto updateCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignUpdateRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity entity = findCampaignOrThrow(campaignId, effectiveCompanyId);

        Map<String, Object> beforeSnapshot = mapCampaignSnapshot(entity);

        ReferralCampaignStatus status = entity.getStatus();
        if (status.isTerminal()) {
            throw new ReferralDomainException(
                    "REF-CAMP-002",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Campaign #" + campaignId + " is in terminal status " + status + " and cannot be modified."
            );
        }

        boolean hasAttributedReferrals = submissionRepository != null
                && submissionRepository.countByCompanyIdAndCampaignId(effectiveCompanyId, campaignId) > 0;
        boolean rewardChanged = isRewardConfigurationModificationRequested(entity, request);

        if (hasAttributedReferrals && rewardChanged) {
            throw new ReferralDomainException(
                    "REF-CAMP-003",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Reward configuration cannot be modified after referrals have been attributed to campaign #" + campaignId + "."
            );
        }

        // Permitted field validation per status
        if (status == ReferralCampaignStatus.DRAFT) {
            if (request.getName() != null && !request.getName().isBlank()) {
                entity.setName(request.getName().trim());
            }
            if (request.getDescription() != null) {
                entity.setDescription(request.getDescription());
            }
            if (request.getReferralType() != null) {
                entity.setReferralType(request.getReferralType());
            }
            if (request.getBountyAmount() != null) {
                entity.setBountyAmount(request.getBountyAmount());
            }
            if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
                entity.setCurrency(request.getCurrency().trim().toUpperCase());
            }
            if (request.getMaxBountyCap() != null) {
                entity.setMaxBountyCap(request.getMaxBountyCap());
            }
            if (request.getRewardUnitType() != null) {
                entity.setRewardUnitType(request.getRewardUnitType());
            }
            if (request.getDefaultCreditReward() != null) {
                entity.setDefaultCreditReward(request.getDefaultCreditReward());
                if (request.getBountyAmount() == null) {
                    entity.setBountyAmount(request.getDefaultCreditReward());
                }
            }
            if (request.getMaxCreditRewardCap() != null) {
                entity.setMaxCreditRewardCap(request.getMaxCreditRewardCap());
            }
            if (entity.getMaxCreditRewardCap() != null
                    && entity.getDefaultCreditReward() != null
                    && entity.getMaxCreditRewardCap().compareTo(entity.getDefaultCreditReward()) < 0) {
                throw new ReferralValidationException(
                        "Maximum credit reward cap cannot be less than default credit reward",
                        Map.of("maxCreditRewardCap", "Must be >= defaultCreditReward")
                );
            }
            if (request.getStartDate() != null) {
                entity.setStartDate(request.getStartDate());
            }
            if (request.getEndDate() != null) {
                if (entity.getStartDate() != null && request.getEndDate().isBefore(entity.getStartDate())) {
                    throw new ReferralValidationException(
                            "End date cannot precede start date",
                            Map.of("endDate", "Must be >= startDate")
                    );
                }
                entity.setEndDate(request.getEndDate());
            }
        } else if (status == ReferralCampaignStatus.SCHEDULED) {
            if (rewardChanged) {
                throw new ReferralDomainException(
                        "REF-CAMP-003",
                        ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                        "Reward and credit amounts cannot be modified on a SCHEDULED campaign."
                );
            }
            if (request.getName() != null && !request.getName().isBlank()) {
                entity.setName(request.getName().trim());
            }
            if (request.getDescription() != null) {
                entity.setDescription(request.getDescription());
            }
            if (request.getStartDate() != null) {
                if (request.getStartDate().isBefore(LocalDateTime.now())) {
                    throw new ReferralValidationException(
                            "Scheduled start date must be in the future",
                            Map.of("startDate", "Cannot schedule in the past")
                    );
                }
                entity.setStartDate(request.getStartDate());
            }
            if (request.getEndDate() != null) {
                if (request.getEndDate().isBefore(entity.getStartDate())) {
                    throw new ReferralValidationException(
                            "End date cannot precede start date",
                            Map.of("endDate", "Must be >= startDate")
                    );
                }
                entity.setEndDate(request.getEndDate());
            }
        } else {
            // ACTIVE or PAUSED: only non-critical metadata mutable
            if (rewardChanged) {
                throw new ReferralDomainException(
                        "REF-CAMP-003",
                        ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                        "Bounty and credit reward amounts cannot be modified on an " + status + " campaign. Pause or close to adjust."
                );
            }
            if (request.getName() != null && !request.getName().isBlank()) {
                entity.setName(request.getName().trim());
            }
            if (request.getDescription() != null) {
                entity.setDescription(request.getDescription());
            }
            if (request.getEndDate() != null) {
                if (request.getEndDate().isBefore(entity.getStartDate())) {
                    throw new ReferralValidationException(
                            "End date cannot precede start date",
                            Map.of("endDate", "Must be >= startDate")
                    );
                }
                entity.setEndDate(request.getEndDate());
            }
        }

        if (request.getOwnerUserId() != null) {
            entity.setOwnerUserId(request.getOwnerUserId());
        }
        if (request.getAdminNotes() != null) {
            entity.setAdminNotes(request.getAdminNotes());
        }

        entity.setUpdatedByUserId(principal.getId());
        ReferralCampaignEntity updated = campaignRepository.save(entity);

        Map<String, Object> afterSnapshot = mapCampaignSnapshot(updated);
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_CAMPAIGN",
                updated.getId(),
                null,
                null,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Updated referral campaign '" + updated.getName() + "' attributes",
                beforeSnapshot,
                afterSnapshot,
                null,
                null,
                "CAMPAIGN_LIFECYCLE_ENGINE",
                null
        );

        return toDto(updated, authentication);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCampaignActivationReadinessDto evaluateActivationReadiness(
            Authentication authentication,
            Long companyId,
            Long campaignId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<ActivationCheckItemDto> checks = new ArrayList<>();
        boolean overall = true;

        // 1. Status Check
        boolean statusOk = (campaign.getStatus() == ReferralCampaignStatus.DRAFT ||
                            campaign.getStatus() == ReferralCampaignStatus.SCHEDULED ||
                            campaign.getStatus() == ReferralCampaignStatus.APPROVED ||
                            campaign.getStatus() == ReferralCampaignStatus.PAUSED);
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Status Eligibility")
                .passed(statusOk)
                .details(statusOk ? "Current status '" + campaign.getStatus() + "' permits activation." :
                        "Current status '" + campaign.getStatus() + "' cannot transition to ACTIVE.")
                .build());
        overall &= statusOk;

        // 2. Global Subsystem Enabled
        boolean subsystemEnabled = configurationService.isReferralSubsystemEnabled();
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Referral Subsystem Active")
                .passed(subsystemEnabled)
                .details(subsystemEnabled ? "Global referral platform subsystem is enabled." :
                        "Referral subsystem is disabled at platform level.")
                .build());
        overall &= subsystemEnabled;

        // 3. Feature Flag
        ReferralFeatureFlagEvaluationDto flag = configurationService.evaluateFeatureFlag(
                authentication, ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey(), effectiveCompanyId);
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Campaign Feature Flag")
                .passed(flag.isEnabled())
                .details(flag.isEnabled() ? "Company campaigns feature is enabled." :
                        "Company campaigns feature flag is disabled: " + flag.getEvaluationReason())
                .build());
        overall &= flag.isEnabled();

        // 4. Campaign Capacity Bounds
        int currentActive = (int) campaignRepository.countByCompanyIdAndStatus(
                effectiveCompanyId, ReferralCampaignStatus.ACTIVE);
        boolean capacityOk = true;
        String capacityDetails = "Tenant active campaign quota verified.";
        try {
            int durationDays = 30;
            if (campaign.getStartDate() != null && campaign.getEndDate() != null) {
                durationDays = (int) java.time.temporal.ChronoUnit.DAYS.between(campaign.getStartDate(), campaign.getEndDate());
            }
            configurationService.verifyCampaignLimits(authentication, effectiveCompanyId, currentActive, durationDays);
        } catch (Exception ex) {
            capacityOk = false;
            capacityDetails = ex.getMessage();
        }

        checks.add(ActivationCheckItemDto.builder()
                .checkName("Active Campaign Quota")
                .passed(capacityOk)
                .details(capacityDetails)
                .build());
        overall &= capacityOk;

        // 5. Schedule & Expiration Validity
        LocalDateTime now = LocalDateTime.now();
        boolean notExpired = (campaign.getEndDate() == null || campaign.getEndDate().isAfter(now));
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Expiration Check")
                .passed(notExpired)
                .details(notExpired ? (campaign.getEndDate() == null ? "Campaign has no scheduled expiration." :
                        "Campaign end date is in the future: " + campaign.getEndDate()) :
                        "Campaign end date has already passed: " + campaign.getEndDate())
                .build());
        overall &= notExpired;

        // 6. Mandatory Foundational Fields
        boolean foundationalFieldsOk = campaign.getName() != null && !campaign.getName().isBlank() &&
                campaign.getStartDate() != null && campaign.getCurrency() != null &&
                campaign.getBountyAmount() != null && campaign.getBountyAmount().compareTo(BigDecimal.ZERO) >= 0;
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Foundational Fields Complete")
                .passed(foundationalFieldsOk)
                .details(foundationalFieldsOk ? "All mandatory fields and non-negative bounty verified." :
                        "Missing mandatory fields or invalid bounty amount.")
                .build());
        overall &= foundationalFieldsOk;

        // 7. Job Association Readiness (Module 11)
        long activeJobsCount = campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(
                campaign.getId(), effectiveCompanyId, ReferralCampaignJobStatus.ACTIVE);
        boolean jobsOk = activeJobsCount > 0;
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Job Association Readiness")
                .passed(jobsOk)
                .details(jobsOk ? "Verified " + activeJobsCount + " active job association(s) for this campaign." :
                        "No active job associations found. At least one open, non-expired job must be associated to activate campaign.")
                .build());
        overall &= jobsOk;

        // 8. Policy Approval Verification (Module 18)
        boolean policyApprovalPassed = true;
        String policyApprovalDetails = "Policy approval requirement satisfied.";
        if (campaign.getPolicyVersionId() != null) {
            Optional<ReferralPolicyVersionEntity> policyOpt = policyVersionRepository.findById(campaign.getPolicyVersionId());
            if (policyOpt.isPresent() && Boolean.TRUE.equals(policyOpt.get().getRequireCampaignApproval())) {
                boolean isApproved = campaign.getStatus() == ReferralCampaignStatus.APPROVED ||
                                     campaign.getStatus() == ReferralCampaignStatus.SCHEDULED ||
                                     campaign.getStatus() == ReferralCampaignStatus.PAUSED;
                if (!isApproved) {
                    policyApprovalPassed = false;
                    policyApprovalDetails = "Campaign requires administrative approval before activation as mandated by policy.";
                }
            }
        }
        checks.add(ActivationCheckItemDto.builder()
                .checkName("Policy Approval Gate")
                .passed(policyApprovalPassed)
                .details(policyApprovalDetails)
                .build());
        overall &= policyApprovalPassed;

        return ReferralCampaignActivationReadinessDto.builder()
                .campaignId(campaign.getId())
                .campaignCode(campaign.getCampaignCode())
                .companyId(campaign.getCompanyId())
                .currentStatus(campaign.getStatus())
                .canActivate(overall)
                .checks(checks)
                .checkedAt(now)
                .build();
    }

    @Override
    @Transactional
    public ReferralCampaignDto transitionCampaignState(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignTransitionRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        ReferralCampaignStatus fromStatus = campaign.getStatus();
        ReferralCampaignStatus toStatus = request.getToStatus();

        if (fromStatus == toStatus) {
            return toDto(campaign); // Idempotent no-op
        }

        // Validate allowed state machine transition
        if (!fromStatus.canTransitionTo(toStatus)) {
            throw new ReferralDomainException(
                    "REF-CAMP-004",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Illegal transition from " + fromStatus + " to " + toStatus + " for campaign #" + campaignId +
                    ". Permitted next states: " + fromStatus.getAllowedNextStatuses()
            );
        }

        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> beforeSnapshot = mapCampaignSnapshot(campaign);

        // Guard: Policy Campaign Approval Requirement (Module 18)
        if (fromStatus == ReferralCampaignStatus.DRAFT &&
                (toStatus == ReferralCampaignStatus.ACTIVE || toStatus == ReferralCampaignStatus.SCHEDULED)) {
            if (campaign.getPolicyVersionId() != null) {
                Optional<ReferralPolicyVersionEntity> policyOpt = policyVersionRepository.findById(campaign.getPolicyVersionId());
                if (policyOpt.isPresent() && Boolean.TRUE.equals(policyOpt.get().getRequireCampaignApproval())) {
                    throw new ReferralDomainException(
                            "REF-CAMP-018",
                            ReferralErrorCode.REFERRAL_VALIDATION_FAILED,
                            "Campaign requires administrative approval before activation as mandated by referral policy '" +
                            policyOpt.get().getPolicyCode() + "'"
                    );
                }
            }
        }

        // Transition-specific precondition validations
        switch (toStatus) {
            case PENDING_APPROVAL, APPROVED, REJECTED -> {
                // Handled via administrative review or lifecycle transition
            }
            case SCHEDULED -> {
                LocalDateTime start = request.getScheduledStartDate() != null ? request.getScheduledStartDate() : campaign.getStartDate();
                if (start == null || !start.isAfter(now)) {
                    throw new ReferralValidationException(
                            "Scheduling a campaign requires a future start date",
                            Map.of("startDate", "Must be in the future")
                    );
                }
                campaign.setStartDate(start);
                if (request.getScheduledEndDate() != null) {
                    if (request.getScheduledEndDate().isBefore(start)) {
                        throw new ReferralValidationException(
                            "Scheduled end date cannot precede scheduled start date",
                            Map.of("endDate", "Must be >= startDate")
                        );
                    }
                    campaign.setEndDate(request.getScheduledEndDate());
                }
            }
            case ACTIVE -> {
                ReferralCampaignActivationReadinessDto readiness = evaluateActivationReadiness(
                        authentication, effectiveCompanyId, campaignId);
                if (!readiness.isCanActivate()) {
                    throw new ReferralDomainException(
                            "REF-CAMP-005",
                            ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                            "Campaign activation prerequisites failed: " + readiness.getChecks().stream()
                                    .filter(c -> !c.isPassed())
                                    .map(c -> c.getCheckName() + " (" + c.getDetails() + ")")
                                    .toList()
                    );
                }
                if (campaign.getActivatedAt() == null) {
                    campaign.setActivatedAt(now);
                }
            }
            case PAUSED -> {
                log.info("Pausing campaign id={}, reason={}", campaignId, request.getReason());
            }
            case SUSPENDED -> {
                if (request.getReason() == null || request.getReason().trim().length() < 5) {
                    throw new ReferralValidationException(
                            "A substantive suspension reason (minimum 5 characters) is required",
                            Map.of("reason", "Must provide justification for suspension")
                    );
                }
                campaign.setSuspendedAt(now);
                campaign.setSuspensionReason(request.getReason().trim());
                log.info("Suspending campaign id={}, reason={}", campaignId, request.getReason());
            }
            case CLOSED -> {
                campaign.setClosedAt(now);
            }
            case CANCELLED -> {
                if (request.getReason() == null || request.getReason().trim().length() < 5) {
                    throw new ReferralValidationException(
                            "A substantive cancellation reason (minimum 5 characters) is required",
                            Map.of("reason", "Must provide justification for cancellation")
                    );
                }
                campaign.setCancelledAt(now);
                campaign.setCancellationReason(request.getReason().trim());
            }
            case ARCHIVED -> {
                campaign.setArchivedAt(now);
            }
            default -> throw new IllegalStateException("Unhandled transition state: " + toStatus);
        }

        campaign.setStatus(toStatus);
        campaign.setUpdatedByUserId(principal.getId());

        ReferralCampaignEntity updated = campaignRepository.save(campaign);

        // Record history
        recordLifecycleHistory(updated, fromStatus, toStatus, principal, request.getReason());

        // Record Module 07 Audit Event
        Map<String, Object> afterSnapshot = mapCampaignSnapshot(updated);
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_CAMPAIGN",
                updated.getId(),
                null,
                null,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Transitioned campaign '" + updated.getName() + "' from " + fromStatus + " to " + toStatus,
                beforeSnapshot,
                afterSnapshot,
                request.getReason(),
                null,
                "CAMPAIGN_LIFECYCLE_ENGINE",
                Map.of("fromStatus", fromStatus.name(), "toStatus", toStatus.name())
        );

        log.info("Campaign id={} transitioned from {} to {}", updated.getId(), fromStatus, toStatus);
        return toDto(updated, authentication);
    }

    @Override
    @Transactional(readOnly = true)
    public RecruiterReferralWorkspaceSummaryDto getWorkspaceSummary(
            Authentication authentication,
            Long companyId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean canManage = canManageCompanyCampaigns(authentication, effectiveCompanyId);
        boolean canViewRewards = canViewCompanyRewards(authentication, effectiveCompanyId);
        String resolvedRole = resolveCompanyRoleLabel(authentication, effectiveCompanyId, principal);

        List<ReferralCampaignEntity> campaigns = campaignRepository.findByCompanyId(effectiveCompanyId);
        long totalCampaigns = campaigns != null ? campaigns.size() : 0L;
        long activeCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.ACTIVE);
        long draftCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.DRAFT);
        long scheduledCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.SCHEDULED);
        long pendingApprovalCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.PENDING_APPROVAL)
                + countCampaignsByStatus(campaigns, ReferralCampaignStatus.APPROVED);
        long pausedCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.PAUSED);
        long suspendedCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.SUSPENDED);
        long closedCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.CLOSED);
        long cancelledCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.CANCELLED);
        long archivedCampaigns = countCampaignsByStatus(campaigns, ReferralCampaignStatus.ARCHIVED);

        long totalReferralsAttributed = 0L;
        long referralsProgressing = 0L;
        long completedReferrals = 0L;
        if (submissionRepository != null) {
            List<ReferralSubmissionEntity> submissions = submissionRepository.findByCompanyId(effectiveCompanyId);
            if (submissions != null) {
                totalReferralsAttributed = submissions.size();
                referralsProgressing = submissions.stream()
                        .filter(s -> s.getLifecycleStatus() != null && !s.getLifecycleStatus().isTerminal())
                        .count();
                completedReferrals = submissions.stream()
                        .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED)
                        .count();
            }
        }

        Long confirmedRewardsCount = null;
        BigDecimal totalConfirmedCredits = null;
        RewardUnitType rewardUnitType = null;

        if (canViewRewards) {
            confirmedRewardsCount = 0L;
            totalConfirmedCredits = BigDecimal.ZERO;
            rewardUnitType = RewardUnitType.HIRR_CREDITS;
            if (creditAwardRecordRepository != null) {
                List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId);
                if (awards != null) {
                    List<ReferralCreditAwardRecordEntity> qualifying = awards.stream()
                            .filter(this::isQualifyingSafeAward)
                            .toList();
                    confirmedRewardsCount = (long) qualifying.size();
                    totalConfirmedCredits = qualifying.stream()
                            .map(a -> a.getCreditQuantity() != null ? a.getCreditQuantity() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                }
            }
        }

        return RecruiterReferralWorkspaceSummaryDto.builder()
                .companyId(effectiveCompanyId)
                .companyRole(resolvedRole)
                .canManageCampaigns(canManage)
                .canViewRewardMetrics(canViewRewards)
                .totalCampaigns(totalCampaigns)
                .activeCampaigns(activeCampaigns)
                .draftCampaigns(draftCampaigns)
                .scheduledCampaigns(scheduledCampaigns)
                .pendingApprovalCampaigns(pendingApprovalCampaigns)
                .pausedCampaigns(pausedCampaigns)
                .suspendedCampaigns(suspendedCampaigns)
                .closedCampaigns(closedCampaigns)
                .cancelledCampaigns(cancelledCampaigns)
                .archivedCampaigns(archivedCampaigns)
                .totalReferralsAttributed(totalReferralsAttributed)
                .referralsProgressing(referralsProgressing)
                .completedReferrals(completedReferrals)
                .confirmedQualifyingRewardsCount(confirmedRewardsCount)
                .totalConfirmedCreditRewards(totalConfirmedCredits)
                .rewardUnitType(rewardUnitType)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCampaignParticipationSummaryDto getCampaignParticipationSummary(
            Authentication authentication,
            Long companyId,
            Long campaignId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);
        boolean canViewRewards = canViewCompanyRewards(authentication, effectiveCompanyId);

        long activeJobsCount = campaignJobRepository != null
                ? campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(campaignId, effectiveCompanyId, ReferralCampaignJobStatus.ACTIVE)
                : 0L;
        long associatedJobsCount = campaignJobRepository != null
                ? Math.max(activeJobsCount, campaignJobRepository.countByCampaignIdAndCompanyId(campaignId, effectiveCompanyId))
                : 0L;

        long activeTokensCount = 0L;
        if (tokenRepository != null) {
            List<?> activeTokens = tokenRepository.findByCompanyIdAndCampaignIdAndStatusOrderByCreatedAtDesc(
                    effectiveCompanyId, campaignId, TokenStatus.ACTIVE);
            activeTokensCount = activeTokens != null ? activeTokens.size() : 0L;
        }

        List<ReferralSubmissionEntity> submissions = submissionRepository != null
                ? submissionRepository.findByCompanyIdAndCampaignId(effectiveCompanyId, campaignId)
                : List.of();
        if (submissions == null) {
            submissions = List.of();
        }

        long totalReferrals = submissions.size();
        long awaitingProgress = submissions.stream()
                .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.DRAFT
                        || s.getLifecycleStatus() == ReferralLifecycleState.SUBMITTED
                        || s.getLifecycleStatus() == ReferralLifecycleState.PENDING_CANDIDATE_ACTION)
                .count();
        long inEvaluation = submissions.stream()
                .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.CANDIDATE_ACCEPTED
                        || s.getLifecycleStatus() == ReferralLifecycleState.ELIGIBILITY_PENDING
                        || s.getLifecycleStatus() == ReferralLifecycleState.ELIGIBLE
                        || s.getLifecycleStatus() == ReferralLifecycleState.APPLICATION_LINKED
                        || s.getLifecycleStatus() == ReferralLifecycleState.IN_RECRUITMENT
                        || s.getLifecycleStatus() == ReferralLifecycleState.REQUIRES_REVIEW)
                .count();
        long completedReferrals = submissions.stream()
                .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED)
                .count();
        long closedOrDisqualified = submissions.stream()
                .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.DISQUALIFIED
                        || s.getLifecycleStatus() == ReferralLifecycleState.EXPIRED
                        || s.getLifecycleStatus() == ReferralLifecycleState.CANCELLED)
                .count();

        List<ReferralCampaignParticipationSummaryDto.CampaignActivityItemDto> recentActivity = submissions.stream()
                .sorted(Comparator.comparing(
                        (ReferralSubmissionEntity s) -> s.getUpdatedAt() != null ? s.getUpdatedAt() : s.getSubmittedAt(),
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(this::toSafeActivityItem)
                .toList();

        Long confirmedRewardsCount = null;
        Long pendingMaturationCount = null;
        Long maturedAvailableCount = null;
        BigDecimal configuredDefaultReward = null;
        BigDecimal configuredMaxRewardCap = null;
        BigDecimal totalIssuedCredits = null;
        RewardUnitType rewardUnitType = null;

        if (canViewRewards) {
            configuredDefaultReward = campaign.getDefaultCreditReward() != null
                    ? campaign.getDefaultCreditReward()
                    : campaign.getBountyAmount();
            configuredMaxRewardCap = campaign.getMaxCreditRewardCap() != null
                    ? campaign.getMaxCreditRewardCap()
                    : campaign.getMaxBountyCap();
            rewardUnitType = campaign.getRewardUnitType() != null
                    ? campaign.getRewardUnitType()
                    : RewardUnitType.HIRR_CREDITS;

            List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository != null
                    ? creditAwardRecordRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(effectiveCompanyId, campaignId)
                    : List.of();
            if (awards == null) {
                awards = List.of();
            }

            List<ReferralCreditAwardRecordEntity> qualifying = awards.stream()
                    .filter(this::isQualifyingSafeAward)
                    .toList();

            confirmedRewardsCount = (long) qualifying.size();
            pendingMaturationCount = qualifying.stream()
                    .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.PENDING
                            || a.getLifecycleState() == CreditRewardLifecycleState.ELIGIBLE
                            || a.getLifecycleState() == CreditRewardLifecycleState.APPROVED)
                    .count();
            maturedAvailableCount = qualifying.stream()
                    .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE
                            || a.getLifecycleState() == CreditRewardLifecycleState.RESERVED
                            || a.getLifecycleState() == CreditRewardLifecycleState.REDEEMED)
                    .count();
            totalIssuedCredits = qualifying.stream()
                    .map(a -> a.getCreditQuantity() != null ? a.getCreditQuantity() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return ReferralCampaignParticipationSummaryDto.builder()
                .campaignId(campaign.getId())
                .companyId(effectiveCompanyId)
                .campaignCode(campaign.getCampaignCode())
                .campaignName(campaign.getName())
                .status(campaign.getStatus())
                .associatedJobsCount(associatedJobsCount)
                .activeJobsCount(activeJobsCount)
                .activeReferralTokensCount(activeTokensCount)
                .totalReferralsAttributed(totalReferrals)
                .referralsAwaitingProgress(awaitingProgress)
                .referralsInEvaluation(inEvaluation)
                .completedReferrals(completedReferrals)
                .closedOrDisqualifiedReferrals(closedOrDisqualified)
                .rewardMetricsAuthorized(canViewRewards)
                .confirmedQualifyingRewardsCount(confirmedRewardsCount)
                .pendingMaturationRewardsCount(pendingMaturationCount)
                .maturedAvailableRewardsCount(maturedAvailableCount)
                .configuredDefaultCreditReward(configuredDefaultReward)
                .configuredMaxCreditRewardCap(configuredMaxRewardCap)
                .totalIssuedCredits(totalIssuedCredits)
                .rewardUnitType(rewardUnitType)
                .recentActivity(recentActivity)
                .build();
    }

    @Override
    @Transactional
    public ReferralCampaignDto scheduleCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            LocalDateTime scheduledStartDate,
            LocalDateTime scheduledEndDate) {

        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.SCHEDULED)
                        .scheduledStartDate(scheduledStartDate)
                        .scheduledEndDate(scheduledEndDate)
                        .reason("Scheduled activation requested by operator")
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto activateCampaign(Authentication authentication, Long companyId, Long campaignId) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.ACTIVE)
                        .reason("Campaign activated")
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto pauseCampaign(Authentication authentication, Long companyId, Long campaignId, String reason) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.PAUSED)
                        .reason(reason != null ? reason : "Campaign paused by operator")
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto resumeCampaign(Authentication authentication, Long companyId, Long campaignId) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.ACTIVE)
                        .reason("Campaign resumed from paused state")
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto closeCampaign(Authentication authentication, Long companyId, Long campaignId, String reason) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.CLOSED)
                        .reason(reason != null ? reason : "Campaign closed by operator")
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto cancelCampaign(Authentication authentication, Long companyId, Long campaignId, String reason) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.CANCELLED)
                        .reason(reason)
                        .build());
    }

    @Override
    @Transactional
    public ReferralCampaignDto archiveCampaign(Authentication authentication, Long companyId, Long campaignId) {
        return transitionCampaignState(authentication, companyId, campaignId,
                ReferralCampaignTransitionRequest.builder()
                        .toStatus(ReferralCampaignStatus.ARCHIVED)
                        .reason("Campaign archived for historical audit retention")
                        .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralCampaignLifecycleHistoryDto> getCampaignLifecycleHistory(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        findCampaignOrThrow(campaignId, effectiveCompanyId); // verify existence & tenant ownership

        Page<ReferralCampaignLifecycleHistoryEntity> page = historyRepository
                .findByCampaignIdAndCompanyIdOrderByTransitionTimestampDesc(campaignId, effectiveCompanyId, pageable);

        return page.map(this::toHistoryDto);
    }

    @Override
    @Transactional
    public ReferralCampaignSchedulerSweepResultDto runScheduledLifecycleSweep(
            Authentication authentication,
            Long companyId) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        LocalDateTime now = LocalDateTime.now();
        String sweepId = "SWEEP-" + UUID.randomUUID().toString().substring(0, 8);

        List<Long> activatedIds = new ArrayList<>();
        List<Long> closedIds = new ArrayList<>();
        List<String> failures = new ArrayList<>();

        // 1. Scheduled -> ACTIVE
        List<ReferralCampaignEntity> dueToActivate = (companyId != null && !isPlatformAdmin)
                ? campaignRepository.findByCompanyIdAndStatusAndStartDateLessThanEqual(companyId, ReferralCampaignStatus.SCHEDULED, now)
                : campaignRepository.findByStatusAndStartDateLessThanEqual(ReferralCampaignStatus.SCHEDULED, now);

        for (ReferralCampaignEntity camp : dueToActivate) {
            try {
                // Revalidate activation conditions
                if (camp.getEndDate() != null && camp.getEndDate().isBefore(now)) {
                    // Start and end are both in past -> close immediately
                    camp.setStatus(ReferralCampaignStatus.CLOSED);
                    camp.setClosedAt(now);
                    campaignRepository.save(camp);
                    closedIds.add(camp.getId());
                    recordLifecycleHistory(camp, ReferralCampaignStatus.SCHEDULED, ReferralCampaignStatus.CLOSED, principal, "Auto-closed: end date already passed upon scheduled activation");
                } else {
                    camp.setStatus(ReferralCampaignStatus.ACTIVE);
                    if (camp.getActivatedAt() == null) {
                        camp.setActivatedAt(now);
                    }
                    campaignRepository.save(camp);
                    activatedIds.add(camp.getId());
                    recordLifecycleHistory(camp, ReferralCampaignStatus.SCHEDULED, ReferralCampaignStatus.ACTIVE, principal, "Auto-activated by scheduled lifecycle sweep " + sweepId);
                }
            } catch (Exception ex) {
                log.error("Failed to auto-activate scheduled campaign id={}: {}", camp.getId(), ex.getMessage());
                failures.add("Campaign #" + camp.getId() + " activation failed: " + ex.getMessage());
            }
        }

        // 2. Expired ACTIVE -> CLOSED
        List<ReferralCampaignEntity> expiredActive = (companyId != null && !isPlatformAdmin)
                ? campaignRepository.findByCompanyIdAndStatusAndEndDateLessThanEqual(companyId, ReferralCampaignStatus.ACTIVE, now)
                : campaignRepository.findByStatusAndEndDateLessThanEqual(ReferralCampaignStatus.ACTIVE, now);

        for (ReferralCampaignEntity camp : expiredActive) {
            try {
                camp.setStatus(ReferralCampaignStatus.CLOSED);
                camp.setClosedAt(now);
                campaignRepository.save(camp);
                closedIds.add(camp.getId());
                recordLifecycleHistory(camp, ReferralCampaignStatus.ACTIVE, ReferralCampaignStatus.CLOSED, principal, "Auto-closed by scheduled lifecycle sweep (end date expired)");
            } catch (Exception ex) {
                log.error("Failed to auto-close expired active campaign id={}: {}", camp.getId(), ex.getMessage());
                failures.add("Campaign #" + camp.getId() + " closure failed: " + ex.getMessage());
            }
        }

        log.info("Lifecycle sweep {} complete: activated={}, closed={}, failures={}",
                sweepId, activatedIds.size(), closedIds.size(), failures.size());

        return ReferralCampaignSchedulerSweepResultDto.builder()
                .sweepId(sweepId)
                .executedAt(now)
                .activatedCampaignCount(activatedIds.size())
                .closedCampaignCount(closedIds.size())
                .activatedCampaignIds(activatedIds)
                .closedCampaignIds(closedIds)
                .failures(failures)
                .build();
    }

    private void verifyCampaignCreationAllowed(
            Authentication authentication,
            Long companyId,
            LocalDateTime startDate,
            LocalDateTime endDate) {

        if (!configurationService.isReferralSubsystemEnabled()) {
            throw new ReferralDomainException(
                    "REF-CFG-001",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "The referral subsystem is currently disabled at the platform level."
            );
        }

        int currentActive = (int) campaignRepository.countByCompanyIdAndStatus(companyId, ReferralCampaignStatus.ACTIVE);
        int durationDays = 30;
        if (startDate != null && endDate != null) {
            durationDays = (int) java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
        }

        configurationService.verifyCampaignLimits(authentication, companyId, currentActive, durationDays);
    }

    private ReferralCampaignEntity findCampaignOrThrow(Long campaignId, Long companyId) {
        return campaignRepository.findByIdAndCompanyId(campaignId, companyId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REFERRAL_RESOURCE_NOT_FOUND",
                        "Referral campaign #" + campaignId + " not found within company #" + companyId
                ));
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin targeting campaign operations",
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
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            if (permission != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated user principal required");
        }
        return principal;
    }

    private void recordLifecycleHistory(
            ReferralCampaignEntity campaign,
            ReferralCampaignStatus fromStatus,
            ReferralCampaignStatus toStatus,
            UserPrincipal actor,
            String reason) {

        ReferralCampaignLifecycleHistoryEntity history = ReferralCampaignLifecycleHistoryEntity.builder()
                .campaignId(campaign.getId())
                .companyId(campaign.getCompanyId())
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorUserId(actor != null ? actor.getId() : null)
                .actorRole(actor != null && actor.getRole() != null ? actor.getRole().name() : "SYSTEM")
                .transitionReason(reason)
                .correlationId(CorrelationContext.getCorrelationId())
                .transitionTimestamp(LocalDateTime.now())
                .build();

        historyRepository.save(history);
    }

    private Map<String, Object> mapCampaignSnapshot(ReferralCampaignEntity entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("campaignCode", entity.getCampaignCode());
        map.put("name", entity.getName());
        map.put("status", entity.getStatus() != null ? entity.getStatus().name() : null);
        map.put("bountyAmount", entity.getBountyAmount());
        map.put("currency", entity.getCurrency());
        map.put("rewardUnitType", entity.getRewardUnitType() != null ? entity.getRewardUnitType().name() : null);
        map.put("defaultCreditReward", entity.getDefaultCreditReward());
        map.put("maxCreditRewardCap", entity.getMaxCreditRewardCap());
        map.put("startDate", entity.getStartDate() != null ? entity.getStartDate().toString() : null);
        map.put("endDate", entity.getEndDate() != null ? entity.getEndDate().toString() : null);
        map.put("version", entity.getVersion());
        return map;
    }

    private boolean isRewardConfigurationModificationRequested(
            ReferralCampaignEntity entity,
            ReferralCampaignUpdateRequest request) {
        if (request == null) {
            return false;
        }
        if (request.getBountyAmount() != null
                && (entity.getBountyAmount() == null || request.getBountyAmount().compareTo(entity.getBountyAmount()) != 0)) {
            return true;
        }
        if (request.getMaxBountyCap() != null
                && (entity.getMaxBountyCap() == null || request.getMaxBountyCap().compareTo(entity.getMaxBountyCap()) != 0)) {
            return true;
        }
        if (request.getDefaultCreditReward() != null
                && (entity.getDefaultCreditReward() == null || request.getDefaultCreditReward().compareTo(entity.getDefaultCreditReward()) != 0)) {
            return true;
        }
        if (request.getMaxCreditRewardCap() != null
                && (entity.getMaxCreditRewardCap() == null || request.getMaxCreditRewardCap().compareTo(entity.getMaxCreditRewardCap()) != 0)) {
            return true;
        }
        return request.getRewardUnitType() != null
                && entity.getRewardUnitType() != null
                && request.getRewardUnitType() != entity.getRewardUnitType();
    }

    private boolean canViewCompanyRewards(Authentication authentication, Long companyId) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return true;
        }
        if (authorizationService != null) {
            ReferralEffectivePermissionsDto effective = authorizationService.getEffectivePermissions(authentication, companyId);
            if (effective != null && effective.getEffectivePermissions() != null) {
                return effective.getEffectivePermissions().contains(ReferralPermission.REFERRAL_REWARD_COMPANY_READ.name());
            }
            if (authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_REWARD_COMPANY_READ, companyId)) {
                return true;
            }
        }
        return principal.getRole() != Role.HIRING_MANAGER
                && principal.getRole() != Role.INTERVIEWER
                && principal.getRole() != Role.USER;
    }

    private boolean canManageCompanyCampaigns(Authentication authentication, Long companyId) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN) {
            return true;
        }
        if (principal.getRole() == Role.ADMIN) {
            return false;
        }
        if (authorizationService != null) {
            ReferralEffectivePermissionsDto effective = authorizationService.getEffectivePermissions(authentication, companyId);
            if (effective != null && effective.getEffectivePermissions() != null) {
                return effective.getEffectivePermissions().contains(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE.name());
            }
            if (authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId)) {
                return true;
            }
        }
        return principal.getRole() == Role.COMPANY_OWNER
                || principal.getRole() == Role.COMPANY_ADMIN
                || principal.getRole() == Role.RECRUITER;
    }

    private String resolveCompanyRoleLabel(Authentication authentication, Long companyId, UserPrincipal principal) {
        if (authorizationService != null) {
            ReferralEffectivePermissionsDto effective = authorizationService.getEffectivePermissions(authentication, companyId);
            if (effective != null && effective.getCompanyRole() != null && !effective.getCompanyRole().isBlank()) {
                return effective.getCompanyRole();
            }
        }
        return principal != null && principal.getRole() != null ? principal.getRole().name() : "RECRUITER";
    }

    private long countCampaignsByStatus(List<ReferralCampaignEntity> campaigns, ReferralCampaignStatus status) {
        if (campaigns == null || status == null) {
            return 0L;
        }
        return campaigns.stream().filter(c -> c.getStatus() == status).count();
    }

    private boolean isQualifyingSafeAward(ReferralCreditAwardRecordEntity award) {
        if (award == null) {
            return false;
        }
        if (Boolean.TRUE.equals(award.getFraudConfirmed()) || Boolean.TRUE.equals(award.getFraudInvestigationOpen())) {
            return false;
        }
        CreditRewardLifecycleState state = award.getLifecycleState();
        return state != CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW
                && state != CreditRewardLifecycleState.CANCELLED
                && state != CreditRewardLifecycleState.REVERSED;
    }

    private ReferralCampaignParticipationSummaryDto.CampaignActivityItemDto toSafeActivityItem(ReferralSubmissionEntity s) {
        String first = s.getCandidateFirstName() != null && !s.getCandidateFirstName().isBlank()
                ? s.getCandidateFirstName().trim().substring(0, 1).toUpperCase() + "."
                : "C.";
        String last = s.getCandidateLastName() != null && !s.getCandidateLastName().isBlank()
                ? s.getCandidateLastName().trim().substring(0, 1).toUpperCase() + "."
                : "";
        ReferralLifecycleState state = s.getLifecycleStatus() != null
                ? s.getLifecycleStatus()
                : ReferralLifecycleState.SUBMITTED;
        String stageLabel = switch (state) {
            case DRAFT, SUBMITTED, PENDING_CANDIDATE_ACTION -> "Awaiting Candidate / Initial Review";
            case CANDIDATE_ACCEPTED, ELIGIBILITY_PENDING, ELIGIBLE, APPLICATION_LINKED -> "Eligibility Verified / Application Linked";
            case IN_RECRUITMENT, REQUIRES_REVIEW -> "In Recruitment Evaluation";
            case COMPLETED -> "Completed / Qualifying Outcome";
            case DISQUALIFIED, EXPIRED, CANCELLED -> "Closed / Inactive";
        };
        return ReferralCampaignParticipationSummaryDto.CampaignActivityItemDto.builder()
                .submissionId(s.getId())
                .jobId(s.getJobId())
                .candidateInitials((first + " " + last).trim())
                .stageCode(state.name())
                .stageLabel(stageLabel)
                .eligibilityStatus(s.getEligibilityStatus() != null ? s.getEligibilityStatus().name() : "PENDING_VALIDATION")
                .submittedAt(s.getSubmittedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private ReferralCampaignDto toDto(ReferralCampaignEntity entity) {
        return toDto(entity, null);
    }

    private ReferralCampaignDto toDto(ReferralCampaignEntity entity, Authentication authentication) {
        boolean rewardAuthorized = authentication == null || canViewCompanyRewards(authentication, entity.getCompanyId());
        boolean manageAuthorized = authentication == null || canManageCompanyCampaigns(authentication, entity.getCompanyId());

        long activeJobsCount = 0L;
        long associatedJobsCount = 0L;
        if (campaignJobRepository != null && entity.getId() != null && entity.getCompanyId() != null) {
            activeJobsCount = campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(
                    entity.getId(), entity.getCompanyId(), ReferralCampaignJobStatus.ACTIVE);
            associatedJobsCount = Math.max(
                    activeJobsCount,
                    campaignJobRepository.countByCampaignIdAndCompanyId(entity.getId(), entity.getCompanyId())
            );
        }

        long totalReferralsCount = 0L;
        long progressingReferralsCount = 0L;
        long completedReferralsCount = 0L;
        if (submissionRepository != null && entity.getId() != null && entity.getCompanyId() != null) {
            List<ReferralSubmissionEntity> subs = submissionRepository.findByCompanyIdAndCampaignId(
                    entity.getCompanyId(), entity.getId());
            if (subs != null) {
                totalReferralsCount = subs.size();
                progressingReferralsCount = subs.stream()
                        .filter(s -> s.getLifecycleStatus() != null && !s.getLifecycleStatus().isTerminal())
                        .count();
                completedReferralsCount = subs.stream()
                        .filter(s -> s.getLifecycleStatus() == ReferralLifecycleState.COMPLETED)
                        .count();
            }
        }

        Set<ReferralCampaignStatus> nextStatuses = manageAuthorized && entity.getStatus() != null
                ? entity.getStatus().getAllowedNextStatuses()
                : Set.of();

        return ReferralCampaignDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignCode(entity.getCampaignCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .referralType(entity.getReferralType())
                .status(entity.getStatus())
                .bountyAmount(rewardAuthorized ? entity.getBountyAmount() : null)
                .currency(rewardAuthorized ? entity.getCurrency() : null)
                .maxBountyCap(rewardAuthorized ? entity.getMaxBountyCap() : null)
                .rewardUnitType(rewardAuthorized ? (entity.getRewardUnitType() != null ? entity.getRewardUnitType() : RewardUnitType.HIRR_CREDITS) : null)
                .defaultCreditReward(rewardAuthorized ? (entity.getDefaultCreditReward() != null ? entity.getDefaultCreditReward() : entity.getBountyAmount()) : null)
                .maxCreditRewardCap(rewardAuthorized ? (entity.getMaxCreditRewardCap() != null ? entity.getMaxCreditRewardCap() : entity.getMaxBountyCap()) : null)
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .ownerUserId(entity.getOwnerUserId())
                .createdByUserId(entity.getCreatedByUserId())
                .updatedByUserId(entity.getUpdatedByUserId())
                .adminNotes(entity.getAdminNotes())
                .activatedAt(entity.getActivatedAt())
                .closedAt(entity.getClosedAt())
                .suspendedAt(entity.getSuspendedAt())
                .suspensionReason(entity.getSuspensionReason())
                .cancelledAt(entity.getCancelledAt())
                .cancellationReason(entity.getCancellationReason())
                .archivedAt(entity.getArchivedAt())
                .policyVersionId(entity.getPolicyVersionId())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .allowedNextStatuses(nextStatuses)
                .associatedJobsCount(associatedJobsCount)
                .activeJobsCount(activeJobsCount)
                .totalReferralsCount(totalReferralsCount)
                .progressingReferralsCount(progressingReferralsCount)
                .completedReferralsCount(completedReferralsCount)
                .rewardConfigAuthorized(rewardAuthorized)
                .canManageCampaign(manageAuthorized)
                .build();
    }

    private ReferralCampaignLifecycleHistoryDto toHistoryDto(ReferralCampaignLifecycleHistoryEntity entity) {
        return ReferralCampaignLifecycleHistoryDto.builder()
                .id(entity.getId())
                .campaignId(entity.getCampaignId())
                .companyId(entity.getCompanyId())
                .fromStatus(entity.getFromStatus())
                .toStatus(entity.getToStatus())
                .actorUserId(entity.getActorUserId())
                .actorRole(entity.getActorRole())
                .transitionReason(entity.getTransitionReason())
                .correlationId(entity.getCorrelationId())
                .transitionTimestamp(entity.getTransitionTimestamp())
                .build();
    }
}

