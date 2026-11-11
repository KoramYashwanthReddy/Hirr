package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRedemptionPricingPolicyEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRewardPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.model.CreditAccountOwnerRef;
import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import com.hyrrapp.modules.referral.credits.model.HirrCreditsQuantity;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRedemptionPricingPolicyRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRewardPolicyRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditsDomainRuleService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditsDomainRuleServiceImpl implements HirrCreditsDomainRuleService {

    private final HirrCreditRewardPolicyRepository rewardPolicyRepository;
    private final HirrCreditRedemptionPricingPolicyRepository pricingPolicyRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional(readOnly = true)
    public HirrCreditsDomainOverviewDto getCreditsDomainOverview() {
        Map<String, String> concepts = new LinkedHashMap<>();
        for (HirrCreditConceptCategory cat : HirrCreditConceptCategory.values()) {
            concepts.put(cat.name(), cat.getDefinition());
        }

        return HirrCreditsDomainOverviewDto.builder()
                .moduleName("Module 56 — Referral Reward Domain Transformation & Unified Hirr Credits Business Rules")
                .moduleNumber(56)
                .generatedAt(LocalDateTime.now())
                .monetaryEquivalenceForbidden(true)
                .cashWithdrawalsForbidden(true)
                .crossAccountTransfersForbiddenByDefault(true)
                .companyMonetaryAccountingPreserved(true)
                .conceptDefinitions(concepts)
                .supportedAccountTypes(Arrays.stream(HirrCreditAccountType.values()).map(Enum::name).toList())
                .supportedTransactionTypes(Arrays.stream(HirrCreditTransactionType.values()).map(Enum::name).toList())
                .supportedLifecycleStates(Arrays.stream(CreditRewardLifecycleState.values()).map(Enum::name).toList())
                .featureRedemptionContracts(getFeatureRedemptionContracts())
                .unresolvedBusinessDecisions(List.of(
                        "DECISION-01: Historical READY_FOR_PAYOUT records require an explicit admin-approved conversion policy in Module 59 before any transition to Hirr Credits; no automatic 1:1 currency-to-credit conversion is permitted.",
                        "DECISION-02: Post-redemption reward reversals apply an account recovery restriction rather than forcing negative credit balances unless explicit policy (allowNegativeBalanceOnReversal=true) is authorized.",
                        "DECISION-03: Feature credit prices are externalized in hirr_credit_redemption_pricing_policies and honor the policy version active at reservation time by default."
                ))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureRedemptionContractSpec> getFeatureRedemptionContracts() {
        return List.of(
                FeatureRedemptionContractSpec.builder()
                        .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                        .featureCode("CANDIDATE_PRO_MONTHLY")
                        .featureName("Candidate Pro Subscription (Monthly)")
                        .allowedAccountTypes(List.of(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT))
                        .defaultCreditsRequired(new BigDecimal("500.00"))
                        .entitlementOrQuotaActivated("SubscriptionEntitlementEntity (CANDIDATE_PRO)")
                        .authoritativeActivationService("SubscriptionActivationService / EntitlementProvisioningService")
                        .authorizationRequirements(List.of("Authenticated Individual Account Owner", "BillingOwnershipGuard"))
                        .idempotencyKeyStrategy("REDEMPTION:SUB:{ownerUserId}:{planCode}:{periodStart}")
                        .successConfirmationContract("SubscriptionActivationResult.activated == true && provisionedEntitlements.size() > 0")
                        .failureRecoveryProcess("Release credit reservation immediately on transactional rollback or emit FAILED_RECOVERY_REQUIRED for async reconciliation")
                        .refundOrCompensatingPolicy("Compensating REDEMPTION_REFUND only if subscription provisioning fails prior to entitlement usage")
                        .retainedAuditFields(List.of("redemptionReference", "pricingPolicyVersion", "subscriptionId", "creditsConsumed", "actorUserId"))
                        .build(),
                FeatureRedemptionContractSpec.builder()
                        .featureType(RedeemableFeatureType.COMPANY_SUBSCRIPTION_PLAN)
                        .featureCode("COMPANY_PRO_MONTHLY")
                        .featureName("Company Pro Subscription (Monthly)")
                        .allowedAccountTypes(List.of(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT))
                        .defaultCreditsRequired(new BigDecimal("2500.00"))
                        .entitlementOrQuotaActivated("SubscriptionEntitlementEntity (COMPANY_PRO)")
                        .authoritativeActivationService("SubscriptionActivationService / EntitlementProvisioningService")
                        .authorizationRequirements(List.of("COMPANY_OWNER or COMPANY_ADMIN of target companyId"))
                        .idempotencyKeyStrategy("REDEMPTION:COMP_SUB:{companyId}:{planCode}:{periodStart}")
                        .successConfirmationContract("SubscriptionActivationResult.activated == true")
                        .failureRecoveryProcess("Release reserved company credits on activation failure")
                        .refundOrCompensatingPolicy("Compensating REDEMPTION_REFUND only on unactivated provisioning failure")
                        .retainedAuditFields(List.of("redemptionReference", "companyId", "pricingPolicyVersion", "subscriptionId", "creditsConsumed"))
                        .build(),
                FeatureRedemptionContractSpec.builder()
                        .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                        .featureCode("RESUME_PARSING_PACK_10")
                        .featureName("Resume Intelligence Parsing Pack (+10 Parses)")
                        .allowedAccountTypes(List.of(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT))
                        .defaultCreditsRequired(new BigDecimal("100.00"))
                        .entitlementOrQuotaActivated("ResumeParsingQuotaLedgerEntity (+10 allocatedQuota)")
                        .authoritativeActivationService("ResumeParsingQuotaService")
                        .authorizationRequirements(List.of("Authenticated Individual Account Owner"))
                        .idempotencyKeyStrategy("REDEMPTION:RESUME_PARSE:{ownerUserId}:{idempotencyKey}")
                        .successConfirmationContract("ResumeParsingQuotaLedgerEntity allocatedQuota incremented & ParsingQuotaAuditAction recorded")
                        .failureRecoveryProcess("Atomic PostgreSQL rollback or reservation release if quota ledger update fails")
                        .refundOrCompensatingPolicy("Non-refundable once parsing quota units are consumed; unused pack refundable only on system error")
                        .retainedAuditFields(List.of("redemptionReference", "ledgerId", "quotaUnitsGranted", "creditsConsumed"))
                        .build(),
                FeatureRedemptionContractSpec.builder()
                        .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                        .featureCode("AI_RESUME_INSIGHTS_UNLOCK")
                        .featureName("AI Resume Insights & Profile Enrichment Pass")
                        .allowedAccountTypes(List.of(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT))
                        .defaultCreditsRequired(new BigDecimal("150.00"))
                        .entitlementOrQuotaActivated("EntitlementOverrideEntity (AI_RESUME_INSIGHTS)")
                        .authoritativeActivationService("WorkspaceUsageService / EntitlementProvisioningService")
                        .authorizationRequirements(List.of("Authenticated Individual Account Owner"))
                        .idempotencyKeyStrategy("REDEMPTION:ENRICHMENT:{ownerUserId}:{idempotencyKey}")
                        .successConfirmationContract("EntitlementOverrideEntity active for AI_RESUME_INSIGHTS")
                        .failureRecoveryProcess("Release credit reservation if override persistence fails")
                        .refundOrCompensatingPolicy("Compensating REDEMPTION_REFUND only if enrichment pipeline fails to execute")
                        .retainedAuditFields(List.of("redemptionReference", "featureCode", "effectiveFrom", "effectiveTo", "creditsConsumed"))
                        .build(),
                FeatureRedemptionContractSpec.builder()
                        .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                        .featureCode("FEATURED_JOB_PROMOTION_14D")
                        .featureName("Featured Job Listing Promotion (14 Days)")
                        .allowedAccountTypes(List.of(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT))
                        .defaultCreditsRequired(new BigDecimal("400.00"))
                        .entitlementOrQuotaActivated("JobPromotion (status=ACTIVE/SCHEDULED, tier=FEATURED) & JobPosting.isFeatured=true")
                        .authoritativeActivationService("JobPromotionService")
                        .authorizationRequirements(List.of("COMPANY_OWNER, COMPANY_ADMIN, or authorized RECRUITER of owning companyId"))
                        .idempotencyKeyStrategy("REDEMPTION:JOB_PROMO:{companyId}:{jobId}:{idempotencyKey}")
                        .successConfirmationContract("JobPromotionResponse returned with ACTIVE or SCHEDULED status")
                        .failureRecoveryProcess("Release credit reservation if JobPromotionService rejects job state (e.g. JOB_NOT_PUBLICLY_ACTIVE)")
                        .refundOrCompensatingPolicy("No automatic refund if job is manually closed after promotion impressions begin")
                        .retainedAuditFields(List.of("redemptionReference", "companyId", "jobId", "promotionId", "creditsConsumed"))
                        .build()
        );
    }

    @Override
    @Transactional
    public CreditRewardPolicyDto createOrVersionRewardPolicy(
            CreateCreditRewardPolicyRequest request,
            Authentication authentication) {

        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertCanManageCompanyCreditsPolicy(principal, request.getCompanyId());

        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "CRED-REW-POL-" + request.getCompanyId() + "-" + request.getPolicyCode().trim().toUpperCase() + "-" + System.currentTimeMillis();

        Optional<HirrCreditRewardPolicyEntity> existingByIdem = rewardPolicyRepository.findByIdempotencyKey(idemKey);
        if (existingByIdem.isPresent()) {
            return toRewardPolicyDto(existingByIdem.get());
        }

        HirrCreditsQuantity baseQty = HirrCreditsQuantity.of(request.getBaseCreditQuantity());
        HirrCreditsQuantity microQty = request.getInterviewMicroCreditQuantity() != null
                ? HirrCreditsQuantity.of(request.getInterviewMicroCreditQuantity())
                : HirrCreditsQuantity.ZERO;
        HirrCreditsQuantity hiringQty = request.getHiringCreditQuantity() != null
                ? HirrCreditsQuantity.of(request.getHiringCreditQuantity())
                : baseQty;

        if (!baseQty.isPositive() && !microQty.isPositive() && !hiringQty.isPositive()) {
            throw new ReferralDomainException("ERR_CREDIT_POLICY_ZERO_REWARD",
                    "Credit reward policy must specify a positive credit quantity for base, interview micro-reward, or hiring reward");
        }

        BigDecimal maxCap = null;
        if (request.getMaxCreditCap() != null) {
            HirrCreditsQuantity capQty = HirrCreditsQuantity.ofPositive(request.getMaxCreditCap());
            if (!capQty.isGreaterThanOrEqual(baseQty)) {
                throw new ReferralDomainException("ERR_CREDIT_CAP_BELOW_BASE",
                        "Maximum credit cap (" + capQty.getCredits() + ") cannot be less than base credit quantity (" + baseQty.getCredits() + ")");
            }
            maxCap = capQty.getCredits();
        }

        int retentionDays = request.getRetentionDays() != null ? request.getRetentionDays() : 90;
        if (retentionDays < 0 || retentionDays > 730) {
            throw new ReferralDomainException("ERR_INVALID_RETENTION_DAYS",
                    "Retention days must be between 0 and 730 days");
        }

        int expirationDays = request.getExpirationDays() != null ? request.getExpirationDays() : 365;
        if (expirationDays <= 0 || expirationDays > 3650) {
            throw new ReferralDomainException("ERR_INVALID_EXPIRATION_DAYS",
                    "Credit expiration days must be between 1 and 3650 days");
        }

        LocalDateTime effectiveFrom = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();
        if (request.getEffectiveTo() != null && !request.getEffectiveTo().isAfter(effectiveFrom)) {
            throw new ReferralDomainException("ERR_INVALID_POLICY_EFFECTIVE_WINDOW",
                    "Policy effectiveTo must be strictly after effectiveFrom");
        }

        String normalizedCode = request.getPolicyCode().trim().toUpperCase();
        Optional<HirrCreditRewardPolicyEntity> latestOpt = rewardPolicyRepository
                .findFirstByCompanyIdAndPolicyCodeOrderByPolicyVersionDesc(request.getCompanyId(), normalizedCode);

        int nextVersion = latestOpt.map(p -> p.getPolicyVersion() + 1).orElse(1);
        boolean activateNow = Boolean.TRUE.equals(request.getActivateImmediately());

        if (activateNow && latestOpt.isPresent() && latestOpt.get().getStatus() == CreditPolicyStatus.ACTIVE) {
            HirrCreditRewardPolicyEntity prev = latestOpt.get();
            prev.setStatus(CreditPolicyStatus.SUPERSEDED);
            prev.setUpdatedByUserId(principal.getId());
            rewardPolicyRepository.save(prev);
        }

        HirrCreditRewardPolicyEntity entity = HirrCreditRewardPolicyEntity.builder()
                .policyReference("CRP-" + request.getCompanyId() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .companyId(request.getCompanyId())
                .campaignId(request.getCampaignId())
                .jobId(request.getJobId())
                .policyCode(normalizedCode)
                .policyName(request.getPolicyName().trim())
                .policyVersion(nextVersion)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .rewardStructureType(request.getRewardStructureType() != null
                        ? request.getRewardStructureType()
                        : CreditRewardStructureType.FIXED_CREDITS)
                .targetAccountType(request.getTargetAccountType() != null
                        ? request.getTargetAccountType()
                        : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .baseCreditQuantity(baseQty.getCredits())
                .interviewMicroCreditQuantity(microQty.getCredits())
                .hiringCreditQuantity(hiringQty.getCredits())
                .maxCreditCap(maxCap)
                .targetMilestone(request.getTargetMilestone() != null ? request.getTargetMilestone() : RewardMilestone.CANDIDATE_HIRED)
                .retentionDays(retentionDays)
                .expirationPolicyType(request.getExpirationPolicyType() != null
                        ? request.getExpirationPolicyType()
                        : CreditExpirationPolicyType.DAYS_FROM_AVAILABILITY)
                .expirationDays(expirationDays)
                .allowNegativeBalanceOnReversal(Boolean.TRUE.equals(request.getAllowNegativeBalanceOnReversal()))
                .status(activateNow ? CreditPolicyStatus.ACTIVE : CreditPolicyStatus.DRAFT)
                .effectiveFrom(effectiveFrom)
                .effectiveTo(request.getEffectiveTo())
                .conditionsJson(request.getConditionsJson())
                .idempotencyKey(idemKey)
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        HirrCreditRewardPolicyEntity saved = rewardPolicyRepository.save(entity);
        recordAudit("HIRR_CREDIT_REWARD_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "CREATE_REWARD_POLICY_V" + saved.getPolicyVersion(), null, saved.getStatus().name(),
                "Created Hirr Credits reward policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion());

        return toRewardPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditRewardPolicyDto activateRewardPolicy(Long policyId, Authentication authentication) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRewardPolicyEntity policy = rewardPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit reward policy not found: " + policyId));

        assertCanManageCompanyCreditsPolicy(principal, policy.getCompanyId());

        String previousStatus = policy.getStatus().name();
        List<HirrCreditRewardPolicyEntity> activeList = rewardPolicyRepository
                .findByCompanyIdAndStatusOrderByPolicyVersionDesc(policy.getCompanyId(), CreditPolicyStatus.ACTIVE);
        for (HirrCreditRewardPolicyEntity active : activeList) {
            if (active.getPolicyCode().equalsIgnoreCase(policy.getPolicyCode()) && !active.getId().equals(policy.getId())) {
                active.setStatus(CreditPolicyStatus.SUPERSEDED);
                active.setUpdatedByUserId(principal.getId());
                rewardPolicyRepository.save(active);
            }
        }

        policy.setStatus(CreditPolicyStatus.ACTIVE);
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditRewardPolicyEntity saved = rewardPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_REWARD_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "ACTIVATE_REWARD_POLICY", previousStatus, CreditPolicyStatus.ACTIVE.name(),
                "Activated Hirr Credits reward policy " + saved.getPolicyReference());

        return toRewardPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditRewardPolicyDto> listCompanyRewardPolicies(Long companyId, Authentication authentication) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertCanViewCompanyCreditsPolicy(principal, companyId);
        return rewardPolicyRepository.findByCompanyIdAndStatusOrderByPolicyVersionDesc(companyId, CreditPolicyStatus.ACTIVE)
                .stream()
                .map(this::toRewardPolicyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto createOrVersionPricingPolicy(
            CreateCreditPricingPolicyRequest request,
            Authentication authentication) {

        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertPlatformAdmin(principal, "Only platform administrators (ADMIN / SUPER_ADMIN) can create or version feature credit pricing policies");

        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "CRED-PRICE-POL-" + request.getPolicyCode().trim().toUpperCase() + "-" + System.currentTimeMillis();

        Optional<HirrCreditRedemptionPricingPolicyEntity> existingByIdem = pricingPolicyRepository.findByIdempotencyKey(idemKey);
        if (existingByIdem.isPresent()) {
            return toPricingPolicyDto(existingByIdem.get());
        }

        HirrCreditsQuantity creditsRequired = HirrCreditsQuantity.ofPositive(request.getCreditsRequired());
        HirrCreditAccountType allowedAccountType = request.getAllowedAccountType() != null
                ? request.getAllowedAccountType()
                : request.getFeatureType().getDefaultAllowedAccountType();

        if (!allowedAccountType.canOwnBalance()) {
            throw new ReferralDomainException("ERR_INVALID_PRICING_ACCOUNT_TYPE",
                    "Feature redemption pricing policy must target INDIVIDUAL_CREDIT_ACCOUNT or COMPANY_CREDIT_ACCOUNT");
        }

        int entitlementQty = request.getEntitlementQuantity() != null ? request.getEntitlementQuantity() : 1;
        if (entitlementQty <= 0) {
            throw new ReferralDomainException("ERR_INVALID_ENTITLEMENT_QUANTITY",
                    "Entitlement quantity must be strictly positive");
        }

        int ttlMinutes = request.getReservationTtlMinutes() != null ? request.getReservationTtlMinutes() : 30;
        if (ttlMinutes <= 0 || ttlMinutes > 1440) {
            throw new ReferralDomainException("ERR_INVALID_RESERVATION_TTL",
                    "Reservation TTL must be between 1 and 1440 minutes");
        }

        String normalizedCode = request.getPolicyCode().trim().toUpperCase();
        Optional<HirrCreditRedemptionPricingPolicyEntity> latestOpt =
                pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc(normalizedCode);

        int nextVersion = latestOpt.map(p -> p.getPolicyVersion() + 1).orElse(1);
        boolean activateNow = Boolean.TRUE.equals(request.getActivateImmediately());

        if (activateNow && latestOpt.isPresent() && latestOpt.get().getStatus() == CreditPolicyStatus.ACTIVE) {
            HirrCreditRedemptionPricingPolicyEntity prev = latestOpt.get();
            prev.setStatus(CreditPolicyStatus.SUPERSEDED);
            prev.setUpdatedByUserId(principal.getId());
            pricingPolicyRepository.save(prev);
        }

        HirrCreditRedemptionPricingPolicyEntity entity = HirrCreditRedemptionPricingPolicyEntity.builder()
                .pricingReference("CPP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .policyCode(normalizedCode)
                .policyVersion(nextVersion)
                .featureType(request.getFeatureType())
                .featureCode(request.getFeatureCode().trim().toUpperCase())
                .featureName(request.getFeatureName().trim())
                .allowedAccountType(allowedAccountType)
                .applicablePlanCode(request.getApplicablePlanCode())
                .creditsRequired(creditsRequired.getCredits())
                .entitlementQuantity(entitlementQty)
                .entitlementDurationDays(request.getEntitlementDurationDays())
                .maxRedemptionsPerPeriod(request.getMaxRedemptionsPerPeriod())
                .requiresReservation(request.getRequiresReservation() != null ? request.getRequiresReservation() : true)
                .reservationTtlMinutes(ttlMinutes)
                .honorReservedPriceVersion(request.getHonorReservedPriceVersion() != null ? request.getHonorReservedPriceVersion() : true)
                .status(activateNow ? CreditPolicyStatus.ACTIVE : CreditPolicyStatus.DRAFT)
                .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now())
                .effectiveTo(request.getEffectiveTo())
                .activationConditionsJson(request.getActivationConditionsJson())
                .idempotencyKey(idemKey)
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(entity);
        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), null, principal,
                "CREATE_PRICING_POLICY_V" + saved.getPolicyVersion(), null, saved.getStatus().name(),
                "Created Hirr Credits redemption pricing policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto activatePricingPolicy(Long pricingPolicyId, Authentication authentication) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertPlatformAdmin(principal, "Only platform administrators can activate feature credit pricing policies");

        HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(pricingPolicyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing policy not found: " + pricingPolicyId));

        String prevStatus = policy.getStatus().name();
        List<HirrCreditRedemptionPricingPolicyEntity> currentActive =
                pricingPolicyRepository.findByStatusOrderByFeatureCodeAscPolicyVersionDesc(CreditPolicyStatus.ACTIVE);
        for (HirrCreditRedemptionPricingPolicyEntity active : currentActive) {
            if (active.getPolicyCode().equalsIgnoreCase(policy.getPolicyCode()) && !active.getId().equals(policy.getId())) {
                active.setStatus(CreditPolicyStatus.SUPERSEDED);
                active.setUpdatedByUserId(principal.getId());
                pricingPolicyRepository.save(active);
            }
        }

        policy.setStatus(CreditPolicyStatus.ACTIVE);
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), null, principal,
                "ACTIVATE_PRICING_POLICY", prevStatus, CreditPolicyStatus.ACTIVE.name(),
                "Activated Hirr Credits pricing policy " + saved.getPricingReference());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditRedemptionPricingPolicyDto> listActivePricingPolicies() {
        return pricingPolicyRepository.findByStatusOrderByFeatureCodeAscPolicyVersionDesc(CreditPolicyStatus.ACTIVE)
                .stream()
                .map(this::toPricingPolicyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CreditRewardEligibilityDecisionDto evaluateRewardEligibility(
            EvaluateCreditRewardEligibilityRequest request,
            Authentication authentication) {

        requireAuthenticatedPrincipal(authentication);
        List<String> violations = new ArrayList<>();
        LocalDateTime evalTime = request.getEvaluationTimestamp() != null ? request.getEvaluationTimestamp() : LocalDateTime.now();

        // 1. Anti-self-referral guard
        if (request.getReferrerUserId() != null && request.getReferrerUserId().equals(request.getCandidateUserId())) {
            violations.add("ERR_SELF_REFERRAL_DISALLOWED: Referrer cannot earn Hirr Credits for referring themselves.");
        }

        // 2. Campaign active check
        if (Boolean.FALSE.equals(request.getCampaignActive())) {
            violations.add("ERR_CAMPAIGN_INACTIVE: Parent referral campaign is not active.");
        }

        // 3. Duplicate recruitment event / repeated approval prevention
        if (Boolean.TRUE.equals(request.getDuplicateEventDetected())) {
            violations.add("ERR_DUPLICATE_RECRUITMENT_EVENT: Duplicate recruitment event detected for sourceEventId=" + request.getSourceEventId());
        }
        if (Boolean.TRUE.equals(request.getAlreadyApprovedForMilestone())) {
            violations.add("ERR_REPEATED_REWARD_APPROVAL: Referral submission has already been approved for milestone " + request.getAchievedMilestone());
        }

        // 4. Resolve reward policy if reference provided or by company/campaign
        HirrCreditRewardPolicyEntity policy = null;
        if (request.getPolicyReference() != null && !request.getPolicyReference().isBlank()) {
            policy = rewardPolicyRepository.findByPolicyReference(request.getPolicyReference().trim()).orElse(null);
            if (policy == null) {
                violations.add("ERR_REWARD_POLICY_NOT_FOUND: Credit reward policy not found for reference " + request.getPolicyReference());
            }
        } else {
            List<HirrCreditRewardPolicyEntity> campaignPolicies = rewardPolicyRepository
                    .findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(
                            request.getCompanyId(), request.getCampaignId(), CreditPolicyStatus.ACTIVE);
            if (!campaignPolicies.isEmpty()) {
                policy = campaignPolicies.getFirst();
            }
        }

        if (policy != null) {
            if (!policy.getCompanyId().equals(request.getCompanyId())) {
                violations.add("ERR_TENANT_POLICY_MISMATCH: Reward policy belongs to a different company tenant.");
            }
            if (policy.getStatus() != CreditPolicyStatus.ACTIVE) {
                violations.add("ERR_REWARD_POLICY_INACTIVE: Reward policy is in status " + policy.getStatus());
            }
            if (policy.getEffectiveTo() != null && evalTime.isAfter(policy.getEffectiveTo())) {
                violations.add("ERR_REWARD_POLICY_EXPIRED: Reward policy expired at " + policy.getEffectiveTo());
            }
        }

        // 5. Fraud confirmed vs fraud investigation pending
        if (Boolean.TRUE.equals(request.getFraudConfirmed())) {
            violations.add("ERR_FRAUD_CONFIRMED_DISQUALIFIED: Confirmed fraud invalidates referral credit reward.");
            return CreditRewardEligibilityDecisionDto.builder()
                    .eligible(false)
                    .recommendedState(CreditRewardLifecycleState.CANCELLED)
                    .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                    .beneficiaryAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                    .beneficiaryUserId(request.getReferrerUserId())
                    .companyId(request.getCompanyId())
                    .approvedCreditQuantity(BigDecimal.ZERO.setScale(2))
                    .boundPolicyVersion(policy != null ? policy.getPolicyVersion() : 1)
                    .decisionCode("FRAUD_DISQUALIFIED")
                    .rationale("Confirmed fraud disqualifies referral credit reward permanently.")
                    .ruleViolations(violations)
                    .build();
        }

        if (!violations.isEmpty()) {
            return CreditRewardEligibilityDecisionDto.builder()
                    .eligible(false)
                    .recommendedState(CreditRewardLifecycleState.CANCELLED)
                    .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                    .beneficiaryAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                    .beneficiaryUserId(request.getReferrerUserId())
                    .companyId(request.getCompanyId())
                    .approvedCreditQuantity(BigDecimal.ZERO.setScale(2))
                    .boundPolicyVersion(policy != null ? policy.getPolicyVersion() : 1)
                    .decisionCode("INELIGIBLE")
                    .rationale("Referral credit eligibility failed domain validation.")
                    .ruleViolations(violations)
                    .build();
        }

        // Determine credit quantity from policy or validated request
        RewardMilestone milestone = request.getAchievedMilestone() != null
                ? request.getAchievedMilestone()
                : (policy != null ? policy.getTargetMilestone() : RewardMilestone.CANDIDATE_HIRED);

        BigDecimal rawCredits;
        if (policy != null) {
            if (milestone == RewardMilestone.INTERVIEW_COMPLETED) {
                rawCredits = policy.getInterviewMicroCreditQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? policy.getInterviewMicroCreditQuantity()
                        : policy.getBaseCreditQuantity();
            } else {
                rawCredits = policy.getHiringCreditQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? policy.getHiringCreditQuantity()
                        : policy.getBaseCreditQuantity();
            }
            if (policy.getMaxCreditCap() != null && rawCredits.compareTo(policy.getMaxCreditCap()) > 0) {
                rawCredits = policy.getMaxCreditCap();
            }
        } else {
            rawCredits = request.getRequestedCreditQuantity() != null ? request.getRequestedCreditQuantity() : BigDecimal.ZERO;
        }

        HirrCreditsQuantity validatedQty = HirrCreditsQuantity.ofPositive(rawCredits);

        // If fraud investigation is open, suspend the pending reward rather than approving/releasing it
        if (Boolean.TRUE.equals(request.getFraudInvestigationOpen())) {
            return CreditRewardEligibilityDecisionDto.builder()
                    .eligible(true)
                    .recommendedState(CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW)
                    .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                    .beneficiaryAccountType(policy != null ? policy.getTargetAccountType() : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                    .beneficiaryUserId(request.getReferrerUserId())
                    .companyId(request.getCompanyId())
                    .approvedCreditQuantity(validatedQty.getCredits())
                    .boundPolicyVersion(policy != null ? policy.getPolicyVersion() : 1)
                    .decisionCode("SUSPENDED_FOR_FRAUD_INVESTIGATION")
                    .rationale("Reward is eligible on milestone merits but suspended pending active fraud investigation.")
                    .ruleViolations(List.of())
                    .build();
        }

        boolean retentionMet = Boolean.TRUE.equals(request.getRetentionSatisfied())
                || (policy != null && policy.getRetentionDays() == 0)
                || milestone == RewardMilestone.INTERVIEW_COMPLETED
                || milestone == RewardMilestone.RETENTION_PROBATION_COMPLETED;

        CreditRewardLifecycleState nextState = retentionMet
                ? CreditRewardLifecycleState.AVAILABLE
                : CreditRewardLifecycleState.PENDING;

        int expDays = policy != null ? policy.getExpirationDays() : 365;
        LocalDateTime projectedExpiry = retentionMet ? evalTime.plusDays(expDays) : null;

        return CreditRewardEligibilityDecisionDto.builder()
                .eligible(true)
                .recommendedState(nextState)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .beneficiaryAccountType(policy != null ? policy.getTargetAccountType() : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .beneficiaryUserId(request.getReferrerUserId())
                .companyId(request.getCompanyId())
                .approvedCreditQuantity(validatedQty.getCredits())
                .boundPolicyVersion(policy != null ? policy.getPolicyVersion() : 1)
                .projectedExpirationAt(projectedExpiry)
                .decisionCode(retentionMet ? "ELIGIBLE_CREDITS_AVAILABLE" : "ELIGIBLE_PENDING_RETENTION")
                .rationale(retentionMet
                        ? "Milestone and retention conditions satisfied; Hirr Credits ready for availability."
                        : "Milestone satisfied; Hirr Credits placed in PENDING state until retention maturation.")
                .ruleViolations(List.of())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CreditTransactionValidationResultDto validateCreditTransaction(
            ValidateCreditTransactionRequest request,
            Authentication authentication) {

        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        List<String> violations = new ArrayList<>();
        String primaryErrorCode = null;

        // 1. Guard against monetary currency conflation
        try {
            HirrCreditsQuantity.assertUnitIsNotCurrencyCode(request.getUnitLabel());
        } catch (ReferralDomainException ex) {
            violations.add(ex.getErrorCode() + ": " + ex.getMessage());
            primaryErrorCode = ex.getErrorCode();
        }

        // 2. Validate account ownership invariants
        try {
            CreditAccountOwnerRef.of(request.getAccountType(), request.getOwnerUserId(), request.getCompanyId());
        } catch (ReferralDomainException ex) {
            violations.add(ex.getErrorCode() + ": " + ex.getMessage());
            if (primaryErrorCode == null) primaryErrorCode = ex.getErrorCode();
        }

        // 3. Validate administrative adjustment authorization
        if (request.getTransactionType().isRequiresAdminAuthorization() && !isPlatformAdmin(principal)) {
            violations.add("ERR_UNAUTHORIZED_CREDIT_ADJUSTMENT: Administrative credit adjustments and corrections require ADMIN or SUPER_ADMIN role.");
            if (primaryErrorCode == null) primaryErrorCode = "ERR_UNAUTHORIZED_CREDIT_ADJUSTMENT";
        }

        // 4. Validate duplicate idempotency key prevention
        if (Boolean.TRUE.equals(request.getDuplicateIdempotencyKeyDetected())) {
            violations.add("ERR_DUPLICATE_CREDIT_TRANSACTION: Duplicate transaction request detected for idempotencyKey=" + request.getIdempotencyKey());
            if (primaryErrorCode == null) primaryErrorCode = "ERR_DUPLICATE_CREDIT_TRANSACTION";
        }

        // 5. Validate frozen account restriction for debit/reservation/consumption
        if (Boolean.TRUE.equals(request.getAccountFrozenForFraud())
                && request.getTransactionType().isDecreasesAvailableOrReservedBalance()
                && request.getTransactionType() != HirrCreditTransactionType.REWARD_REVERSAL) {
            violations.add("ERR_CREDIT_ACCOUNT_FROZEN: Credit account is frozen due to fraud enforcement and cannot reserve or consume credits.");
            if (primaryErrorCode == null) primaryErrorCode = "ERR_CREDIT_ACCOUNT_FROZEN";
        }

        // 6. Validate credit quantity precision and bounds
        BigDecimal normalizedQty = BigDecimal.ZERO.setScale(2);
        try {
            HirrCreditsQuantity qty = HirrCreditsQuantity.ofPositive(request.getCreditQuantity());
            normalizedQty = qty.getCredits();
        } catch (ReferralDomainException ex) {
            violations.add(ex.getErrorCode() + ": " + ex.getMessage());
            if (primaryErrorCode == null) primaryErrorCode = ex.getErrorCode();
        }

        // 7. Validate balance sufficiency & negative balance prohibition
        BigDecimal currentAvailable = request.getCurrentAvailableCredits() != null
                ? request.getCurrentAvailableCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);
        BigDecimal projectedAvailable = currentAvailable;

        if (request.getTransactionType() == HirrCreditTransactionType.REFERRAL_CREDIT_AWARD
                || request.getTransactionType() == HirrCreditTransactionType.PROMOTIONAL_CREDIT_AWARD
                || request.getTransactionType() == HirrCreditTransactionType.RESERVATION_RELEASE
                || request.getTransactionType() == HirrCreditTransactionType.REDEMPTION_REFUND) {
            projectedAvailable = currentAvailable.add(normalizedQty);
        } else if (request.getTransactionType() == HirrCreditTransactionType.CREDIT_RESERVATION
                || request.getTransactionType() == HirrCreditTransactionType.CREDIT_EXPIRATION
                || request.getTransactionType() == HirrCreditTransactionType.REWARD_REVERSAL) {
            projectedAvailable = currentAvailable.subtract(normalizedQty);
            boolean allowNegative = Boolean.TRUE.equals(request.getAllowNegativeBalancePolicy())
                    && request.getTransactionType() == HirrCreditTransactionType.REWARD_REVERSAL;
            if (projectedAvailable.compareTo(BigDecimal.ZERO) < 0 && !allowNegative) {
                violations.add("ERR_NEGATIVE_CREDIT_BALANCE_FORBIDDEN: Operation would result in negative available credit balance (" + projectedAvailable + ").");
                if (primaryErrorCode == null) primaryErrorCode = "ERR_NEGATIVE_CREDIT_BALANCE_FORBIDDEN";
            }
        }

        // 8. Validate lifecycle state transition if provided
        CreditRewardLifecycleState targetState = request.getTargetLifecycleState();
        if (request.getCurrentLifecycleState() != null && targetState != null) {
            if (!request.getCurrentLifecycleState().canTransitionTo(targetState)) {
                violations.add("ERR_INVALID_CREDIT_STATE_TRANSITION: Invalid transition from "
                        + request.getCurrentLifecycleState() + " to " + targetState);
                if (primaryErrorCode == null) primaryErrorCode = "ERR_INVALID_CREDIT_STATE_TRANSITION";
            }
        }

        return CreditTransactionValidationResultDto.builder()
                .valid(violations.isEmpty())
                .transactionType(request.getTransactionType())
                .accountType(request.getAccountType())
                .normalizedCreditQuantity(normalizedQty)
                .projectedAvailableCredits(projectedAvailable)
                .validatedTargetState(targetState)
                .errorCode(primaryErrorCode)
                .violations(violations)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CreditRedemptionEvaluationDto evaluateRedemptionRules(
            EvaluateCreditRedemptionRequest request,
            Authentication authentication) {

        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        List<String> violations = new ArrayList<>();

        // 1. Validate account ownership server-side against authenticated principal
        CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.of(
                request.getAccountType(), request.getOwnerUserId(), request.getCompanyId()
        );
        if (ownerRef.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(ownerRef.getOwnerUserId()) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied: Cannot redeem credits from another user's individual credit account");
            }
        } else if (ownerRef.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            assertCanManageCompanyCreditsPolicy(principal, ownerRef.getCompanyId());
        }

        // 2. Duplicate redemption prevention
        if (Boolean.TRUE.equals(request.getDuplicateRedemptionRequest())) {
            violations.add("ERR_DUPLICATE_REDEMPTION_REQUEST: Duplicate redemption request detected for idempotencyKey=" + request.getIdempotencyKey());
            return buildRejectedRedemption(request, violations, "DUPLICATE_REDEMPTION_REJECTED", null);
        }

        // 3. Fraud freeze check
        if (Boolean.TRUE.equals(request.getAccountFrozenForFraud())) {
            violations.add("ERR_CREDIT_ACCOUNT_FROZEN: Credit account is frozen under fraud enforcement; redemptions are blocked.");
            return buildRejectedRedemption(request, violations, "ACCOUNT_FROZEN_FOR_FRAUD", null);
        }

        // 4. Resolve pricing policy (honoring reservedPolicyVersion when specified)
        HirrCreditRedemptionPricingPolicyEntity pricingPolicy = null;
        if (request.getPricingPolicyCode() != null && !request.getPricingPolicyCode().isBlank()) {
            String normalizedPolicyCode = request.getPricingPolicyCode().trim().toUpperCase();
            if (request.getReservedPolicyVersion() != null) {
                Optional<HirrCreditRedemptionPricingPolicyEntity> reservedVerOpt =
                        pricingPolicyRepository.findByPolicyCodeAndPolicyVersion(normalizedPolicyCode, request.getReservedPolicyVersion());
                if (reservedVerOpt.isPresent() && Boolean.TRUE.equals(reservedVerOpt.get().getHonorReservedPriceVersion())) {
                    pricingPolicy = reservedVerOpt.get();
                }
            }
            if (pricingPolicy == null) {
                pricingPolicy = pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc(normalizedPolicyCode)
                        .filter(p -> p.getStatus() == CreditPolicyStatus.ACTIVE)
                        .orElse(null);
            }
        } else {
            pricingPolicy = pricingPolicyRepository
                    .findFirstByFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPolicyVersionDesc(
                            request.getFeatureType(),
                            request.getFeatureCode().trim().toUpperCase(),
                            request.getAccountType(),
                            CreditPolicyStatus.ACTIVE
                    ).orElse(null);
        }

        // Fallback to canonical contract spec if no custom DB row is seeded yet, or reject if feature/account incompatible
        BigDecimal creditsRequired;
        int appliedVersion = 1;
        int entitlementQty = 1;

        if (pricingPolicy != null) {
            if (!ownerRef.getAccountType().canRedeemTarget(pricingPolicy.getAllowedAccountType())) {
                violations.add("ERR_ACCOUNT_TYPE_NOT_ELIGIBLE_FOR_FEATURE: " + ownerRef.getAccountType()
                        + " cannot redeem feature requiring " + pricingPolicy.getAllowedAccountType());
                return buildRejectedRedemption(request, violations, "INCOMPATIBLE_ACCOUNT_TYPE", pricingPolicy);
            }
            creditsRequired = pricingPolicy.getCreditsRequired();
            appliedVersion = pricingPolicy.getPolicyVersion();
            entitlementQty = pricingPolicy.getEntitlementQuantity();
        } else {
            Optional<FeatureRedemptionContractSpec> specOpt = getFeatureRedemptionContracts().stream()
                    .filter(s -> s.getFeatureType() == request.getFeatureType()
                            && s.getFeatureCode().equalsIgnoreCase(request.getFeatureCode().trim()))
                    .findFirst();
            if (specOpt.isEmpty()) {
                violations.add("ERR_UNSUPPORTED_REDEMPTION_POLICY: No active credit pricing policy or contract found for feature "
                        + request.getFeatureCode());
                return buildRejectedRedemption(request, violations, "UNSUPPORTED_REDEMPTION_POLICY", null);
            }
            FeatureRedemptionContractSpec spec = specOpt.get();
            if (!spec.getAllowedAccountTypes().contains(ownerRef.getAccountType())) {
                violations.add("ERR_ACCOUNT_TYPE_NOT_ELIGIBLE_FOR_FEATURE: " + ownerRef.getAccountType()
                        + " cannot redeem feature " + spec.getFeatureCode());
                return buildRejectedRedemption(request, violations, "INCOMPATIBLE_ACCOUNT_TYPE", null);
            }
            creditsRequired = spec.getDefaultCreditsRequired();
        }

        // 5. Target feature entitlement eligibility check
        if (Boolean.FALSE.equals(request.getTargetFeatureEligible())) {
            violations.add("ERR_FEATURE_ENTITLEMENT_INELIGIBLE: Target feature service rejected eligibility (e.g. job not active or subscription state invalid).");
            return buildRejectedRedemption(request, violations, "FEATURE_ENTITLEMENT_INELIGIBLE", pricingPolicy);
        }

        // 6. Available credits check
        BigDecimal available = request.getAvailableCredits() != null
                ? request.getAvailableCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);
        if (available.compareTo(creditsRequired) < 0) {
            violations.add("ERR_INSUFFICIENT_AVAILABLE_CREDITS: Available credits (" + available
                    + ") are less than required credits (" + creditsRequired + ").");
            return buildRejectedRedemption(request, violations, "INSUFFICIENT_AVAILABLE_CREDITS", pricingPolicy);
        }

        // 7. Handle activation failure recovery semantics (Section 9)
        if (Boolean.TRUE.equals(request.getSimulatedActivationFailure())) {
            return CreditRedemptionEvaluationDto.builder()
                    .approved(false)
                    .reservationState(CreditReservationState.RELEASED)
                    .featureType(request.getFeatureType())
                    .featureCode(request.getFeatureCode().trim().toUpperCase())
                    .accountType(request.getAccountType())
                    .creditsRequired(creditsRequired)
                    .remainingAvailableCredits(available)
                    .appliedPolicyVersion(appliedVersion)
                    .entitlementQuantityGranted(0)
                    .authoritativeActivationService(resolveActivationServiceName(request.getFeatureType()))
                    .recoveryActionRequired("RELEASE_RESERVED_CREDITS_AND_ABORT_ACTIVATION")
                    .decisionCode("ACTIVATION_FAILED_RESERVATION_RELEASED")
                    .message("Target feature activation failed; reserved credits released back to available balance without permanent charge.")
                    .violations(List.of("ERR_FEATURE_ACTIVATION_FAILED: Downstream feature activation failed; credit reservation released."))
                    .build();
        }

        return CreditRedemptionEvaluationDto.builder()
                .approved(true)
                .reservationState(CreditReservationState.CONSUMED)
                .featureType(request.getFeatureType())
                .featureCode(request.getFeatureCode().trim().toUpperCase())
                .accountType(request.getAccountType())
                .creditsRequired(creditsRequired)
                .remainingAvailableCredits(available.subtract(creditsRequired))
                .appliedPolicyVersion(appliedVersion)
                .entitlementQuantityGranted(entitlementQty)
                .authoritativeActivationService(resolveActivationServiceName(request.getFeatureType()))
                .recoveryActionRequired("NONE")
                .decisionCode("REDEMPTION_APPROVED")
                .message("Credit redemption validated and approved under policy v" + appliedVersion)
                .violations(List.of())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CreditReversalDecisionDto evaluateReversalAndCompensation(
            EvaluateCreditReversalRequest request,
            Authentication authentication) {

        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);

        if (request.getReversalReason() == CreditReversalReasonType.ADMINISTRATIVE_CORRECTION
                && !isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Administrative credit corrections require ADMIN or SUPER_ADMIN authorization");
        }

        HirrCreditsQuantity originalQty = HirrCreditsQuantity.ofPositive(request.getOriginalCreditQuantity());
        BigDecimal available = request.getCurrentAvailableCredits() != null
                ? request.getCurrentAvailableCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);
        BigDecimal redeemed = request.getAlreadyRedeemedCredits() != null
                ? request.getAlreadyRedeemedCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);
        BigDecimal expired = request.getAlreadyExpiredCredits() != null
                ? request.getAlreadyExpiredCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);

        // 1. Repeated reversal event idempotency
        if (Boolean.TRUE.equals(request.getDuplicateReversalEvent())
                || request.getCurrentRewardState() == CreditRewardLifecycleState.REVERSED
                || request.getCurrentRewardState() == CreditRewardLifecycleState.CANCELLED) {
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED)
                    .nextRewardState(request.getCurrentRewardState())
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(BigDecimal.ZERO.setScale(2))
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(available)
                    .accountRecoveryRestrictionApplied(false)
                    .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .companyMonetaryEscrowReversalRequired(false)
                    .rationale("Idempotent replay: reward has already been cancelled or reversed.")
                    .build();
        }

        // 2. Fraud investigation pending -> suspend reward
        if (request.getReversalReason() == CreditReversalReasonType.FRAUD_INVESTIGATION_PENDING) {
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.SUSPEND_PENDING_INVESTIGATION)
                    .nextRewardState(CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW)
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(BigDecimal.ZERO.setScale(2))
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(available)
                    .accountRecoveryRestrictionApplied(true)
                    .accountFrozenForFraud(true)
                    .companyMonetaryEscrowReversalRequired(false)
                    .rationale("Reward and credit redemption suspended pending completion of fraud investigation.")
                    .build();
        }

        // 3. Cancellation before credit availability (ELIGIBLE, PENDING, APPROVED)
        if (request.getCurrentRewardState() == CreditRewardLifecycleState.ELIGIBLE
                || request.getCurrentRewardState() == CreditRewardLifecycleState.PENDING
                || request.getCurrentRewardState() == CreditRewardLifecycleState.APPROVED
                || request.getCurrentRewardState() == CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW) {
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.CANCEL_PENDING_REWARD)
                    .nextRewardState(CreditRewardLifecycleState.CANCELLED)
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(originalQty.getCredits())
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(available)
                    .accountRecoveryRestrictionApplied(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .companyMonetaryEscrowReversalRequired(true)
                    .rationale("Pending referral credit reward cancelled prior to availability; company monetary escrow flagged for release.")
                    .build();
        }

        // 4. Reversal involving already expired credits
        if (request.getCurrentRewardState() == CreditRewardLifecycleState.EXPIRED
                || expired.compareTo(originalQty.getCredits()) >= 0) {
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.EXPIRED_CREDITS_AUDIT_RECORD_ONLY)
                    .nextRewardState(CreditRewardLifecycleState.REVERSED)
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(BigDecimal.ZERO.setScale(2))
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(available)
                    .accountRecoveryRestrictionApplied(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .companyMonetaryEscrowReversalRequired(true)
                    .rationale("Credits had already expired prior to reversal; recorded compensating audit entry without double-debiting available balance.")
                    .build();
        }

        // 5. Reversal after credit availability when full balance is still available
        if (available.compareTo(originalQty.getCredits()) >= 0 && redeemed.compareTo(BigDecimal.ZERO) == 0) {
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS)
                    .nextRewardState(CreditRewardLifecycleState.REVERSED)
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(originalQty.getCredits())
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(available.subtract(originalQty.getCredits()))
                    .accountRecoveryRestrictionApplied(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .companyMonetaryEscrowReversalRequired(true)
                    .rationale("Full Hirr Credits reward reversed from available balance via compensating transaction.")
                    .build();
        }

        // 6. Reversal after partial or full redemption
        if (Boolean.TRUE.equals(request.getAllowNegativeBalancePolicy())) {
            BigDecimal newBalance = available.subtract(originalQty.getCredits());
            return CreditReversalDecisionDto.builder()
                    .disposition(CreditReversalDisposition.AUTHORIZE_NEGATIVE_BALANCE_WITH_POLICY)
                    .nextRewardState(CreditRewardLifecycleState.REVERSED)
                    .reversalReason(request.getReversalReason())
                    .creditsReversedImmediately(originalQty.getCredits())
                    .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                    .projectedAvailableBalance(newBalance)
                    .accountRecoveryRestrictionApplied(true)
                    .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                    .companyMonetaryEscrowReversalRequired(true)
                    .rationale("Explicit negative-balance policy authorized full debit across redeemed credits.")
                    .build();
        }

        BigDecimal reversibleNow = available.max(BigDecimal.ZERO.setScale(2)).min(originalQty.getCredits());
        BigDecimal unrecovered = originalQty.getCredits().subtract(reversibleNow);
        CreditReversalDisposition disp = reversibleNow.compareTo(BigDecimal.ZERO) > 0
                ? CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION
                : CreditReversalDisposition.FLAG_RECOVERY_RESTRICTION_NO_NEGATIVE_BALANCE;

        return CreditReversalDecisionDto.builder()
                .disposition(disp)
                .nextRewardState(CreditRewardLifecycleState.REVERSED)
                .reversalReason(request.getReversalReason())
                .creditsReversedImmediately(reversibleNow)
                .unrecoveredRedeemedCredits(unrecovered)
                .projectedAvailableBalance(available.subtract(reversibleNow))
                .accountRecoveryRestrictionApplied(true)
                .accountFrozenForFraud(request.getReversalReason() == CreditReversalReasonType.CONFIRMED_FRAUD)
                .companyMonetaryEscrowReversalRequired(true)
                .rationale("Credits were already partially or fully redeemed; reversed available portion (" + reversibleNow
                        + ") without creating an unapproved negative balance and flagged account recovery restriction for " + unrecovered + " credits.")
                .build();
    }

    private CreditRedemptionEvaluationDto buildRejectedRedemption(
            EvaluateCreditRedemptionRequest request,
            List<String> violations,
            String decisionCode,
            HirrCreditRedemptionPricingPolicyEntity policy) {
        BigDecimal available = request.getAvailableCredits() != null
                ? request.getAvailableCredits().setScale(2, HirrCreditsQuantity.CREDIT_ROUNDING)
                : BigDecimal.ZERO.setScale(2);
        return CreditRedemptionEvaluationDto.builder()
                .approved(false)
                .reservationState(CreditReservationState.RELEASED)
                .featureType(request.getFeatureType())
                .featureCode(request.getFeatureCode() != null ? request.getFeatureCode().trim().toUpperCase() : null)
                .accountType(request.getAccountType())
                .creditsRequired(policy != null ? policy.getCreditsRequired() : BigDecimal.ZERO.setScale(2))
                .remainingAvailableCredits(available)
                .appliedPolicyVersion(policy != null ? policy.getPolicyVersion() : null)
                .entitlementQuantityGranted(0)
                .authoritativeActivationService(resolveActivationServiceName(request.getFeatureType()))
                .recoveryActionRequired("NONE")
                .decisionCode(decisionCode)
                .message("Credit redemption request rejected by domain rules.")
                .violations(violations)
                .build();
    }

    private String resolveActivationServiceName(RedeemableFeatureType featureType) {
        if (featureType == null) {
            return "UNKNOWN";
        }
        return switch (featureType) {
            case SUBSCRIPTION_PLAN, COMPANY_SUBSCRIPTION_PLAN, SUBSCRIPTION_UPGRADE, SUBSCRIPTION_RENEWAL -> "SubscriptionActivationService";
            case ADD_ON_ENTITLEMENT, COMPANY_ADD_ON_ENTITLEMENT, PROFILE_ENRICHMENT, RESUME_INTELLIGENCE_INSIGHTS, CANDIDATE_BOOST -> "WorkspaceUsageService / EntitlementProvisioningService";
            case RESUME_PARSING_QUOTA -> "ResumeParsingQuotaService";
            case JOB_CAMPAIGN_FEATURE, FEATURED_JOB_LISTING, RECRUITMENT_CAMPAIGN_PROMOTION -> "JobPromotionService";
        };
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required for Hirr Credits domain operations");
        }
        return principal;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN;
    }

    private void assertPlatformAdmin(UserPrincipal principal, String message) {
        if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException(message);
        }
    }

    private void assertCanManageCompanyCreditsPolicy(UserPrincipal principal, Long companyId) {
        if (companyId == null) {
            throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED", "Company ID is required");
        }
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (principal.getRole() != Role.COMPANY_OWNER && principal.getRole() != Role.COMPANY_ADMIN) {
            throw new UnauthorizedException("Only COMPANY_OWNER, COMPANY_ADMIN, or platform administrators can manage company credit policies");
        }
        boolean activeMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!activeMember) {
            throw new UnauthorizedException("Access denied: Caller is not an active member of company " + companyId);
        }
    }

    private void assertCanViewCompanyCreditsPolicy(UserPrincipal principal, Long companyId) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        boolean activeMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!activeMember) {
            throw new UnauthorizedException("Access denied: Caller is not an active member of company " + companyId);
        }
    }

    private void recordAudit(String entityType, Long entityId, Long companyId, UserPrincipal principal,
                             String action, String previousState, String newState, String reason) {
        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCDA-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .companyId(companyId)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole(principal != null && principal.getRole() != null ? principal.getRole().name() : "SYSTEM")
                .action(action)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .build();
        auditLogRepository.save(audit);
    }

    private CreditRewardPolicyDto toRewardPolicyDto(HirrCreditRewardPolicyEntity e) {
        return CreditRewardPolicyDto.builder()
                .id(e.getId())
                .policyReference(e.getPolicyReference())
                .companyId(e.getCompanyId())
                .campaignId(e.getCampaignId())
                .jobId(e.getJobId())
                .policyCode(e.getPolicyCode())
                .policyName(e.getPolicyName())
                .policyVersion(e.getPolicyVersion())
                .rewardUnitType(e.getRewardUnitType())
                .rewardStructureType(e.getRewardStructureType())
                .targetAccountType(e.getTargetAccountType())
                .baseCreditQuantity(e.getBaseCreditQuantity())
                .interviewMicroCreditQuantity(e.getInterviewMicroCreditQuantity())
                .hiringCreditQuantity(e.getHiringCreditQuantity())
                .maxCreditCap(e.getMaxCreditCap())
                .targetMilestone(e.getTargetMilestone())
                .retentionDays(e.getRetentionDays())
                .expirationPolicyType(e.getExpirationPolicyType())
                .expirationDays(e.getExpirationDays())
                .allowNegativeBalanceOnReversal(e.getAllowNegativeBalanceOnReversal())
                .status(e.getStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .conditionsJson(e.getConditionsJson())
                .idempotencyKey(e.getIdempotencyKey())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private CreditRedemptionPricingPolicyDto toPricingPolicyDto(HirrCreditRedemptionPricingPolicyEntity e) {
        return CreditRedemptionPricingPolicyDto.builder()
                .id(e.getId())
                .pricingReference(e.getPricingReference())
                .policyCode(e.getPolicyCode())
                .policyVersion(e.getPolicyVersion())
                .companyId(e.getCompanyId())
                .valuationPolicyCode(e.getValuationPolicyCode())
                .priorityPrecedence(e.getPriorityPrecedence())
                .featureType(e.getFeatureType())
                .featureCode(e.getFeatureCode())
                .featureName(e.getFeatureName())
                .allowedAccountType(e.getAllowedAccountType())
                .applicablePlanCode(e.getApplicablePlanCode())
                .creditsRequired(e.getCreditsRequired())
                .minQuantity(e.getMinQuantity())
                .maxQuantity(e.getMaxQuantity())
                .promotionalDiscountPercentage(e.getPromotionalDiscountPercentage())
                .promotionalDiscountCredits(e.getPromotionalDiscountCredits())
                .allowZeroCreditPromotional(e.getAllowZeroCreditPromotional())
                .platformWideRestriction(e.getPlatformWideRestriction())
                .redemptionBlocked(e.getRedemptionBlocked())
                .allowCompanyOverride(e.getAllowCompanyOverride())
                .entitlementQuantity(e.getEntitlementQuantity())
                .entitlementDurationDays(e.getEntitlementDurationDays())
                .maxRedemptionsPerPeriod(e.getMaxRedemptionsPerPeriod())
                .requiresReservation(e.getRequiresReservation())
                .reservationTtlMinutes(e.getReservationTtlMinutes())
                .honorReservedPriceVersion(e.getHonorReservedPriceVersion())
                .status(e.getStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .activationConditionsJson(e.getActivationConditionsJson())
                .rollbackFromVersion(e.getRollbackFromVersion())
                .supersededByVersion(e.getSupersededByVersion())
                .publishedByUserId(e.getPublishedByUserId())
                .publishedAt(e.getPublishedAt())
                .idempotencyKey(e.getIdempotencyKey())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

