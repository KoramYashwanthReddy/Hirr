package com.hyrrapp.modules.referral.distribution.service.impl;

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
import com.hyrrapp.modules.referral.budget.dto.CampaignBountyReservationDto;
import com.hyrrapp.modules.referral.budget.dto.CreateBountyReservationRequest;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.distribution.dto.*;
import com.hyrrapp.modules.referral.distribution.entity.*;
import com.hyrrapp.modules.referral.distribution.enums.*;
import com.hyrrapp.modules.referral.distribution.repository.*;
import com.hyrrapp.modules.referral.distribution.service.PlatformCommissionDistributionService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.policy.entity.RewardCalculationRecordEntity;
import com.hyrrapp.modules.referral.policy.repository.RewardCalculationRecordRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformCommissionDistributionServiceImpl implements PlatformCommissionDistributionService {

    private final CommissionPolicyRepository policyRepository;
    private final CommissionPolicyVersionRepository versionRepository;
    private final RewardDistributionRecordRepository distributionRepository;
    private final DistributionAuditLogRepository auditLogRepository;
    private final RewardCalculationRecordRepository calculationRepository;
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
    public CommissionPolicyDto createPolicy(CreateCommissionPolicyRequest request, Authentication authentication) {
        validatePolicyScopeAccess(request.getScope(), request.getCompanyId(), authentication);
        Long userId = resolveUserId(authentication);

        if (request.getScope() == PolicyScope.PLATFORM_DEFAULT) {
            if (policyRepository.existsByScopeAndPolicyName(PolicyScope.PLATFORM_DEFAULT, request.getPolicyName().trim())) {
                throw new BadRequestException("A platform default policy with name '" + request.getPolicyName() + "' already exists");
            }
        } else if (request.getCompanyId() != null) {
            if (policyRepository.existsByCompanyIdAndPolicyName(request.getCompanyId(), request.getPolicyName().trim())) {
                throw new BadRequestException("A policy with name '" + request.getPolicyName() + "' already exists for this company");
            }
        }

        String policyCode = "COM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String curr = request.getCurrency() != null && !request.getCurrency().isBlank() ? request.getCurrency().trim().toUpperCase() : DEFAULT_CURRENCY;
        currencyPrecisionService.validateSupportedCurrency(curr);

        if (request.getFixedAmount() != null) currencyPrecisionService.validateInputPrecision(request.getFixedAmount(), curr);
        if (request.getMinFeeAmount() != null) currencyPrecisionService.validateInputPrecision(request.getMinFeeAmount(), curr);
        if (request.getMaxFeeAmount() != null) currencyPrecisionService.validateInputPrecision(request.getMaxFeeAmount(), curr);

        CommissionPolicyEntity policy = CommissionPolicyEntity.builder()
                .policyCode(policyCode)
                .policyName(request.getPolicyName().trim())
                .description(request.getDescription())
                .scope(request.getScope())
                .companyId(request.getCompanyId())
                .campaignId(request.getCampaignId())
                .policyType(request.getPolicyType())
                .feeCalculationType(request.getFeeCalculationType())
                .ratePercentage(request.getRatePercentage() != null ? request.getRatePercentage().setScale(4, RoundingMode.HALF_UP) : null)
                .fixedAmount(request.getFixedAmount() != null ? currencyPrecisionService.roundToCurrencyPrecision(request.getFixedAmount(), curr, RoundingMode.HALF_UP) : null)
                .minFeeAmount(request.getMinFeeAmount() != null ? currencyPrecisionService.roundToCurrencyPrecision(request.getMinFeeAmount(), curr, RoundingMode.HALF_UP) : null)
                .maxFeeAmount(request.getMaxFeeAmount() != null ? currencyPrecisionService.roundToCurrencyPrecision(request.getMaxFeeAmount(), curr, RoundingMode.HALF_UP) : null)
                .calculationBase(request.getCalculationBase() != null ? request.getCalculationBase() : "GROSS_BOUNTY")
                .feeBearingParty(request.getFeeBearingParty())
                .currency(curr)
                .status(CommissionPolicyStatus.DRAFT)
                .currentVersionNumber(1)
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveTo(request.getEffectiveTo())
                .createdByUserId(userId)
                .build();

        CommissionPolicyEntity saved = policyRepository.save(policy);

        logAudit(saved.getCompanyId(), saved.getCampaignId(), saved.getId(), null, "CREATE_POLICY", authentication.getName(), null, "Created policy draft: " + saved.getPolicyName());
        publishDomainEvent(EventType.COMMISSION_POLICY_CREATED, saved.getCompanyId(), saved.getCampaignId(), saved.getId(), "Commission policy draft created: " + saved.getPolicyName());

        return toPolicyDto(saved);
    }

    @Override
    @Transactional
    public CommissionPolicyDto updatePolicy(Long policyId, UpdateCommissionPolicyRequest request, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);

        if (policy.getStatus() == CommissionPolicyStatus.RETIRED) {
            throw new BadRequestException("Cannot modify retired policy " + policyId);
        }

        String curr = policy.getCurrency();
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            curr = request.getCurrency().trim().toUpperCase();
            currencyPrecisionService.validateSupportedCurrency(curr);
            policy.setCurrency(curr);
        }

        if (request.getPolicyName() != null && !request.getPolicyName().isBlank()) {
            policy.setPolicyName(request.getPolicyName().trim());
        }
        if (request.getDescription() != null) {
            policy.setDescription(request.getDescription());
        }
        if (request.getFeeCalculationType() != null) {
            policy.setFeeCalculationType(request.getFeeCalculationType());
        }
        if (request.getRatePercentage() != null) {
            policy.setRatePercentage(request.getRatePercentage().setScale(4, RoundingMode.HALF_UP));
        }
        if (request.getFixedAmount() != null) {
            currencyPrecisionService.validateInputPrecision(request.getFixedAmount(), curr);
            policy.setFixedAmount(currencyPrecisionService.roundToCurrencyPrecision(request.getFixedAmount(), curr, RoundingMode.HALF_UP));
        }
        if (request.getMinFeeAmount() != null) {
            currencyPrecisionService.validateInputPrecision(request.getMinFeeAmount(), curr);
            policy.setMinFeeAmount(currencyPrecisionService.roundToCurrencyPrecision(request.getMinFeeAmount(), curr, RoundingMode.HALF_UP));
        }
        if (request.getMaxFeeAmount() != null) {
            currencyPrecisionService.validateInputPrecision(request.getMaxFeeAmount(), curr);
            policy.setMaxFeeAmount(currencyPrecisionService.roundToCurrencyPrecision(request.getMaxFeeAmount(), curr, RoundingMode.HALF_UP));
        }
        if (request.getCalculationBase() != null) {
            policy.setCalculationBase(request.getCalculationBase());
        }
        if (request.getFeeBearingParty() != null) {
            policy.setFeeBearingParty(request.getFeeBearingParty());
        }
        if (request.getEffectiveFrom() != null) {
            policy.setEffectiveFrom(request.getEffectiveFrom());
        }
        if (request.getEffectiveTo() != null) {
            policy.setEffectiveTo(request.getEffectiveTo());
        }

        CommissionPolicyEntity updated = policyRepository.save(policy);

        logAudit(updated.getCompanyId(), updated.getCampaignId(), updated.getId(), null, "UPDATE_POLICY", authentication.getName(), null, "Updated policy: " + updated.getPolicyName());
        publishDomainEvent(EventType.COMMISSION_POLICY_MODIFIED, updated.getCompanyId(), updated.getCampaignId(), updated.getId(), "Commission policy modified: " + updated.getPolicyName());

        return toPolicyDto(updated);
    }

    @Override
    @Transactional
    public CommissionPolicyDto activatePolicy(Long policyId, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);
        Long userId = resolveUserId(authentication);

        if (policy.getStatus() == CommissionPolicyStatus.ACTIVE) {
            return toPolicyDto(policy);
        }

        // Retire any other active policy with identical scope, target, and policyType
        List<CommissionPolicyEntity> currentlyActive = findActivePoliciesMatchingScope(policy);
        for (CommissionPolicyEntity prevActive : currentlyActive) {
            if (!prevActive.getId().equals(policy.getId())) {
                prevActive.setStatus(CommissionPolicyStatus.RETIRED);
                prevActive.setRetiredAt(LocalDateTime.now());
                policyRepository.save(prevActive);
                logAudit(prevActive.getCompanyId(), prevActive.getCampaignId(), prevActive.getId(), null, "RETIRE_SUPERSEDED", authentication.getName(), null, "Superseded by " + policy.getPolicyCode());
                publishDomainEvent(EventType.COMMISSION_POLICY_RETIRED, prevActive.getCompanyId(), prevActive.getCampaignId(), prevActive.getId(), "Superseded by " + policy.getPolicyCode());
            }
        }

        // Snapshot immutable version
        CommissionPolicyVersionEntity version = CommissionPolicyVersionEntity.builder()
                .policy(policy)
                .policyCode(policy.getPolicyCode())
                .versionNumber(policy.getCurrentVersionNumber())
                .scope(policy.getScope())
                .companyId(policy.getCompanyId())
                .campaignId(policy.getCampaignId())
                .policyType(policy.getPolicyType())
                .feeCalculationType(policy.getFeeCalculationType())
                .ratePercentage(policy.getRatePercentage())
                .fixedAmount(policy.getFixedAmount())
                .minFeeAmount(policy.getMinFeeAmount())
                .maxFeeAmount(policy.getMaxFeeAmount())
                .calculationBase(policy.getCalculationBase())
                .feeBearingParty(policy.getFeeBearingParty())
                .currency(policy.getCurrency())
                .status(CommissionPolicyStatus.ACTIVE)
                .effectiveFrom(policy.getEffectiveFrom() != null ? policy.getEffectiveFrom() : LocalDateTime.now())
                .effectiveTo(policy.getEffectiveTo())
                .publishedByUserId(userId)
                .changeLog("Published version " + policy.getCurrentVersionNumber())
                .build();

        versionRepository.save(version);

        policy.setStatus(CommissionPolicyStatus.ACTIVE);
        policy.setActivatedByUserId(userId);
        if (policy.getEffectiveFrom() == null) {
            policy.setEffectiveFrom(LocalDateTime.now());
        }
        policy.setCurrentVersionNumber(policy.getCurrentVersionNumber() + 1);

        CommissionPolicyEntity activated = policyRepository.save(policy);

        logAudit(activated.getCompanyId(), activated.getCampaignId(), activated.getId(), null, "ACTIVATE_POLICY", authentication.getName(), null, "Activated policy: " + activated.getPolicyName());
        publishDomainEvent(EventType.COMMISSION_POLICY_ACTIVATED, activated.getCompanyId(), activated.getCampaignId(), activated.getId(), "Commission policy activated: " + activated.getPolicyName());

        return toPolicyDto(activated);
    }

    @Override
    @Transactional
    public CommissionPolicyDto retirePolicy(Long policyId, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);

        policy.setStatus(CommissionPolicyStatus.RETIRED);
        policy.setRetiredAt(LocalDateTime.now());
        CommissionPolicyEntity retired = policyRepository.save(policy);

        logAudit(retired.getCompanyId(), retired.getCampaignId(), retired.getId(), null, "RETIRE_POLICY", authentication.getName(), null, "Retired policy: " + retired.getPolicyName());
        publishDomainEvent(EventType.COMMISSION_POLICY_RETIRED, retired.getCompanyId(), retired.getCampaignId(), retired.getId(), "Commission policy retired: " + retired.getPolicyName());

        return toPolicyDto(retired);
    }

    @Override
    @Transactional(readOnly = true)
    public CommissionPolicyDto getPolicy(Long policyId, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);
        return toPolicyDto(policy);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CommissionPolicyDto> listPolicies(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        if (companyId != null) {
            validateCompanyAccess(companyId, authentication);
            if (campaignId != null) {
                return policyRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable).map(this::toPolicyDto);
            }
            return policyRepository.findByCompanyId(companyId, pageable).map(this::toPolicyDto);
        } else {
            // Platform-level access
            validatePlatformAdmin(authentication);
            return policyRepository.findByScope(PolicyScope.PLATFORM_DEFAULT, pageable).map(this::toPolicyDto);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommissionPolicyVersionDto> getPolicyVersions(Long policyId, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);
        return versionRepository.findByPolicyIdOrderByVersionNumberDesc(policyId).stream()
                .map(this::toVersionDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CommissionPolicyVersionDto getPolicyVersion(Long policyId, Integer versionNumber, Authentication authentication) {
        CommissionPolicyEntity policy = getPolicyOrThrow(policyId);
        validatePolicyScopeAccess(policy.getScope(), policy.getCompanyId(), authentication);
        CommissionPolicyVersionEntity version = versionRepository.findByPolicyIdAndVersionNumber(policyId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy version " + versionNumber + " not found for policy " + policyId));
        return toVersionDto(version);
    }

    @Override
    @Transactional(readOnly = true)
    public RewardDistributionResultDto previewDistribution(Long companyId, Long campaignId, DistributionPreviewRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        if (campaignId != null) validateCampaignBelongsToCompany(companyId, campaignId);

        String currency = request.getCurrency() != null && !request.getCurrency().isBlank() ? request.getCurrency().trim().toUpperCase() : DEFAULT_CURRENCY;
        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(request.getGrossBountyAmount(), currency);
        BigDecimal grossBounty = currencyPrecisionService.roundToCurrencyPrecision(request.getGrossBountyAmount(), currency, RoundingMode.HALF_UP);

        CommissionPolicyEntity commPolicy = resolveActivePolicy(companyId, campaignId, PolicyType.COMMISSION, request.getCommissionPolicyId());
        CommissionPolicyEntity feePolicy = resolveActivePolicy(companyId, campaignId, PolicyType.SERVICE_FEE, request.getServiceFeePolicyId());

        if (commPolicy != null && commPolicy.getCurrency() != null) {
            currencyPrecisionService.assertSameCurrency(commPolicy.getCurrency(), currency, "Commission policy calculation");
        }
        if (feePolicy != null && feePolicy.getCurrency() != null) {
            currencyPrecisionService.assertSameCurrency(feePolicy.getCurrency(), currency, "Service fee policy calculation");
        }

        DistributionBreakdown breakdown = calculateBreakdown(grossBounty, currency, commPolicy, null, feePolicy, null);

        return RewardDistributionResultDto.builder()
                .distributionReference("PREVIEW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .companyId(companyId)
                .campaignId(campaignId)
                .sourceCalculationId(request.getCalculationId())
                .commissionPolicyId(commPolicy != null ? commPolicy.getId() : null)
                .commissionPolicyVersion(commPolicy != null ? commPolicy.getCurrentVersionNumber() : null)
                .serviceFeePolicyId(feePolicy != null ? feePolicy.getId() : null)
                .serviceFeePolicyVersion(feePolicy != null ? feePolicy.getCurrentVersionNumber() : null)
                .currency(currency)
                .grossBountyAmount(grossBounty)
                .platformCommissionAmount(breakdown.commission())
                .serviceFeeAmount(breakdown.serviceFee())
                .netReferrerRewardAmount(breakdown.netReferrerReward())
                .companyTotalCost(breakdown.companyTotalCost())
                .commissionFeeBearingParty(breakdown.commissionParty())
                .serviceFeeBearingParty(breakdown.serviceFeeParty())
                .distributionStatus(DistributionStatus.CALCULATED)
                .breakdownExplanation(breakdown.explanation())
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public RewardDistributionResultDto calculateAndRecordDistribution(Long companyId, Long campaignId, CalculateDistributionRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        // 1. Idempotency Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<RewardDistributionRecordEntity> existing = distributionRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit for reward distribution key: {}", request.getIdempotencyKey());
                return toDistributionDto(existing.get());
            }
        }

        // 2. Duplicate Obligation Check
        Optional<RewardDistributionRecordEntity> existingObligation = distributionRepository.findByCompanyIdAndRewardObligationReference(
                companyId, request.getRewardObligationReference().trim());
        if (existingObligation.isPresent()) {
            log.warn("Duplicate reward obligation distribution reference {} for company {}", request.getRewardObligationReference(), companyId);
            return toDistributionDto(existingObligation.get());
        }

        // 3. Resolve Policies & Immutable Active Versions
        CommissionPolicyEntity commPolicy = resolveActivePolicy(companyId, campaignId, PolicyType.COMMISSION, null);
        CommissionPolicyVersionEntity commVersion = commPolicy != null ? resolveActiveVersion(commPolicy) : null;

        CommissionPolicyEntity feePolicy = resolveActivePolicy(companyId, campaignId, PolicyType.SERVICE_FEE, null);
        CommissionPolicyVersionEntity feeVersion = feePolicy != null ? resolveActiveVersion(feePolicy) : null;

        String currency = request.getCurrency() != null && !request.getCurrency().isBlank() ? request.getCurrency().trim().toUpperCase() : DEFAULT_CURRENCY;
        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(request.getGrossBountyAmount(), currency);
        BigDecimal grossBounty = currencyPrecisionService.roundToCurrencyPrecision(request.getGrossBountyAmount(), currency, RoundingMode.HALF_UP);

        if (commPolicy != null && commPolicy.getCurrency() != null) {
            currencyPrecisionService.assertSameCurrency(commPolicy.getCurrency(), currency, "Commission policy calculation");
        }
        if (feePolicy != null && feePolicy.getCurrency() != null) {
            currencyPrecisionService.assertSameCurrency(feePolicy.getCurrency(), currency, "Service fee policy calculation");
        }

        DistributionBreakdown breakdown = calculateBreakdown(grossBounty, currency, commPolicy, commVersion, feePolicy, feeVersion);

        // 4. Verify & Reserve Company Total Cost via Module 38
        String reservationRef = null;
        DistributionStatus status = DistributionStatus.CALCULATED;

        // Check if source calculation already exists with reservation
        RewardCalculationRecordEntity sourceCalc = null;
        if (request.getSourceCalculationId() != null) {
            sourceCalc = calculationRepository.findById(request.getSourceCalculationId()).orElse(null);
        }

        if (sourceCalc != null && sourceCalc.getReservationReference() != null) {
            reservationRef = sourceCalc.getReservationReference();
            status = DistributionStatus.RESERVED;
        } else {
            // Reserve company obligation
            try {
                CreateBountyReservationRequest resReq = CreateBountyReservationRequest.builder()
                        .referralId(request.getReferralId())
                        .applicationId(request.getApplicationId())
                        .rewardObligationReference(request.getRewardObligationReference().trim())
                        .amount(breakdown.companyTotalCost())
                        .currency(currency)
                        .idempotencyKey(request.getIdempotencyKey())
                        .holdDurationDays(30)
                        .build();

                CampaignBountyReservationDto reservation = budgetReservationService.reserveBounty(companyId, campaignId, resReq, authentication);
                reservationRef = reservation.getReservationReference();
                status = DistributionStatus.RESERVED;
            } catch (Exception ex) {
                log.warn("Failed to reserve total company obligation {} for distribution {}: {}",
                        breakdown.companyTotalCost(), request.getRewardObligationReference(), ex.getMessage());
                status = DistributionStatus.FAILED;
            }
        }

        // 5. Persist Immutable Distribution Record
        String distRef = "DIST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RewardDistributionRecordEntity record = RewardDistributionRecordEntity.builder()
                .distributionReference(distRef)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .rewardObligationReference(request.getRewardObligationReference().trim())
                .sourceCalculation(sourceCalc)
                .commissionPolicy(commPolicy)
                .commissionPolicyVersion(commVersion)
                .serviceFeePolicy(feePolicy)
                .serviceFeePolicyVersion(feeVersion)
                .currency(currency)
                .grossBountyAmount(grossBounty)
                .platformCommissionAmount(breakdown.commission())
                .serviceFeeAmount(breakdown.serviceFee())
                .netReferrerRewardAmount(breakdown.netReferrerReward())
                .companyTotalCost(breakdown.companyTotalCost())
                .commissionFeeBearingParty(breakdown.commissionParty())
                .serviceFeeBearingParty(breakdown.serviceFeeParty())
                .distributionStatus(status)
                .reservationReference(reservationRef)
                .idempotencyKey(request.getIdempotencyKey())
                .breakdownExplanation(breakdown.explanation())
                .build();

        RewardDistributionRecordEntity saved = distributionRepository.save(record);

        logAudit(companyId, campaignId, commPolicy != null ? commPolicy.getId() : null, saved.getId(),
                "RECORD_DISTRIBUTION", authentication.getName(), request.getRewardObligationReference(), breakdown.explanation());

        EventType eventType = status == DistributionStatus.RESERVED ? EventType.REWARD_DISTRIBUTION_CALCULATED : EventType.REWARD_DISTRIBUTION_REJECTED;
        publishDomainEvent(eventType, companyId, campaignId, saved.getId(), "Reward distribution evaluated for " + request.getRewardObligationReference() + ": " + status);

        return toDistributionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RewardDistributionResultDto> getDistributions(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        if (campaignId != null) {
            validateCampaignBelongsToCompany(companyId, campaignId);
            return distributionRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable).map(this::toDistributionDto);
        }
        return distributionRepository.findByCompanyId(companyId, pageable).map(this::toDistributionDto);
    }

    @Override
    @Transactional(readOnly = true)
    public RewardDistributionResultDto getDistributionByReference(Long companyId, String distributionReference, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        RewardDistributionRecordEntity record = distributionRepository.findByDistributionReference(distributionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reward distribution not found for reference " + distributionReference));

        if (!record.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Distribution reference does not belong to company " + companyId);
        }
        return toDistributionDto(record);
    }

    /* --------------------------------------------------------------------------
       CALCULATION BREAKDOWN ENGINE
       -------------------------------------------------------------------------- */
    private record DistributionBreakdown(
            BigDecimal commission,
            BigDecimal serviceFee,
            BigDecimal netReferrerReward,
            BigDecimal companyTotalCost,
            FeeBearingParty commissionParty,
            FeeBearingParty serviceFeeParty,
            String explanation
    ) {}

    private DistributionBreakdown calculateBreakdown(
            BigDecimal grossBounty,
            String currency,
            CommissionPolicyEntity commPolicy,
            CommissionPolicyVersionEntity commVersion,
            CommissionPolicyEntity feePolicy,
            CommissionPolicyVersionEntity feeVersion) {

        int scale = currencyPrecisionService.getPrecision(currency);
        BigDecimal commission = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        FeeBearingParty commParty = FeeBearingParty.DEDUCTED_FROM_GROSS;

        if (commVersion != null) {
            commission = calculateFeeAmount(grossBounty, currency, commVersion.getFeeCalculationType(),
                    commVersion.getRatePercentage(), commVersion.getFixedAmount(), commVersion.getMinFeeAmount(), commVersion.getMaxFeeAmount());
            commParty = commVersion.getFeeBearingParty();
        } else if (commPolicy != null) {
            commission = calculateFeeAmount(grossBounty, currency, commPolicy.getFeeCalculationType(),
                    commPolicy.getRatePercentage(), commPolicy.getFixedAmount(), commPolicy.getMinFeeAmount(), commPolicy.getMaxFeeAmount());
            commParty = commPolicy.getFeeBearingParty();
        }

        BigDecimal serviceFee = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        FeeBearingParty feeParty = FeeBearingParty.DEDUCTED_FROM_GROSS;

        if (feeVersion != null) {
            serviceFee = calculateFeeAmount(grossBounty, currency, feeVersion.getFeeCalculationType(),
                    feeVersion.getRatePercentage(), feeVersion.getFixedAmount(), feeVersion.getMinFeeAmount(), feeVersion.getMaxFeeAmount());
            feeParty = feeVersion.getFeeBearingParty();
        } else if (feePolicy != null) {
            serviceFee = calculateFeeAmount(grossBounty, currency, feePolicy.getFeeCalculationType(),
                    feePolicy.getRatePercentage(), feePolicy.getFixedAmount(), feePolicy.getMinFeeAmount(), feePolicy.getMaxFeeAmount());
            feeParty = feePolicy.getFeeBearingParty();
        }

        // Reconcile Net Referrer Reward and Company Total Cost
        BigDecimal netReferrer = grossBounty;
        BigDecimal companyCost = grossBounty;

        // Commission treatment
        if (commParty == FeeBearingParty.DEDUCTED_FROM_GROSS) {
            netReferrer = netReferrer.subtract(commission);
        } else if (commParty == FeeBearingParty.COMPANY_ADDITIONAL) {
            companyCost = companyCost.add(commission);
        }

        // Service fee treatment
        if (feeParty == FeeBearingParty.DEDUCTED_FROM_GROSS) {
            netReferrer = netReferrer.subtract(serviceFee);
        } else if (feeParty == FeeBearingParty.COMPANY_ADDITIONAL) {
            companyCost = companyCost.add(serviceFee);
        } else if (feeParty == FeeBearingParty.PLATFORM_ABSORBED) {
            // Platform absorbs service fee from its commission revenue; referrer and company are unaffected
            log.debug("Service fee {} absorbed by platform commission {}", serviceFee, commission);
        }

        if (netReferrer.compareTo(BigDecimal.ZERO) < 0) {
            netReferrer = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        }

        String explanation = String.format("Gross: %s; Comm: %s (%s); Fee: %s (%s); Net Referrer: %s; Company Cost: %s",
                grossBounty, commission, commParty, serviceFee, feeParty, netReferrer, companyCost);

        return new DistributionBreakdown(commission, serviceFee, netReferrer, companyCost, commParty, feeParty, explanation);
    }

    private BigDecimal calculateFeeAmount(
            BigDecimal baseAmount,
            String currency,
            FeeCalculationType type,
            BigDecimal ratePercentage,
            BigDecimal fixedAmount,
            BigDecimal minFee,
            BigDecimal maxFee) {

        int scale = currencyPrecisionService.getPrecision(currency);
        BigDecimal fee = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);

        if (type == FeeCalculationType.PERCENTAGE && ratePercentage != null) {
            fee = baseAmount.multiply(ratePercentage).divide(BigDecimal.valueOf(100), scale, RoundingMode.HALF_UP);
        } else if (type == FeeCalculationType.FIXED_AMOUNT && fixedAmount != null) {
            fee = currencyPrecisionService.roundToCurrencyPrecision(fixedAmount, currency, RoundingMode.HALF_UP);
        } else if (type == FeeCalculationType.COMBINED) {
            BigDecimal pctPart = ratePercentage != null
                    ? baseAmount.multiply(ratePercentage).divide(BigDecimal.valueOf(100), scale, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
            BigDecimal fixPart = fixedAmount != null ? currencyPrecisionService.roundToCurrencyPrecision(fixedAmount, currency, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
            fee = pctPart.add(fixPart);
        }

        if (minFee != null && fee.compareTo(minFee) < 0) {
            fee = currencyPrecisionService.roundToCurrencyPrecision(minFee, currency, RoundingMode.HALF_UP);
        }
        if (maxFee != null && fee.compareTo(maxFee) > 0) {
            fee = currencyPrecisionService.roundToCurrencyPrecision(maxFee, currency, RoundingMode.HALF_UP);
        }

        return currencyPrecisionService.roundToCurrencyPrecision(fee, currency, RoundingMode.HALF_UP);
    }

    /* --------------------------------------------------------------------------
       POLICY RESOLUTION (DETERMINISTIC PRECEDENCE)
       -------------------------------------------------------------------------- */
    private CommissionPolicyEntity resolveActivePolicy(Long companyId, Long campaignId, PolicyType policyType, Long requestedPolicyId) {
        if (requestedPolicyId != null) {
            return policyRepository.findById(requestedPolicyId).orElse(null);
        }

        // 1. Campaign-level override
        if (campaignId != null) {
            Optional<CommissionPolicyEntity> campaignOverride = policyRepository
                    .findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                            companyId, campaignId, policyType, CommissionPolicyStatus.ACTIVE);
            if (campaignOverride.isPresent()) return campaignOverride.get();
        }

        // 2. Company-level override
        if (companyId != null) {
            Optional<CommissionPolicyEntity> companyOverride = policyRepository
                    .findFirstByCompanyIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                            companyId, policyType, CommissionPolicyStatus.ACTIVE);
            if (companyOverride.isPresent()) return companyOverride.get();
        }

        // 3. Platform-level default
        return policyRepository.findFirstByScopeAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                PolicyScope.PLATFORM_DEFAULT, policyType, CommissionPolicyStatus.ACTIVE).orElse(null);
    }

    private CommissionPolicyVersionEntity resolveActiveVersion(CommissionPolicyEntity policy) {
        if (policy == null) return null;
        return versionRepository.findFirstByPolicyIdOrderByVersionNumberDesc(policy.getId()).orElse(null);
    }

    private List<CommissionPolicyEntity> findActivePoliciesMatchingScope(CommissionPolicyEntity p) {
        if (p.getScope() == PolicyScope.CAMPAIGN_OVERRIDE && p.getCompanyId() != null && p.getCampaignId() != null) {
            return policyRepository.findByCompanyIdAndCampaignIdAndPolicyTypeAndStatus(p.getCompanyId(), p.getCampaignId(), p.getPolicyType(), CommissionPolicyStatus.ACTIVE);
        } else if (p.getScope() == PolicyScope.COMPANY_OVERRIDE && p.getCompanyId() != null) {
            return policyRepository.findByCompanyIdAndPolicyTypeAndStatus(p.getCompanyId(), p.getPolicyType(), CommissionPolicyStatus.ACTIVE);
        } else {
            return policyRepository.findByScopeAndPolicyTypeAndStatus(PolicyScope.PLATFORM_DEFAULT, p.getPolicyType(), CommissionPolicyStatus.ACTIVE);
        }
    }

    /* --------------------------------------------------------------------------
       SECURITY & AUTHORIZATION HELPERS
       -------------------------------------------------------------------------- */
    private CommissionPolicyEntity getPolicyOrThrow(Long policyId) {
        return policyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Commission policy not found with ID: " + policyId));
    }

    private void validatePolicyScopeAccess(PolicyScope scope, Long companyId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required to manage financial policies");
        }

        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userEmail));

        if (scope == PolicyScope.PLATFORM_DEFAULT) {
            if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
                throw new AccessDeniedException("Access denied: Only Super Admins and Admins can configure platform default commission policies");
            }
        } else if (companyId != null) {
            validateCompanyAccess(companyId, authentication);
        } else {
            throw new BadRequestException("Company ID is required for company or campaign scoped policies");
        }
    }

    private void validatePlatformAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required");
        }
        User user = userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + authentication.getName()));

        if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Platform admin privileges required");
        }
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required");
        }

        companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        User user = userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + authentication.getName()));

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Access denied: You do not belong to company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Insufficient privileges: Only Company Owners and Admins can manage financial distribution policies");
        }
    }

    private void validateCampaignBelongsToCompany(Long companyId, Long campaignId) {
        ReferralCampaignEntity campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with ID: " + campaignId));

        if (!campaign.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Campaign " + campaignId + " does not belong to company " + companyId);
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .map(User::getId)
                .orElse(null);
    }

    private void logAudit(Long companyId, Long campaignId, Long policyId, Long distributionId,
                          String actionType, String performedBy, String rewardObligationRef, String details) {
        DistributionAuditLogEntity logEntity = DistributionAuditLogEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .policyId(policyId)
                .distributionId(distributionId)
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
            if (companyId != null) payload.put("companyId", companyId);
            if (campaignId != null) payload.put("campaignId", campaignId);
            payload.put("aggregateId", aggregateId);
            payload.put("description", description);
            payload.put("timestamp", LocalDateTime.now().toString());

            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("RewardDistribution")
                    .aggregateId(aggregateId)
                    .tenantId(companyId != null ? String.valueOf(companyId) : "PLATFORM")
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .build();

            eventPublisher.publish(event);
        } catch (Exception ex) {
            log.warn("Failed to publish domain event {}: {}", eventType, ex.getMessage());
        }
    }

    /* --------------------------------------------------------------------------
       DTO MAPPERS
       -------------------------------------------------------------------------- */
    private CommissionPolicyDto toPolicyDto(CommissionPolicyEntity p) {
        return CommissionPolicyDto.builder()
                .id(p.getId())
                .policyCode(p.getPolicyCode())
                .policyName(p.getPolicyName())
                .description(p.getDescription())
                .scope(p.getScope())
                .companyId(p.getCompanyId())
                .campaignId(p.getCampaignId())
                .policyType(p.getPolicyType())
                .feeCalculationType(p.getFeeCalculationType())
                .ratePercentage(p.getRatePercentage())
                .fixedAmount(p.getFixedAmount())
                .minFeeAmount(p.getMinFeeAmount())
                .maxFeeAmount(p.getMaxFeeAmount())
                .calculationBase(p.getCalculationBase())
                .feeBearingParty(p.getFeeBearingParty())
                .currency(p.getCurrency())
                .status(p.getStatus())
                .currentVersionNumber(p.getCurrentVersionNumber())
                .effectiveFrom(p.getEffectiveFrom())
                .effectiveTo(p.getEffectiveTo())
                .createdByUserId(p.getCreatedByUserId())
                .activatedByUserId(p.getActivatedByUserId())
                .retiredAt(p.getRetiredAt())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private CommissionPolicyVersionDto toVersionDto(CommissionPolicyVersionEntity v) {
        return CommissionPolicyVersionDto.builder()
                .id(v.getId())
                .policyId(v.getPolicy().getId())
                .policyCode(v.getPolicyCode())
                .versionNumber(v.getVersionNumber())
                .scope(v.getScope())
                .companyId(v.getCompanyId())
                .campaignId(v.getCampaignId())
                .policyType(v.getPolicyType())
                .feeCalculationType(v.getFeeCalculationType())
                .ratePercentage(v.getRatePercentage())
                .fixedAmount(v.getFixedAmount())
                .minFeeAmount(v.getMinFeeAmount())
                .maxFeeAmount(v.getMaxFeeAmount())
                .calculationBase(v.getCalculationBase())
                .feeBearingParty(v.getFeeBearingParty())
                .currency(v.getCurrency())
                .status(v.getStatus())
                .effectiveFrom(v.getEffectiveFrom())
                .effectiveTo(v.getEffectiveTo())
                .publishedByUserId(v.getPublishedByUserId())
                .changeLog(v.getChangeLog())
                .createdAt(v.getCreatedAt())
                .build();
    }

    private RewardDistributionResultDto toDistributionDto(RewardDistributionRecordEntity r) {
        return RewardDistributionResultDto.builder()
                .distributionReference(r.getDistributionReference())
                .companyId(r.getCompanyId())
                .campaignId(r.getCampaignId())
                .referralId(r.getReferralId())
                .applicationId(r.getApplicationId())
                .rewardObligationReference(r.getRewardObligationReference())
                .sourceCalculationId(r.getSourceCalculation() != null ? r.getSourceCalculation().getId() : null)
                .commissionPolicyId(r.getCommissionPolicy() != null ? r.getCommissionPolicy().getId() : null)
                .commissionPolicyVersion(r.getCommissionPolicyVersion() != null ? r.getCommissionPolicyVersion().getVersionNumber() : null)
                .serviceFeePolicyId(r.getServiceFeePolicy() != null ? r.getServiceFeePolicy().getId() : null)
                .serviceFeePolicyVersion(r.getServiceFeePolicyVersion() != null ? r.getServiceFeePolicyVersion().getVersionNumber() : null)
                .currency(r.getCurrency())
                .grossBountyAmount(r.getGrossBountyAmount())
                .platformCommissionAmount(r.getPlatformCommissionAmount())
                .serviceFeeAmount(r.getServiceFeeAmount())
                .netReferrerRewardAmount(r.getNetReferrerRewardAmount())
                .companyTotalCost(r.getCompanyTotalCost())
                .commissionFeeBearingParty(r.getCommissionFeeBearingParty())
                .serviceFeeBearingParty(r.getServiceFeeBearingParty())
                .distributionStatus(r.getDistributionStatus())
                .reservationReference(r.getReservationReference())
                .idempotencyKey(r.getIdempotencyKey())
                .breakdownExplanation(r.getBreakdownExplanation())
                .calculatedAt(r.getCalculatedAt())
                .build();
    }
}

