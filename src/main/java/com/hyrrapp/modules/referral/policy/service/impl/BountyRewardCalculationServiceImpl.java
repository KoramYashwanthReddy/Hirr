package com.hyrrapp.modules.referral.policy.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.budget.dto.CampaignBountyReservationDto;
import com.hyrrapp.modules.referral.budget.dto.CreateBountyReservationRequest;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.policy.dto.*;
import com.hyrrapp.modules.referral.policy.entity.*;
import com.hyrrapp.modules.referral.policy.enums.*;
import com.hyrrapp.modules.referral.policy.repository.*;
import com.hyrrapp.modules.referral.policy.service.BountyRewardCalculationService;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BountyRewardCalculationServiceImpl implements BountyRewardCalculationService {

    private final BountyPolicyRepository policyRepository;
    private final BountyPolicyVersionRepository versionRepository;
    private final BountyTierDefinitionRepository tierRepository;
    private final RewardCalculationRecordRepository calculationRepository;
    private final BountyPolicyAuditLogRepository auditLogRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CampaignBudgetReservationService budgetReservationService;
    private final DomainEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;

    private static final String DEFAULT_CURRENCY = "USD";

    @Override
    @Transactional
    public BountyPolicyDto createPolicy(Long companyId, Long campaignId, CreateBountyPolicyRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = validateCampaignBelongsToCompany(companyId, campaignId);
        Long userId = resolveUserId(authentication);

        if (policyRepository.existsByCompanyIdAndCampaignIdAndName(companyId, campaignId, request.getName().trim())) {
            throw new BadRequestException("A bounty policy with name '" + request.getName() + "' already exists for this campaign");
        }

        String curr = resolveCurrency(request.getCurrency(), campaign.getCurrency());
        String policyCode = "POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        if (request.getFixedBountyAmount() != null) {
            currencyPrecisionService.validateInputPrecision(request.getFixedBountyAmount(), curr);
        }
        if (request.getMaxBountyCap() != null) {
            currencyPrecisionService.validateInputPrecision(request.getMaxBountyCap(), curr);
        }

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .policyCode(policyCode)
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(request.getJobId())
                .name(request.getName().trim())
                .description(request.getDescription())
                .bountyType(request.getBountyType() != null ? request.getBountyType() : BountyType.TIERED_MILESTONE)
                .status(BountyPolicyStatus.DRAFT)
                .currentVersionNumber(1)
                .currency(curr)
                .fixedBountyAmount(request.getFixedBountyAmount() != null ? currencyPrecisionService.roundToCurrencyPrecision(request.getFixedBountyAmount(), curr, RoundingMode.HALF_UP) : null)
                .maxBountyCap(request.getMaxBountyCap() != null ? currencyPrecisionService.roundToCurrencyPrecision(request.getMaxBountyCap(), curr, RoundingMode.HALF_UP) : null)
                .accumulationRule(request.getAccumulationRule() != null ? request.getAccumulationRule() : TierAccumulationRule.INCREMENTAL_MILESTONES)
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveTo(request.getEffectiveTo())
                .createdByUserId(userId)
                .build();

        if (policy.getBountyType() == BountyType.TIERED_MILESTONE && request.getTiers() != null) {
            int order = 1;
            for (BountyTierDto tierDto : request.getTiers()) {
                if (tierDto.getRewardAmount() != null) {
                    currencyPrecisionService.validateInputPrecision(tierDto.getRewardAmount(), curr);
                }
                BountyTierDefinitionEntity tier = BountyTierDefinitionEntity.builder()
                        .tierCode("TIER-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                        .tierName(tierDto.getTierName().trim())
                        .rewardMilestone(tierDto.getRewardMilestone())
                        .rewardAmount(tierDto.getRewardAmount() != null ? currencyPrecisionService.roundToCurrencyPrecision(tierDto.getRewardAmount(), curr, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                        .currency(curr)
                        .tierOrder(tierDto.getTierOrder() != null ? tierDto.getTierOrder() : order++)
                        .holdDurationDays(tierDto.getHoldDurationDays() != null ? tierDto.getHoldDurationDays() : 30)
                        .conditionsJson(tierDto.getConditionsJson())
                        .build();
                policy.addTier(tier);
            }
        }

        BountyPolicyEntity saved = policyRepository.save(policy);

        logAudit(companyId, campaignId, saved.getId(), saved.getCurrentVersionNumber(), "CREATE_POLICY", authentication.getName(), null, null);
        publishDomainEvent(EventType.BOUNTY_POLICY_CREATED, companyId, campaignId, saved.getId(), "Bounty policy created: " + saved.getName());

        return toPolicyDto(saved);
    }

    @Override
    @Transactional
    public BountyPolicyDto updatePolicy(Long companyId, Long campaignId, Long policyId, UpdateBountyPolicyRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        BountyPolicyEntity policy = getPolicyOrThrow(companyId, campaignId, policyId);

        if (policy.getStatus() == BountyPolicyStatus.RETIRED) {
            throw new BadRequestException("Cannot modify retired bounty policy " + policyId);
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            policy.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            policy.setDescription(request.getDescription());
        }
        if (request.getJobId() != null) {
            policy.setJobId(request.getJobId());
        }
        if (request.getBountyType() != null) {
            policy.setBountyType(request.getBountyType());
        }
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            policy.setCurrency(request.getCurrency().trim().toUpperCase());
        }
        if (request.getFixedBountyAmount() != null) {
            policy.setFixedBountyAmount(request.getFixedBountyAmount().setScale(2, RoundingMode.HALF_UP));
        }
        if (request.getMaxBountyCap() != null) {
            policy.setMaxBountyCap(request.getMaxBountyCap().setScale(2, RoundingMode.HALF_UP));
        }
        if (request.getAccumulationRule() != null) {
            policy.setAccumulationRule(request.getAccumulationRule());
        }
        if (request.getEffectiveFrom() != null) {
            policy.setEffectiveFrom(request.getEffectiveFrom());
        }
        if (request.getEffectiveTo() != null) {
            policy.setEffectiveTo(request.getEffectiveTo());
        }

        if (request.getTiers() != null && !request.getTiers().isEmpty()) {
            policy.getTiers().clear();
            int order = 1;
            for (BountyTierDto tierDto : request.getTiers()) {
                BountyTierDefinitionEntity tier = BountyTierDefinitionEntity.builder()
                        .tierCode("TIER-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                        .tierName(tierDto.getTierName().trim())
                        .rewardMilestone(tierDto.getRewardMilestone())
                        .rewardAmount(tierDto.getRewardAmount().setScale(2, RoundingMode.HALF_UP))
                        .currency(policy.getCurrency())
                        .tierOrder(tierDto.getTierOrder() != null ? tierDto.getTierOrder() : order++)
                        .holdDurationDays(tierDto.getHoldDurationDays() != null ? tierDto.getHoldDurationDays() : 30)
                        .conditionsJson(tierDto.getConditionsJson())
                        .build();
                policy.addTier(tier);
            }
        }

        BountyPolicyEntity updated = policyRepository.save(policy);
        logAudit(companyId, campaignId, updated.getId(), updated.getCurrentVersionNumber(), "UPDATE_POLICY", authentication.getName(), null, null);
        publishDomainEvent(EventType.BOUNTY_POLICY_MODIFIED, companyId, campaignId, updated.getId(), "Bounty policy modified: " + updated.getName());

        return toPolicyDto(updated);
    }

    @Override
    @Transactional
    public BountyPolicyDto activatePolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        BountyPolicyEntity policy = getPolicyOrThrow(companyId, campaignId, policyId);
        Long userId = resolveUserId(authentication);

        if (policy.getStatus() == BountyPolicyStatus.ACTIVE) {
            return toPolicyDto(policy);
        }

        // Retire any other active policy for this campaign
        List<BountyPolicyEntity> currentlyActive = policyRepository.findByCompanyIdAndCampaignIdAndStatus(companyId, campaignId, BountyPolicyStatus.ACTIVE);
        for (BountyPolicyEntity prevActive : currentlyActive) {
            if (!prevActive.getId().equals(policy.getId())) {
                prevActive.setStatus(BountyPolicyStatus.RETIRED);
                prevActive.setRetiredAt(LocalDateTime.now());
                policyRepository.save(prevActive);
                logAudit(companyId, campaignId, prevActive.getId(), prevActive.getCurrentVersionNumber(), "RETIRE_POLICY_SUPERSEDED", authentication.getName(), null, null);
                publishDomainEvent(EventType.BOUNTY_POLICY_RETIRED, companyId, campaignId, prevActive.getId(), "Superseded by policy " + policy.getPolicyCode());
            }
        }

        // Create immutable version snapshot
        String snapshotJson = serializeTiersSnapshot(policy.getTiers());
        BountyPolicyVersionEntity version = BountyPolicyVersionEntity.builder()
                .policy(policy)
                .policyCode(policy.getPolicyCode())
                .versionNumber(policy.getCurrentVersionNumber())
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(policy.getJobId())
                .bountyType(policy.getBountyType())
                .status(BountyPolicyStatus.ACTIVE)
                .currency(policy.getCurrency())
                .fixedBountyAmount(policy.getFixedBountyAmount())
                .maxBountyCap(policy.getMaxBountyCap())
                .accumulationRule(policy.getAccumulationRule())
                .effectiveFrom(policy.getEffectiveFrom() != null ? policy.getEffectiveFrom() : LocalDateTime.now())
                .effectiveTo(policy.getEffectiveTo())
                .publishedByUserId(userId)
                .changeLog("Published version " + policy.getCurrentVersionNumber())
                .tiersSnapshot(snapshotJson)
                .build();

        for (BountyTierDefinitionEntity tier : policy.getTiers()) {
            BountyTierDefinitionEntity versionTier = BountyTierDefinitionEntity.builder()
                    .tierCode(tier.getTierCode())
                    .tierName(tier.getTierName())
                    .rewardMilestone(tier.getRewardMilestone())
                    .rewardAmount(tier.getRewardAmount())
                    .currency(tier.getCurrency())
                    .tierOrder(tier.getTierOrder())
                    .holdDurationDays(tier.getHoldDurationDays())
                    .conditionsJson(tier.getConditionsJson())
                    .build();
            version.addTier(versionTier);
        }

        versionRepository.save(version);

        policy.setStatus(BountyPolicyStatus.ACTIVE);
        policy.setActivatedByUserId(userId);
        if (policy.getEffectiveFrom() == null) {
            policy.setEffectiveFrom(LocalDateTime.now());
        }
        policy.setCurrentVersionNumber(policy.getCurrentVersionNumber() + 1);

        BountyPolicyEntity activated = policyRepository.save(policy);

        logAudit(companyId, campaignId, activated.getId(), version.getVersionNumber(), "ACTIVATE_POLICY", authentication.getName(), null, null);
        publishDomainEvent(EventType.BOUNTY_POLICY_ACTIVATED, companyId, campaignId, activated.getId(), "Bounty policy activated: " + activated.getName());

        return toPolicyDto(activated);
    }

    @Override
    @Transactional
    public BountyPolicyDto retirePolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        BountyPolicyEntity policy = getPolicyOrThrow(companyId, campaignId, policyId);

        policy.setStatus(BountyPolicyStatus.RETIRED);
        policy.setRetiredAt(LocalDateTime.now());
        BountyPolicyEntity retired = policyRepository.save(policy);

        logAudit(companyId, campaignId, retired.getId(), retired.getCurrentVersionNumber(), "RETIRE_POLICY", authentication.getName(), null, null);
        publishDomainEvent(EventType.BOUNTY_POLICY_RETIRED, companyId, campaignId, retired.getId(), "Bounty policy retired: " + retired.getName());

        return toPolicyDto(retired);
    }

    @Override
    @Transactional(readOnly = true)
    public BountyPolicyDto getPolicy(Long companyId, Long campaignId, Long policyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        BountyPolicyEntity policy = getPolicyOrThrow(companyId, campaignId, policyId);
        return toPolicyDto(policy);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BountyPolicyDto> listPolicies(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        return policyRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable)
                .map(this::toPolicyDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BountyPolicyVersionDto> getPolicyVersions(Long companyId, Long campaignId, Long policyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        getPolicyOrThrow(companyId, campaignId, policyId);
        return versionRepository.findByPolicyIdOrderByVersionNumberDesc(policyId).stream()
                .map(this::toVersionDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BountyPolicyVersionDto getPolicyVersion(Long companyId, Long campaignId, Long policyId, Integer versionNumber, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        getPolicyOrThrow(companyId, campaignId, policyId);
        BountyPolicyVersionEntity version = versionRepository.findByPolicyIdAndVersionNumber(policyId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy version " + versionNumber + " not found for policy " + policyId));
        return toVersionDto(version);
    }

    @Override
    @Transactional(readOnly = true)
    public RewardCalculationResultDto previewCalculation(Long companyId, Long campaignId, RewardCalculationPreviewRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        BountyPolicyEntity policy = resolvePolicyForCalculation(companyId, campaignId, request.getPolicyId());
        BountyPolicyVersionEntity version = resolveVersionForCalculation(policy, request.getPolicyVersionNumber());

        RewardCalculationOutcome outcome = computeRewardAmount(policy, version, request.getQualifyingMilestone(), request.getCompletedMilestones());

        return RewardCalculationResultDto.builder()
                .calculationReference("PREVIEW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(policy != null ? policy.getJobId() : null)
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .candidateId(request.getCandidateId())
                .policyId(policy != null ? policy.getId() : null)
                .policyVersionId(version != null ? version.getId() : null)
                .policyVersionNumber(version != null ? version.getVersionNumber() : null)
                .qualifyingMilestone(request.getQualifyingMilestone())
                .qualifyingTierCode(outcome.tierCode())
                .calculatedRewardAmount(outcome.amount())
                .currency(outcome.currency())
                .eligibilityOutcome(outcome.outcome())
                .calculationReason(outcome.reason())
                .rewardObligationReference("PREVIEW_ONLY")
                .reservationReference(null)
                .isReserved(false)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public RewardCalculationResultDto evaluateAndRecordReward(Long companyId, Long campaignId, EvaluateRewardRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        // 1. Idempotency Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<RewardCalculationRecordEntity> existing = calculationRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit for reward calculation key: {}", request.getIdempotencyKey());
                return toCalculationDto(existing.get());
            }
        }

        // 2. Duplicate Obligation Check
        Optional<RewardCalculationRecordEntity> existingObligation = calculationRepository.findByCompanyIdAndRewardObligationReference(
                companyId, request.getRewardObligationReference().trim());
        if (existingObligation.isPresent()) {
            log.warn("Duplicate reward obligation reference {} for company {}", request.getRewardObligationReference(), companyId);
            return toCalculationDto(existingObligation.get());
        }

        // 3. Resolve Policy & Version
        BountyPolicyEntity policy = resolvePolicyForCalculation(companyId, campaignId, request.getPolicyId());
        if (policy == null || policy.getStatus() != BountyPolicyStatus.ACTIVE) {
            return recordIneligibleCalculation(companyId, campaignId, request, policy, null,
                    CalculationOutcome.POLICY_NOT_ACTIVE, "No active bounty policy configured for campaign " + campaignId, authentication);
        }

        BountyPolicyVersionEntity version = resolveVersionForCalculation(policy, null);
        if (version == null) {
            return recordIneligibleCalculation(companyId, campaignId, request, policy, null,
                    CalculationOutcome.POLICY_NOT_ACTIVE, "No active policy version found for policy " + policy.getPolicyCode(), authentication);
        }

        // 4. Deterministic Reward Calculation
        RewardCalculationOutcome calc = computeRewardAmount(policy, version, request.getQualifyingMilestone(), request.getCompletedMilestones());

        if (calc.outcome() != CalculationOutcome.ELIGIBLE || calc.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return recordIneligibleCalculation(companyId, campaignId, request, policy, version,
                    calc.outcome(), calc.reason(), authentication);
        }

        // 5. Reserve bounty funds via Module 38 Reservation Engine
        String reservationRef = null;
        boolean reserved = false;
        CalculationOutcome finalOutcome = CalculationOutcome.ELIGIBLE;
        String finalReason = calc.reason();

        try {
            CreateBountyReservationRequest resReq = CreateBountyReservationRequest.builder()
                    .referralId(request.getReferralId())
                    .applicationId(request.getApplicationId())
                    .rewardObligationReference(request.getRewardObligationReference().trim())
                    .amount(calc.amount())
                    .currency(calc.currency())
                    .idempotencyKey(request.getIdempotencyKey())
                    .holdDurationDays(calc.holdDays() != null ? calc.holdDays() : 30)
                    .build();

            CampaignBountyReservationDto reservation = budgetReservationService.reserveBounty(companyId, campaignId, resReq, authentication);
            reservationRef = reservation.getReservationReference();
            reserved = true;
        } catch (Exception e) {
            log.warn("Failed to reserve bounty funds for obligation {}: {}", request.getRewardObligationReference(), e.getMessage());
            finalOutcome = CalculationOutcome.INSUFFICIENT_BUDGET;
            finalReason = "Bounty reservation failed: " + e.getMessage();
        }

        // 6. Record calculation
        String calcRef = "CALC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RewardCalculationRecordEntity record = RewardCalculationRecordEntity.builder()
                .calculationReference(calcRef)
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(request.getJobId() != null ? request.getJobId() : policy.getJobId())
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .candidateId(request.getCandidateId())
                .policy(policy)
                .policyVersion(version)
                .policyVersionNumber(version.getVersionNumber())
                .qualifyingMilestone(request.getQualifyingMilestone())
                .qualifyingTierCode(calc.tierCode())
                .calculatedRewardAmount(calc.amount())
                .currency(calc.currency())
                .eligibilityOutcome(finalOutcome)
                .calculationReason(finalReason)
                .rewardObligationReference(request.getRewardObligationReference().trim())
                .reservationReference(reservationRef)
                .isReserved(reserved)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        RewardCalculationRecordEntity saved = calculationRepository.save(record);

        logAudit(companyId, campaignId, policy.getId(), version.getVersionNumber(),
                reserved ? "REWARD_CALCULATED_RESERVED" : "REWARD_CALCULATED_UNRESERVED",
                authentication.getName(), request.getRewardObligationReference(), finalReason);

        EventType eventType = reserved ? EventType.REWARD_CALCULATION_COMPLETED : EventType.REWARD_CALCULATION_REJECTED;
        publishDomainEvent(eventType, companyId, campaignId, saved.getId(), "Reward calculation for " + request.getRewardObligationReference() + ": " + finalOutcome);

        return toCalculationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RewardCalculationResultDto> getCalculations(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        return calculationRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable)
                .map(this::toCalculationDto);
    }

    /* --------------------------------------------------------------------------
       CALCULATION ALGORITHM
       -------------------------------------------------------------------------- */
    private record RewardCalculationOutcome(
            CalculationOutcome outcome,
            BigDecimal amount,
            String currency,
            String tierCode,
            Integer holdDays,
            String reason
    ) {}

    private RewardCalculationOutcome computeRewardAmount(
            BountyPolicyEntity policy,
            BountyPolicyVersionEntity version,
            RewardMilestone milestone,
            List<RewardMilestone> completedMilestones) {

        if (policy == null || policy.getStatus() != BountyPolicyStatus.ACTIVE) {
            return new RewardCalculationOutcome(CalculationOutcome.POLICY_NOT_ACTIVE, BigDecimal.ZERO.setScale(2), "USD", null, null, "Policy is not active");
        }

        String currency = version != null ? version.getCurrency() : policy.getCurrency();

        if (policy.getBountyType() == BountyType.FIXED_AMOUNT) {
            BigDecimal amt = (version != null && version.getFixedBountyAmount() != null)
                    ? version.getFixedBountyAmount()
                    : (policy.getFixedBountyAmount() != null ? policy.getFixedBountyAmount() : BigDecimal.ZERO);
            amt = amt.setScale(2, RoundingMode.HALF_UP);
            return new RewardCalculationOutcome(CalculationOutcome.ELIGIBLE, amt, currency, null, 30, "Fixed bounty applied");
        }

        // TIERED_MILESTONE logic
        List<BountyTierDefinitionEntity> tiers = (version != null && !version.getTiers().isEmpty())
                ? version.getTiers()
                : policy.getTiers();

        if (tiers.isEmpty()) {
            return new RewardCalculationOutcome(CalculationOutcome.INELIGIBLE, BigDecimal.ZERO.setScale(2), currency, null, null, "No tiers defined in bounty policy");
        }

        BountyTierDefinitionEntity matchingTier = tiers.stream()
                .filter(t -> t.getRewardMilestone() == milestone)
                .findFirst()
                .orElse(null);

        if (matchingTier == null) {
            return new RewardCalculationOutcome(CalculationOutcome.INELIGIBLE, BigDecimal.ZERO.setScale(2), currency, null, null, "No tier matched milestone: " + milestone);
        }

        BigDecimal calculatedAmount = matchingTier.getRewardAmount();
        String tierCode = matchingTier.getTierCode();
        Integer holdDuration = matchingTier.getHoldDurationDays();

        // Apply accumulation rule
        TierAccumulationRule rule = version != null ? version.getAccumulationRule() : policy.getAccumulationRule();
        if (rule == TierAccumulationRule.CUMULATIVE && completedMilestones != null && !completedMilestones.isEmpty()) {
            BigDecimal cumulativeSum = tiers.stream()
                    .filter(t -> completedMilestones.contains(t.getRewardMilestone()) || t.getRewardMilestone() == milestone)
                    .map(BountyTierDefinitionEntity::getRewardAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            calculatedAmount = cumulativeSum;
        }

        // Apply max bounty cap
        BigDecimal maxCap = version != null ? version.getMaxBountyCap() : policy.getMaxBountyCap();
        if (maxCap != null && maxCap.compareTo(BigDecimal.ZERO) > 0 && calculatedAmount.compareTo(maxCap) > 0) {
            calculatedAmount = maxCap;
        }

        calculatedAmount = calculatedAmount.setScale(2, RoundingMode.HALF_UP);

        return new RewardCalculationOutcome(
                CalculationOutcome.ELIGIBLE,
                calculatedAmount,
                currency,
                tierCode,
                holdDuration,
                "Eligible for milestone " + milestone + " under " + rule
        );
    }

    private RewardCalculationResultDto recordIneligibleCalculation(
            Long companyId,
            Long campaignId,
            EvaluateRewardRequest request,
            BountyPolicyEntity policy,
            BountyPolicyVersionEntity version,
            CalculationOutcome outcome,
            String reason,
            Authentication authentication) {

        String calcRef = "CALC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RewardCalculationRecordEntity record = RewardCalculationRecordEntity.builder()
                .calculationReference(calcRef)
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(request.getJobId() != null ? request.getJobId() : (policy != null ? policy.getJobId() : null))
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .candidateId(request.getCandidateId())
                .policy(policy)
                .policyVersion(version)
                .policyVersionNumber(version != null ? version.getVersionNumber() : (policy != null ? policy.getCurrentVersionNumber() : 1))
                .qualifyingMilestone(request.getQualifyingMilestone())
                .qualifyingTierCode(null)
                .calculatedRewardAmount(BigDecimal.ZERO.setScale(2))
                .currency(policy != null ? policy.getCurrency() : DEFAULT_CURRENCY)
                .eligibilityOutcome(outcome)
                .calculationReason(reason)
                .rewardObligationReference(request.getRewardObligationReference().trim())
                .reservationReference(null)
                .isReserved(false)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        RewardCalculationRecordEntity saved = calculationRepository.save(record);
        logAudit(companyId, campaignId, policy != null ? policy.getId() : 0L, version != null ? version.getVersionNumber() : 0,
                "REWARD_CALCULATED_INELIGIBLE", authentication.getName(), request.getRewardObligationReference(), reason);

        publishDomainEvent(EventType.REWARD_CALCULATION_REJECTED, companyId, campaignId, saved.getId(), "Ineligible reward: " + outcome);
        return toCalculationDto(saved);
    }

    /* --------------------------------------------------------------------------
       HELPERS & RESOLVERS
       -------------------------------------------------------------------------- */
    private BountyPolicyEntity resolvePolicyForCalculation(Long companyId, Long campaignId, Long requestedPolicyId) {
        if (requestedPolicyId != null) {
            return policyRepository.findByIdAndCompanyIdAndCampaignId(requestedPolicyId, companyId, campaignId).orElse(null);
        }
        return policyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, BountyPolicyStatus.ACTIVE).orElse(null);
    }

    private BountyPolicyVersionEntity resolveVersionForCalculation(BountyPolicyEntity policy, Integer versionNumber) {
        if (policy == null) return null;
        if (versionNumber != null) {
            return versionRepository.findByPolicyIdAndVersionNumber(policy.getId(), versionNumber).orElse(null);
        }
        return versionRepository.findFirstByPolicyIdOrderByVersionNumberDesc(policy.getId()).orElse(null);
    }

    private BountyPolicyEntity getPolicyOrThrow(Long companyId, Long campaignId, Long policyId) {
        return policyRepository.findByIdAndCompanyIdAndCampaignId(policyId, companyId, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Bounty policy not found with ID " + policyId + " for campaign " + campaignId));
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required to manage bounty policies");
        }

        companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userEmail));

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Access denied: You do not belong to company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Insufficient privileges: Only Company Owners and Admins can manage bounty policies");
        }
    }

    private ReferralCampaignEntity validateCampaignBelongsToCompany(Long companyId, Long campaignId) {
        ReferralCampaignEntity campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with ID: " + campaignId));

        if (!campaign.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Campaign " + campaignId + " does not belong to company " + companyId);
        }
        return campaign;
    }

    private String resolveCurrency(String requested, String fallback) {
        String curr;
        if (requested != null && !requested.isBlank()) curr = requested.trim().toUpperCase();
        else if (fallback != null && !fallback.isBlank()) curr = fallback.trim().toUpperCase();
        else curr = DEFAULT_CURRENCY;
        currencyPrecisionService.validateSupportedCurrency(curr);
        return curr;
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .map(User::getId)
                .orElse(null);
    }

    private String serializeTiersSnapshot(List<BountyTierDefinitionEntity> tiers) {
        try {
            List<Map<String, Object>> list = new ArrayList<>();
            for (BountyTierDefinitionEntity tier : tiers) {
                Map<String, Object> map = new HashMap<>();
                map.put("tierCode", tier.getTierCode());
                map.put("tierName", tier.getTierName());
                map.put("rewardMilestone", tier.getRewardMilestone().name());
                map.put("rewardAmount", tier.getRewardAmount().toString());
                map.put("currency", tier.getCurrency());
                map.put("tierOrder", tier.getTierOrder());
                map.put("holdDurationDays", tier.getHoldDurationDays());
                list.add(map);
            }
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            log.warn("Could not serialize tiers snapshot: {}", e.getMessage());
            return "[]";
        }
    }

    private void logAudit(Long companyId, Long campaignId, Long policyId, Integer versionNumber,
                          String actionType, String performedBy, String rewardObligationRef, String details) {
        BountyPolicyAuditLogEntity logEntity = BountyPolicyAuditLogEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .policyId(policyId)
                .policyVersionNumber(versionNumber)
                .actionType(actionType)
                .performedBy(performedBy)
                .rewardObligationReference(rewardObligationRef)
                .detailsJson(details != null ? "{\"details\":\"" + details + "\"}" : null)
                .build();
        auditLogRepository.save(logEntity);
    }

    private void publishDomainEvent(EventType eventType, Long companyId, Long campaignId, Long aggregateId, String description) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("companyId", companyId);
            payload.put("campaignId", campaignId);
            payload.put("aggregateId", aggregateId);
            payload.put("description", description);
            payload.put("timestamp", LocalDateTime.now().toString());

            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("BountyPolicy")
                    .aggregateId(aggregateId)
                    .tenantId(String.valueOf(companyId))
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .build();

            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("Failed to publish domain event {}: {}", eventType, e.getMessage());
        }
    }

    /* --------------------------------------------------------------------------
       DTO MAPPERS
       -------------------------------------------------------------------------- */
    private BountyPolicyDto toPolicyDto(BountyPolicyEntity entity) {
        List<BountyTierDto> tierDtos = entity.getTiers().stream()
                .map(this::toTierDto)
                .collect(Collectors.toList());

        return BountyPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .name(entity.getName())
                .description(entity.getDescription())
                .bountyType(entity.getBountyType())
                .status(entity.getStatus())
                .currentVersionNumber(entity.getCurrentVersionNumber())
                .currency(entity.getCurrency())
                .fixedBountyAmount(entity.getFixedBountyAmount())
                .maxBountyCap(entity.getMaxBountyCap())
                .accumulationRule(entity.getAccumulationRule())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveTo(entity.getEffectiveTo())
                .createdByUserId(entity.getCreatedByUserId())
                .activatedByUserId(entity.getActivatedByUserId())
                .retiredAt(entity.getRetiredAt())
                .tiers(tierDtos)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private BountyTierDto toTierDto(BountyTierDefinitionEntity tier) {
        return BountyTierDto.builder()
                .id(tier.getId())
                .tierCode(tier.getTierCode())
                .tierName(tier.getTierName())
                .rewardMilestone(tier.getRewardMilestone())
                .rewardAmount(tier.getRewardAmount())
                .currency(tier.getCurrency())
                .tierOrder(tier.getTierOrder())
                .holdDurationDays(tier.getHoldDurationDays())
                .conditionsJson(tier.getConditionsJson())
                .build();
    }

    private BountyPolicyVersionDto toVersionDto(BountyPolicyVersionEntity version) {
        List<BountyTierDto> tierDtos = version.getTiers().stream()
                .map(this::toTierDto)
                .collect(Collectors.toList());

        return BountyPolicyVersionDto.builder()
                .id(version.getId())
                .policyId(version.getPolicy().getId())
                .policyCode(version.getPolicyCode())
                .versionNumber(version.getVersionNumber())
                .companyId(version.getCompanyId())
                .campaignId(version.getCampaignId())
                .jobId(version.getJobId())
                .bountyType(version.getBountyType())
                .status(version.getStatus())
                .currency(version.getCurrency())
                .fixedBountyAmount(version.getFixedBountyAmount())
                .maxBountyCap(version.getMaxBountyCap())
                .accumulationRule(version.getAccumulationRule())
                .effectiveFrom(version.getEffectiveFrom())
                .effectiveTo(version.getEffectiveTo())
                .publishedByUserId(version.getPublishedByUserId())
                .changeLog(version.getChangeLog())
                .tiersSnapshot(version.getTiersSnapshot())
                .tiers(tierDtos)
                .createdAt(version.getCreatedAt())
                .build();
    }

    private RewardCalculationResultDto toCalculationDto(RewardCalculationRecordEntity record) {
        return RewardCalculationResultDto.builder()
                .calculationReference(record.getCalculationReference())
                .companyId(record.getCompanyId())
                .campaignId(record.getCampaignId())
                .jobId(record.getJobId())
                .referralId(record.getReferralId())
                .applicationId(record.getApplicationId())
                .candidateId(record.getCandidateId())
                .policyId(record.getPolicy() != null ? record.getPolicy().getId() : null)
                .policyVersionId(record.getPolicyVersion() != null ? record.getPolicyVersion().getId() : null)
                .policyVersionNumber(record.getPolicyVersionNumber())
                .qualifyingMilestone(record.getQualifyingMilestone())
                .qualifyingTierCode(record.getQualifyingTierCode())
                .calculatedRewardAmount(record.getCalculatedRewardAmount())
                .currency(record.getCurrency())
                .eligibilityOutcome(record.getEligibilityOutcome())
                .calculationReason(record.getCalculationReason())
                .rewardObligationReference(record.getRewardObligationReference())
                .reservationReference(record.getReservationReference())
                .isReserved(record.getIsReserved())
                .idempotencyKey(record.getIdempotencyKey())
                .calculatedAt(record.getCalculatedAt())
                .build();
    }
}

