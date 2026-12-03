package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.dto.JobPromotionEligibilityDto;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.jobs.service.JobPromotionService;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRecruitmentFeatureRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRecruitmentFeatureRedemptionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRecruitmentFeatureService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditRecruitmentFeatureServiceImpl implements HirrCreditRecruitmentFeatureService {

    private final HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final HirrCreditPricingPolicyService pricingPolicyService;
    private final HirrCreditReservationService reservationService;

    private final JobPostingRepository jobPostingRepository;
    private final JobPromotionRepository jobPromotionRepository;
    private final JobPromotionService jobPromotionService;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralCampaignJobRepository referralCampaignJobRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final BillingAccountRepository billingAccountRepository;

    @Autowired(required = false)
    private JobSearchService jobSearchService;

    // =========================================================================
    // 1. LIST ELIGIBLE RECRUITMENT FEATURES (Sections 3, 4, 8, 14)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<EligibleRecruitmentCreditFeatureDto> listEligibleRecruitmentFeatures(
            Long companyId,
            Long targetJobId,
            Long targetCampaignId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        boolean isCompanyScope = companyId != null;
        if (isCompanyScope) {
            verifyCompanyMemberAccess(principal, companyId, false);
        }

        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : principal.getId();

        Optional<HirrCreditAccountPositionEntity> walletOpt = resolveWallet(accountType, ownerUserId, companyId);
        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        String activePlanCode = resolveActiveSubscriptionPlanCode(isCompanyScope, ownerUserId, companyId);
        JobPosting targetJob = null;
        if (targetJobId != null) {
            targetJob = jobPostingRepository.findById(targetJobId).orElse(null);
            if (targetJob != null && isCompanyScope && !Objects.equals(targetJob.getCompanyId(), companyId)) {
                throw new UnauthorizedException("Target job #" + targetJobId + " does not belong to company #" + companyId);
            }
        }

        ReferralCampaignEntity targetCampaign = null;
        if (targetCampaignId != null && isCompanyScope) {
            targetCampaign = referralCampaignRepository.findByIdAndCompanyId(targetCampaignId, companyId).orElse(null);
        }

        List<EligibleRecruitmentCreditFeatureDto> results = new ArrayList<>();
        for (RecruitmentCreditFeatureOperationType opType : RecruitmentCreditFeatureOperationType.values()) {
            List<String> reasons = new ArrayList<>();

            // Check target requirements if targetJob / targetCampaign was provided
            if (opType.isRequiresTargetJob() && targetJob != null) {
                validateJobLifecycleForPromotion(targetJob, opType, false, reasons);
            }
            if (opType.isRequiresTargetCampaign() && targetCampaign != null) {
                validateCampaignLifecycleForPromotion(targetCampaign, targetJob, opType, reasons);
            }

            // Check included subscription promotion slots for job promotion types
            int remainingSubSlots = 0;
            boolean includedInSub = false;
            if (opType.getPromotionTier() != null
                    && opType != RecruitmentCreditFeatureOperationType.EXTEND_FEATURED_JOB_DURATION
                    && targetJob != null) {
                try {
                    JobPromotionEligibilityDto elig = jobPromotionService.checkEligibility(
                            targetJob.getId(), ownerUserId, companyId, principal.getUsername()
                    );
                    if (elig != null) {
                        remainingSubSlots = elig.getRemainingPromotionSlots();
                        includedInSub = elig.isEligible() && remainingSubSlots > 0;
                    }
                } catch (Exception ex) {
                    log.debug("Could not evaluate included promotion eligibility for job {}: {}", targetJob.getId(), ex.getMessage());
                }
            }

            int availableAddonUnits = countAvailableAddonUnits(isCompanyScope, ownerUserId, companyId, opType);
            boolean coveredByAddon = !includedInSub && availableAddonUnits > 0;

            CreditPricingDecisionDto decision = evaluatePricingDecision(
                    accountType, ownerUserId, companyId, opType, opType.getDefaultFeatureCode(),
                    activePlanCode, 1, availableCredits, false, authentication
            );

            boolean creditEnabled = decision != null
                    && !"NO_ACTIVE_PRICING_POLICY".equals(decision.getEligibilityDecisionCode());
            if (!includedInSub && !coveredByAddon) {
                if (!creditEnabled) {
                    reasons.add("No active credit pricing policy configured for " + opType.getDefaultFeatureCode());
                } else if (!decision.isEligible() && decision.getRejectionReasons() != null) {
                    reasons.addAll(decision.getRejectionReasons());
                }
            }

            BigDecimal unitCredits = (decision != null && creditEnabled)
                    ? decision.getTotalCreditRequirement()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal discount = (decision != null && creditEnabled)
                    ? decision.getDiscountCreditAmount()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            boolean sufficient = creditEnabled && availableCredits.compareTo(unitCredits) >= 0;

            RecruitmentFeatureBillingMode recommendedMode = includedInSub
                    ? RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT
                    : (coveredByAddon
                    ? RecruitmentFeatureBillingMode.INCLUDED_ADDON_ENTITLEMENT
                    : RecruitmentFeatureBillingMode.CREDIT_PAID);

            results.add(EligibleRecruitmentCreditFeatureDto.builder()
                    .operationType(opType)
                    .operationDisplayName(opType.getDisplayName())
                    .featureType(opType.getFeatureType())
                    .featureCode(opType.getDefaultFeatureCode())
                    .promotionTier(opType.getPromotionTier() != null ? opType.getPromotionTier().name() : null)
                    .defaultDurationDays(decision != null && decision.getEntitlementDurationDays() != null
                            ? decision.getEntitlementDurationDays()
                            : opType.getDefaultDurationDays())
                    .defaultPriorityBoostDelta(opType.getDefaultPriorityBoostDelta())
                    .requiresTargetJob(opType.isRequiresTargetJob())
                    .requiresTargetCampaign(opType.isRequiresTargetCampaign())
                    .requiredAccountType(accountType)
                    .recommendedBillingMode(recommendedMode)
                    .includedInSubscriptionEntitlement(includedInSub)
                    .coveredByAddonEntitlement(coveredByAddon)
                    .creditRedemptionEnabled(creditEnabled)
                    .eligibleForTarget((includedInSub || coveredByAddon || (creditEnabled && sufficient)) && reasons.isEmpty())
                    .remainingSubscriptionPromotionSlots(remainingSubSlots)
                    .availableAddonUnits(availableAddonUnits)
                    .unitCreditsRequired(unitCredits)
                    .discountCredits(discount)
                    .availableCreditsInWallet(availableCredits)
                    .sufficientCredits(sufficient)
                    .pricingPolicyCode(decision != null ? decision.getPolicyCode() : null)
                    .pricingPolicyVersion(decision != null ? decision.getPolicyVersion() : null)
                    .ineligibilityReasons(reasons)
                    .build());
        }

        return results;
    }

    // =========================================================================
    // 2. PREVIEW RECRUITMENT FEATURE CREDIT REDEMPTION (Sections 4, 6, 7, 8, 14)
    // =========================================================================

    @Override
    @Transactional
    public RecruitmentFeatureCreditPreviewDto previewRecruitmentFeatureRedemption(
            PreviewRecruitmentFeatureCreditRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getOperationType() == null || request.getOperationType().isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_TYPE_REQUIRED",
                    "operationType is required to preview a recruitment feature redemption");
        }

        RecruitmentCreditFeatureOperationType opType = resolveOperationType(request.getOperationType());
        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                || opType.isRequiresTargetCampaign();

        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long companyId = isCompanyScope ? request.getCompanyId() : null;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());

        verifyAccountAndTargetAuthorization(principal, accountType, ownerUserId, companyId, false);

        List<String> violations = new ArrayList<>();
        JobPosting targetJob = null;
        Optional<JobPromotion> existingActivePromoOpt = Optional.empty();
        if (opType.isRequiresTargetJob() || request.getTargetJobId() != null) {
            if (request.getTargetJobId() == null) {
                violations.add("ERR_TARGET_JOB_REQUIRED: targetJobId is required for operation " + opType.name());
            } else {
                targetJob = verifyAndLoadAuthorizedJob(principal, request.getTargetJobId(), isCompanyScope, ownerUserId, companyId);
                existingActivePromoOpt = jobPromotionRepository.findFirstByJobIdAndStatus(targetJob.getId(), JobPromotionStatus.ACTIVE);
                validateJobLifecycleForPromotion(
                        targetJob, opType, Boolean.TRUE.equals(request.getAllowExtensionIfAlreadyFeatured()), violations
                );
            }
        }

        ReferralCampaignEntity targetCampaign = null;
        if (opType.isRequiresTargetCampaign() || request.getTargetCampaignId() != null) {
            if (request.getTargetCampaignId() == null) {
                violations.add("ERR_TARGET_CAMPAIGN_REQUIRED: targetCampaignId is required for operation " + opType.name());
            } else {
                targetCampaign = verifyAndLoadAuthorizedCampaign(request.getTargetCampaignId(), companyId);
                validateCampaignLifecycleForPromotion(targetCampaign, targetJob, opType, violations);
            }
        }

        // Determine whether included subscription slot or add-on covers this operation
        String activePlanCode = resolveActiveSubscriptionPlanCode(isCompanyScope, ownerUserId, companyId);
        int maxSubPromotions = 0;
        int remainingSubSlots = 0;
        boolean includedInSub = false;

        boolean allowExtension = opType == RecruitmentCreditFeatureOperationType.EXTEND_FEATURED_JOB_DURATION
                || (Boolean.TRUE.equals(request.getAllowExtensionIfAlreadyFeatured()) && existingActivePromoOpt.isPresent());

        if (opType.getPromotionTier() != null && !allowExtension && targetJob != null) {
            try {
                JobPromotionEligibilityDto elig = jobPromotionService.checkEligibility(
                        targetJob.getId(), ownerUserId, companyId, principal.getUsername()
                );
                if (elig != null) {
                    maxSubPromotions = elig.getMaxPromotionsAllowed();
                    remainingSubSlots = elig.getRemainingPromotionSlots();
                    includedInSub = elig.isEligible()
                            && remainingSubSlots > 0
                            && !Boolean.TRUE.equals(request.getPreferCreditsWhenEntitlementAvailable());
                }
            } catch (Exception ex) {
                log.debug("Could not evaluate included promotion eligibility for job {}: {}", targetJob.getId(), ex.getMessage());
            }
        }

        int availableAddonUnits = countAvailableAddonUnits(isCompanyScope, ownerUserId, companyId, opType);
        boolean coveredByAddon = !includedInSub
                && availableAddonUnits > 0
                && !Boolean.TRUE.equals(request.getPreferCreditsWhenEntitlementAvailable());

        boolean requiresCreditPayment = !includedInSub && !coveredByAddon;
        RecruitmentFeatureBillingMode billingMode = includedInSub
                ? RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT
                : (coveredByAddon
                ? RecruitmentFeatureBillingMode.INCLUDED_ADDON_ENTITLEMENT
                : RecruitmentFeatureBillingMode.CREDIT_PAID);

        Optional<HirrCreditAccountPositionEntity> walletOpt = resolveWallet(accountType, ownerUserId, companyId);
        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        String walletRef = walletOpt.map(HirrCreditAccountPositionEntity::getAccountReference).orElse(null);

        if (requiresCreditPayment) {
            if (walletOpt.isEmpty()) {
                violations.add("ERR_WALLET_NOT_FOUND: No Hirr Credits wallet found for " + accountType.name());
            } else if (Boolean.TRUE.equals(walletOpt.get().getFrozenForFraud())
                    || walletOpt.get().getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
                violations.add("ERR_CREDIT_ACCOUNT_FROZEN: Credit wallet " + walletRef + " is frozen or inactive");
            }
        }

        int requestedQty = request.getQuantity() != null && request.getQuantity() > 0 ? request.getQuantity() : 1;
        String resolvedFeatureCode = (request.getFeatureCode() != null && !request.getFeatureCode().isBlank())
                ? request.getFeatureCode().trim().toUpperCase()
                : opType.getDefaultFeatureCode();

        CreditPricingDecisionDto pricingDecision = evaluatePricingDecision(
                accountType, ownerUserId, companyId, opType, resolvedFeatureCode,
                activePlanCode, requestedQty, availableCredits, requiresCreditPayment, authentication
        );

        BigDecimal unitPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal creditsRequired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (requiresCreditPayment) {
            if (pricingDecision == null || !pricingDecision.isEligible()) {
                if (pricingDecision != null && pricingDecision.getRejectionReasons() != null) {
                    violations.addAll(pricingDecision.getRejectionReasons());
                } else {
                    violations.add("ERR_PRICING_POLICY_NOT_CONFIGURED: Feature " + resolvedFeatureCode
                            + " is not covered by included entitlements and has no active credit pricing policy");
                }
            } else {
                unitPrice = pricingDecision.getUnitCreditPrice();
                discount = pricingDecision.getDiscountCreditAmount();
                creditsRequired = pricingDecision.getTotalCreditRequirement();
                if (availableCredits.compareTo(creditsRequired) < 0) {
                    violations.add("ERR_INSUFFICIENT_AVAILABLE_CREDITS: Required " + creditsRequired
                            + " credits, but available balance is " + availableCredits);
                }
            }
        }

        int baseDurationDays = request.getRequestedDurationDays() != null && request.getRequestedDurationDays() > 0
                ? request.getRequestedDurationDays()
                : (pricingDecision != null && pricingDecision.getEntitlementDurationDays() != null && pricingDecision.getEntitlementDurationDays() > 0
                ? pricingDecision.getEntitlementDurationDays()
                : opType.getDefaultDurationDays());
        int grantedDurationDays = baseDurationDays * requestedQty;
        int priorityBoostDelta = opType.getDefaultPriorityBoostDelta() * requestedQty;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveFrom = (request.getScheduledStartAt() != null && request.getScheduledStartAt().isAfter(now))
                ? request.getScheduledStartAt()
                : now;
        LocalDateTime baseExpiration = (allowExtension && existingActivePromoOpt.isPresent()
                && existingActivePromoOpt.get().getExpiresAt() != null
                && existingActivePromoOpt.get().getExpiresAt().isAfter(now))
                ? existingActivePromoOpt.get().getExpiresAt()
                : effectiveFrom;
        LocalDateTime projectedExpiresAt = baseExpiration.plusDays(grantedDurationDays);

        boolean eligible = violations.isEmpty();
        String decisionCode = eligible
                ? (includedInSub ? "ELIGIBLE_INCLUDED_SUBSCRIPTION_SLOT"
                : (coveredByAddon ? "ELIGIBLE_ADDON_ENTITLEMENT" : "ELIGIBLE_CREDIT_PAID"))
                : "RECRUITMENT_FEATURE_INELIGIBLE";

        return RecruitmentFeatureCreditPreviewDto.builder()
                .eligible(eligible)
                .decisionCode(decisionCode)
                .operationType(opType)
                .operationDisplayName(opType.getDisplayName())
                .featureType(opType.getFeatureType())
                .featureCode(resolvedFeatureCode)
                .promotionTier(opType.getPromotionTier() != null ? opType.getPromotionTier().name() : null)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .accountType(accountType)
                .targetJobId(targetJob != null ? targetJob.getId() : null)
                .targetJobTitle(targetJob != null ? targetJob.getTitle() : null)
                .targetJobStatus(targetJob != null ? targetJob.getStatus() : null)
                .jobCurrentlyFeatured(existingActivePromoOpt.isPresent())
                .existingPromotionId(existingActivePromoOpt.map(JobPromotion::getId).orElse(null))
                .existingPromotionExpiresAt(existingActivePromoOpt.map(JobPromotion::getExpiresAt).orElse(null))
                .willExtendExistingPromotion(allowExtension && existingActivePromoOpt.isPresent())
                .targetCampaignId(targetCampaign != null ? targetCampaign.getId() : null)
                .targetCampaignCode(targetCampaign != null ? targetCampaign.getCampaignCode() : null)
                .targetCampaignName(targetCampaign != null ? targetCampaign.getName() : null)
                .targetCampaignStatus(targetCampaign != null ? targetCampaign.getStatus().name() : null)
                .billingMode(billingMode)
                .includedInSubscriptionEntitlement(includedInSub)
                .coveredByAddonEntitlement(coveredByAddon)
                .requiresCreditPayment(requiresCreditPayment)
                .subscriptionPlanCode(activePlanCode)
                .maxSubscriptionPromotionsAllowed(maxSubPromotions)
                .remainingSubscriptionPromotionSlots(remainingSubSlots)
                .availableAddonUnits(availableAddonUnits)
                .requestedQuantity(requestedQty)
                .grantedDurationDays(grantedDurationDays)
                .priorityBoostDelta(priorityBoostDelta)
                .walletReference(walletRef)
                .availableCredits(availableCredits)
                .unitCreditPrice(unitPrice)
                .discountCreditAmount(discount)
                .creditsRequired(creditsRequired)
                .projectedAvailableCreditsAfter(eligible && requiresCreditPayment
                        ? availableCredits.subtract(creditsRequired)
                        : availableCredits)
                .pricingDecisionReference(pricingDecision != null ? pricingDecision.getDecisionReference() : null)
                .pricingPolicyCode(pricingDecision != null ? pricingDecision.getPolicyCode() : null)
                .pricingPolicyVersion(pricingDecision != null ? pricingDecision.getPolicyVersion() : null)
                .pricingScopeResolved(pricingDecision != null && pricingDecision.getScopeResolved() != null
                        ? pricingDecision.getScopeResolved().name()
                        : null)
                .quoteExpiresAt(pricingDecision != null ? pricingDecision.getExpiresAt() : null)
                .projectedEffectiveFrom(effectiveFrom)
                .projectedExpiresAt(projectedExpiresAt)
                .violations(violations)
                .build();
    }

    // =========================================================================
    // 3. EXECUTE RECRUITMENT FEATURE CREDIT REDEMPTION (Sections 5–13)
    // =========================================================================

    @Override
    @Transactional
    public RecruitmentFeatureCreditResultDto redeemRecruitmentFeature(
            SubmitRecruitmentFeatureCreditRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("ERR_IDEMPOTENCY_KEY_REQUIRED",
                    "idempotencyKey is required for recruitment feature credit redemptions");
        }
        if (request.getOperationType() == null || request.getOperationType().isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_TYPE_REQUIRED",
                    "operationType is required");
        }

        RecruitmentCreditFeatureOperationType opType = resolveOperationType(request.getOperationType());
        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                || opType.isRequiresTargetCampaign();

        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long companyId = isCompanyScope ? request.getCompanyId() : null;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());

        verifyAccountAndTargetAuthorization(principal, accountType, ownerUserId, companyId, true);

        int requestedQty = request.getQuantity() != null && request.getQuantity() > 0 ? request.getQuantity() : 1;
        String resolvedFeatureCode = (request.getFeatureCode() != null && !request.getFeatureCode().isBlank())
                ? request.getFeatureCode().trim().toUpperCase()
                : opType.getDefaultFeatureCode();

        String idemKey = request.getIdempotencyKey().trim();
        String fingerprint = buildRequestFingerprint(
                accountType, ownerUserId, companyId, opType, resolvedFeatureCode,
                request.getTargetJobId(), request.getTargetCampaignId(), requestedQty
        );

        // 1. Idempotency & Replay Check
        Optional<HirrCreditRecruitmentFeatureRedemptionEntity> existingOpt =
                recruitmentRedemptionRepository.findWithLockByIdempotencyKey(idemKey);
        if (existingOpt.isPresent()) {
            HirrCreditRecruitmentFeatureRedemptionEntity existing = existingOpt.get();
            verifyRedemptionRecordOwnership(principal, existing);
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ReferralDomainException("ERR_IDEMPOTENCY_PARAMETER_MISMATCH",
                        "Idempotency key '" + idemKey + "' was already used with different recruitment feature parameters");
            }
            if (existing.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.COMPLETED) {
                log.info("Idempotent replay for completed recruitment feature redemption ref={}",
                        existing.getRedemptionReference());
                return toResultDto(existing, true);
            }
            return retryOrRecoverInternal(existing, principal, authentication);
        }

        // 2. Load & Lock Target Job / Campaign and Validate Lifecycle Eligibility
        List<String> violations = new ArrayList<>();
        JobPosting targetJob = null;
        Optional<JobPromotion> existingActivePromoOpt = Optional.empty();

        if (opType.isRequiresTargetJob() || request.getTargetJobId() != null) {
            if (request.getTargetJobId() == null) {
                violations.add("ERR_TARGET_JOB_REQUIRED: targetJobId is required for operation " + opType.name());
            } else {
                targetJob = verifyAndLockAuthorizedJob(principal, request.getTargetJobId(), isCompanyScope, ownerUserId, companyId);
                existingActivePromoOpt = jobPromotionRepository.findFirstByJobIdAndStatus(targetJob.getId(), JobPromotionStatus.ACTIVE);
                validateJobLifecycleForPromotion(
                        targetJob, opType, Boolean.TRUE.equals(request.getAllowExtensionIfAlreadyFeatured()), violations
                );
            }
        }

        ReferralCampaignEntity targetCampaign = null;
        if (opType.isRequiresTargetCampaign() || request.getTargetCampaignId() != null) {
            if (request.getTargetCampaignId() == null) {
                violations.add("ERR_TARGET_CAMPAIGN_REQUIRED: targetCampaignId is required for operation " + opType.name());
            } else {
                targetCampaign = verifyAndLoadAuthorizedCampaign(request.getTargetCampaignId(), companyId);
                validateCampaignLifecycleForPromotion(targetCampaign, targetJob, opType, violations);
            }
        }

        if (!violations.isEmpty()) {
            throw new ReferralDomainException("ERR_RECRUITMENT_FEATURE_INELIGIBLE", String.join("; ", violations));
        }

        // 3. Determine Authoritative Billing Mode (Included Subscription Slot -> Add-On -> Credit Paid)
        String activePlanCode = resolveActiveSubscriptionPlanCode(isCompanyScope, ownerUserId, companyId);
        boolean payWithCreditsForced = Boolean.TRUE.equals(request.getPayWithCredits());
        boolean allowExtension = opType == RecruitmentCreditFeatureOperationType.EXTEND_FEATURED_JOB_DURATION
                || (Boolean.TRUE.equals(request.getAllowExtensionIfAlreadyFeatured()) && existingActivePromoOpt.isPresent());

        boolean includedInSub = false;
        if (!payWithCreditsForced && opType.getPromotionTier() != null && !allowExtension && targetJob != null) {
            try {
                JobPromotionEligibilityDto elig = jobPromotionService.checkEligibility(
                        targetJob.getId(), ownerUserId, companyId, principal.getUsername()
                );
                if (elig != null && elig.isEligible() && elig.getRemainingPromotionSlots() > 0) {
                    includedInSub = true;
                }
            } catch (Exception ex) {
                log.debug("Could not evaluate included promotion eligibility for job {}: {}", targetJob.getId(), ex.getMessage());
            }
        }

        AddonPurchaseEntity activeAddonPurchase = null;
        if (!includedInSub && !payWithCreditsForced) {
            activeAddonPurchase = findFirstAvailableAddonPurchase(isCompanyScope, ownerUserId, companyId, opType).orElse(null);
        }
        boolean coveredByAddon = !includedInSub && activeAddonPurchase != null;

        String redemptionRef = "RFCRED-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        // 4A. Path 1: Included Subscription Promotion Slot
        if (includedInSub) {
            return executeIncludedSubscriptionPromotion(
                    principal, opType, resolvedFeatureCode, redemptionRef, accountType, ownerUserId, companyId,
                    targetJob, activePlanCode, requestedQty, idemKey, fingerprint, request
            );
        }

        // 4B. Path 2: Included Add-On Entitlement (Module 67)
        if (coveredByAddon) {
            return executeAddonCoveredRecruitmentFeature(
                    principal, opType, resolvedFeatureCode, redemptionRef, accountType, ownerUserId, companyId,
                    targetJob, targetCampaign, existingActivePromoOpt.orElse(null), activeAddonPurchase,
                    activePlanCode, requestedQty, allowExtension, idemKey, fingerprint, request
            );
        }

        // 4C. Path 3: Credit-Paid Redemption (Module 65 Pricing + Module 64 Reservation & Consumption)
        return executeCreditPaidRecruitmentFeature(
                principal, opType, resolvedFeatureCode, redemptionRef, accountType, ownerUserId, companyId,
                targetJob, targetCampaign, existingActivePromoOpt.orElse(null), activePlanCode,
                requestedQty, allowExtension, idemKey, fingerprint, request, authentication
        );
    }

    // =========================================================================
    // 4. STATUS, LISTING, RETRY/RECONCILE & CANCEL (Sections 11, 13, 14)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public RecruitmentFeatureCreditResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRecruitmentFeatureRedemptionEntity entity = recruitmentRedemptionRepository
                .findByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Recruitment feature credit redemption not found: " + redemptionReference));
        verifyRedemptionRecordOwnership(principal, entity);
        return toResultDto(entity, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruitmentFeatureCreditResultDto> listRedemptions(
            Long companyId,
            Long targetJobId,
            Long targetCampaignId,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            verifyCompanyMemberAccess(principal, companyId, false);
            if (targetJobId != null) {
                List<RecruitmentFeatureCreditResultDto> list = recruitmentRedemptionRepository
                        .findByCompanyIdAndTargetJobIdOrderByCreatedAtDesc(companyId, targetJobId)
                        .stream()
                        .map(r -> toResultDto(r, false))
                        .toList();
                return new PageImpl<>(list, pageable, list.size());
            }
            if (targetCampaignId != null) {
                List<RecruitmentFeatureCreditResultDto> list = recruitmentRedemptionRepository
                        .findByCompanyIdAndTargetCampaignIdOrderByCreatedAtDesc(companyId, targetCampaignId)
                        .stream()
                        .map(r -> toResultDto(r, false))
                        .toList();
                return new PageImpl<>(list, pageable, list.size());
            }
            return recruitmentRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable)
                    .map(r -> toResultDto(r, false));
        }

        List<RecruitmentFeatureCreditResultDto> list = recruitmentRedemptionRepository
                .findByOwnerUserIdOrderByCreatedAtDesc(principal.getId())
                .stream()
                .map(r -> toResultDto(r, false))
                .toList();
        return new PageImpl<>(list, pageable, list.size());
    }

    @Override
    @Transactional
    public RecruitmentFeatureCreditResultDto retryOrReconcileRedemption(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRecruitmentFeatureRedemptionEntity redemption = recruitmentRedemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Recruitment feature credit redemption not found: " + redemptionReference));
        verifyRedemptionRecordOwnership(principal, redemption);
        return retryOrRecoverInternal(redemption, principal, authentication);
    }

    @Override
    @Transactional
    public RecruitmentFeatureCreditResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRecruitmentFeatureRedemptionEntity redemption = recruitmentRedemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Recruitment feature credit redemption not found: " + redemptionReference));
        verifyRedemptionRecordOwnership(principal, redemption);

        if (redemption.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.COMPLETED) {
            throw new ReferralDomainException("ERR_CANNOT_CANCEL_COMPLETED_REDEMPTION",
                    "Completed recruitment feature redemption " + redemptionReference + " cannot be cancelled as an in-flight hold");
        }
        if (redemption.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CANCELLED) {
            return toResultDto(redemption, true);
        }

        String prevStatus = redemption.getRedemptionStatus().name();
        if (redemption.getReservationReference() != null && redemption.getConsumptionLedgerTxRef() == null) {
            safelyReleaseReservation(redemption, reason != null ? reason : "Cancelled by user", authentication);
        }

        redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.CANCELLED);
        redemption.setActivationStatus(RecruitmentFeatureActivationStatus.CANCELLED);
        redemption.setCancelledAt(LocalDateTime.now());
        redemption.setFailureCode("CANCELLED_BY_CALLER");
        redemption.setFailureReason(reason != null ? reason : "Cancelled before completion");
        HirrCreditRecruitmentFeatureRedemptionEntity saved = recruitmentRedemptionRepository.save(redemption);

        recordAudit(saved, principal, "CANCEL_RECRUITMENT_FEATURE_REDEMPTION", prevStatus,
                RecruitmentFeatureRedemptionStatus.CANCELLED.name(), saved.getFailureReason());

        return toResultDto(saved, false);
    }

    // =========================================================================
    // INTERNAL EXECUTION & RECOVERY ENGINE
    // =========================================================================

    private RecruitmentFeatureCreditResultDto executeIncludedSubscriptionPromotion(
            UserPrincipal principal,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            String redemptionRef,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            JobPosting targetJob,
            String activePlanCode,
            int requestedQty,
            String idemKey,
            String fingerprint,
            SubmitRecruitmentFeatureCreditRequest request
    ) {
        int durationDays = request.getRequestedDurationDays() != null && request.getRequestedDurationDays() > 0
                ? request.getRequestedDurationDays()
                : opType.getDefaultDurationDays();

        LocalDateTime now = LocalDateTime.now();
        boolean isScheduled = request.getScheduledStartAt() != null && request.getScheduledStartAt().isAfter(now);
        LocalDateTime effectiveFrom = isScheduled ? request.getScheduledStartAt() : now;
        LocalDateTime expiresAt = effectiveFrom.plusDays(durationDays);
        JobPromotionTier tier = opType.getPromotionTier() != null ? opType.getPromotionTier() : JobPromotionTier.FEATURED;

        JobPromotion promotion = JobPromotion.builder()
                .jobId(targetJob.getId())
                .accountType(companyId != null ? "COMPANY" : "INDIVIDUAL")
                .userId(targetJob.getUserId())
                .companyId(targetJob.getCompanyId())
                .promotionTier(tier)
                .status(isScheduled ? JobPromotionStatus.SCHEDULED : JobPromotionStatus.ACTIVE)
                .scheduledStartAt(isScheduled ? effectiveFrom : null)
                .activatedAt(isScheduled ? null : now)
                .expiresAt(expiresAt)
                .idempotencyKey("PROMO-" + idemKey)
                .creditRedemptionReference(redemptionRef)
                .billingMode(RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT.name())
                .createdBy(principal.getUsername())
                .build();
        promotion = jobPromotionRepository.save(promotion);

        if (!isScheduled) {
            targetJob.setIsFeatured(true);
            targetJob.setPromotionTier(tier.name());
            targetJob.setPromotionExpiresAt(expiresAt);
            targetJob.setFeaturedCreditRedemptionRef(redemptionRef);
            jobPostingRepository.save(targetJob);
            evictSearchCaches();
        }

        HirrCreditRecruitmentFeatureRedemptionEntity redemption = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .redemptionReference(redemptionRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(featureCode)
                .billingMode(RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.COMPLETED)
                .activationStatus(isScheduled ? RecruitmentFeatureActivationStatus.SCHEDULED : RecruitmentFeatureActivationStatus.ACTIVE)
                .accountType(accountType)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .targetJobId(targetJob.getId())
                .promotionId(promotion.getId())
                .promotionTier(tier.name())
                .subscriptionPlanCode(activePlanCode)
                .requestedQuantity(requestedQty)
                .grantedDurationDays(durationDays)
                .priorityBoostDelta(0)
                .extensionApplied(false)
                .effectiveFrom(effectiveFrom)
                .expiresAt(expiresAt)
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .activatedAt(now)
                .completedAt(now)
                .build();

        redemption = recruitmentRedemptionRepository.save(redemption);
        recordAudit(redemption, principal, "RECRUITMENT_FEATURE_INCLUDED_SUBSCRIPTION_ACTIVATED",
                RecruitmentFeatureRedemptionStatus.REQUESTED.name(),
                RecruitmentFeatureRedemptionStatus.COMPLETED.name(),
                "Activated " + opType.name() + " for job #" + targetJob.getId() + " using included subscription slot");

        return toResultDto(redemption, false);
    }

    private RecruitmentFeatureCreditResultDto executeAddonCoveredRecruitmentFeature(
            UserPrincipal principal,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            String redemptionRef,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign,
            JobPromotion existingPromotion,
            AddonPurchaseEntity addonPurchase,
            String activePlanCode,
            int requestedQty,
            boolean allowExtension,
            String idemKey,
            String fingerprint,
            SubmitRecruitmentFeatureCreditRequest request
    ) {
        LocalDateTime now = LocalDateTime.now();
        addonPurchase.setRemainingCredits(Math.max(0, addonPurchase.getRemainingCredits() - 1));
        addonPurchase = addonPurchaseRepository.save(addonPurchase);

        int durationDays = (request.getRequestedDurationDays() != null && request.getRequestedDurationDays() > 0
                ? request.getRequestedDurationDays()
                : opType.getDefaultDurationDays()) * requestedQty;
        int priorityBoostDelta = opType.getDefaultPriorityBoostDelta() * requestedQty;

        HirrCreditRecruitmentFeatureRedemptionEntity redemption = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .redemptionReference(redemptionRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(featureCode)
                .billingMode(RecruitmentFeatureBillingMode.INCLUDED_ADDON_ENTITLEMENT)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING)
                .activationStatus(RecruitmentFeatureActivationStatus.PENDING)
                .accountType(accountType)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .targetJobId(targetJob != null ? targetJob.getId() : null)
                .targetCampaignId(targetCampaign != null ? targetCampaign.getId() : null)
                .addonPurchaseId(addonPurchase.getId())
                .subscriptionPlanCode(activePlanCode)
                .requestedQuantity(requestedQty)
                .grantedDurationDays(durationDays)
                .priorityBoostDelta(priorityBoostDelta)
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .build();
        redemption = recruitmentRedemptionRepository.saveAndFlush(redemption);

        try {
            applyTargetFeatureActivation(
                    redemption, principal, targetJob, targetCampaign, existingPromotion,
                    allowExtension, request.getScheduledStartAt()
            );
            redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.COMPLETED);
            redemption.setCompletedAt(LocalDateTime.now());
            redemption = recruitmentRedemptionRepository.save(redemption);

            recordAudit(redemption, principal, "RECRUITMENT_FEATURE_ADDON_ACTIVATED",
                    RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING.name(),
                    RecruitmentFeatureRedemptionStatus.COMPLETED.name(),
                    "Activated " + opType.name() + " using add-on purchase #" + addonPurchase.getId());

            return toResultDto(redemption, false);
        } catch (Exception ex) {
            addonPurchase.setRemainingCredits(addonPurchase.getRemainingCredits() + 1);
            addonPurchaseRepository.save(addonPurchase);

            redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.FAILED);
            redemption.setActivationStatus(RecruitmentFeatureActivationStatus.FAILED);
            redemption.setFailureCode("FEATURE_ACTIVATION_FAILED");
            redemption.setFailureReason(ex.getMessage());
            recruitmentRedemptionRepository.save(redemption);
            throw new ReferralDomainException("ERR_RECRUITMENT_FEATURE_ACTIVATION_FAILED",
                    "Recruitment feature activation failed and add-on unit was restored: " + ex.getMessage());
        }
    }

    private RecruitmentFeatureCreditResultDto executeCreditPaidRecruitmentFeature(
            UserPrincipal principal,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            String redemptionRef,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign,
            JobPromotion existingPromotion,
            String activePlanCode,
            int requestedQty,
            boolean allowExtension,
            String idemKey,
            String fingerprint,
            SubmitRecruitmentFeatureCreditRequest request,
            Authentication authentication
    ) {
        HirrCreditAccountPositionEntity wallet = resolveAndLockWallet(accountType, ownerUserId, companyId);
        if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) || wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("ERR_CREDIT_ACCOUNT_FROZEN",
                    "Credit wallet " + wallet.getAccountReference() + " is frozen or inactive and cannot redeem recruitment features");
        }

        CreditPricingDecisionDto pricingDecision = resolveOrCalculateAuthoritativePricingDecision(
                request, accountType, ownerUserId, companyId, opType, featureCode,
                activePlanCode, requestedQty, wallet.getAvailableCredits(), authentication
        );

        if (request.getClientAssertedCredits() != null) {
            BigDecimal clientAmt = request.getClientAssertedCredits().setScale(2, RoundingMode.HALF_UP);
            if (clientAmt.compareTo(pricingDecision.getTotalCreditRequirement()) != 0) {
                throw new ReferralDomainException("ERR_CLIENT_PRICE_TAMPERING_DETECTED",
                        "Client-supplied credit price (" + clientAmt + ") does not match authoritative Module 65 price ("
                                + pricingDecision.getTotalCreditRequirement() + ")");
            }
        }

        if (!pricingDecision.isEligible()) {
            throw new ReferralDomainException("ERR_RECRUITMENT_FEATURE_INELIGIBLE",
                    "Recruitment feature credit redemption rejected by pricing policy ("
                            + pricingDecision.getEligibilityDecisionCode() + "): "
                            + String.join("; ", pricingDecision.getRejectionReasons()));
        }

        BigDecimal requiredCredits = pricingDecision.getTotalCreditRequirement();
        if (wallet.getAvailableCredits().compareTo(requiredCredits) < 0) {
            throw new ReferralDomainException("ERR_INSUFFICIENT_AVAILABLE_CREDITS",
                    "Insufficient available Hirr Credits in wallet " + wallet.getAccountReference()
                            + ". Required: " + requiredCredits + ", Available: " + wallet.getAvailableCredits());
        }

        int baseDurationDays = request.getRequestedDurationDays() != null && request.getRequestedDurationDays() > 0
                ? request.getRequestedDurationDays()
                : (pricingDecision.getEntitlementDurationDays() != null && pricingDecision.getEntitlementDurationDays() > 0
                ? pricingDecision.getEntitlementDurationDays()
                : opType.getDefaultDurationDays());
        int grantedDurationDays = baseDurationDays * requestedQty;
        int priorityBoostDelta = opType.getDefaultPriorityBoostDelta() * requestedQty;

        // Step 1: Reserve Credits via Module 64 / Module 65
        ReserveCreditsFromPricingDecisionRequest reserveReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference(pricingDecision.getDecisionReference())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .businessOperationType("RECRUITMENT_FEATURE_REDEMPTION")
                .businessOperationReference(redemptionRef)
                .reservationNotes("Recruitment feature redemption " + redemptionRef + " (" + opType.name() + ")")
                .clientAssertedCreditAmount(requiredCredits)
                .idempotencyKey("REC-FEAT-RES-" + idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        CreditReservationDto reservation = pricingPolicyService.reserveCreditsForPricingDecision(reserveReq, authentication);

        HirrCreditRecruitmentFeatureRedemptionEntity redemption = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .redemptionReference(redemptionRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(featureCode)
                .billingMode(RecruitmentFeatureBillingMode.CREDIT_PAID)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.CREDITS_RESERVED)
                .activationStatus(RecruitmentFeatureActivationStatus.PENDING)
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(accountType)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .targetJobId(targetJob != null ? targetJob.getId() : null)
                .targetCampaignId(targetCampaign != null ? targetCampaign.getId() : null)
                .subscriptionPlanCode(activePlanCode)
                .requestedQuantity(requestedQty)
                .grantedDurationDays(grantedDurationDays)
                .priorityBoostDelta(priorityBoostDelta)
                .pricingDecisionReference(pricingDecision.getDecisionReference())
                .pricingPolicyCode(pricingDecision.getPolicyCode())
                .pricingPolicyVersion(pricingDecision.getPolicyVersion())
                .unitCreditPrice(pricingDecision.getUnitCreditPrice() != null ? pricingDecision.getUnitCreditPrice() : BigDecimal.ZERO)
                .discountCredits(pricingDecision.getDiscountCreditAmount() != null ? pricingDecision.getDiscountCreditAmount() : BigDecimal.ZERO)
                .creditsRequired(requiredCredits)
                .creditsReserved(reservation.getReservedCreditAmount())
                .creditsConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .reservationId(reservation.getId())
                .reservationReference(reservation.getReservationReference())
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .build();

        redemption = recruitmentRedemptionRepository.saveAndFlush(redemption);
        recordAudit(redemption, principal, "RECRUITMENT_FEATURE_CREDITS_RESERVED",
                RecruitmentFeatureRedemptionStatus.REQUESTED.name(),
                RecruitmentFeatureRedemptionStatus.CREDITS_RESERVED.name(),
                "Reserved " + requiredCredits + " credits (" + reservation.getReservationReference()
                        + ") for " + opType.name());

        return completeFeatureActivationAndConsumption(
                redemption, principal, targetJob, targetCampaign, existingPromotion,
                allowExtension, request.getScheduledStartAt(), authentication
        );
    }

    private RecruitmentFeatureCreditResultDto completeFeatureActivationAndConsumption(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            UserPrincipal principal,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign,
            JobPromotion existingPromotion,
            boolean allowExtension,
            LocalDateTime scheduledStartAt,
            Authentication authentication
    ) {
        String prevStatus = redemption.getRedemptionStatus().name();
        redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING);
        redemption = recruitmentRedemptionRepository.save(redemption);

        Integer previousCampaignPriority = targetCampaign != null ? targetCampaign.getPromotionPriorityScore() : null;
        Boolean previousCampaignBoostActive = targetCampaign != null ? targetCampaign.getPromotedBoostActive() : null;
        LocalDateTime previousCampaignExpiresAt = targetCampaign != null ? targetCampaign.getPromotionExpiresAt() : null;

        // Step 2: Activate or extend target recruitment feature
        try {
            applyTargetFeatureActivation(
                    redemption, principal, targetJob, targetCampaign, existingPromotion,
                    allowExtension, scheduledStartAt
            );
            redemption = recruitmentRedemptionRepository.save(redemption);
        } catch (Exception activationEx) {
            log.warn("Recruitment feature activation failed for redemptionRef={}; releasing reservation {}: {}",
                    redemption.getRedemptionReference(), redemption.getReservationReference(), activationEx.getMessage());
            safelyReleaseReservation(redemption, "Recruitment feature activation failed: " + activationEx.getMessage(), authentication);

            redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.FAILED);
            redemption.setActivationStatus(RecruitmentFeatureActivationStatus.FAILED);
            redemption.setFailureCode(activationEx instanceof ReferralDomainException rde && rde.getErrorCode() != null
                    ? rde.getErrorCode()
                    : "FEATURE_ACTIVATION_FAILED");
            redemption.setFailureReason(activationEx.getMessage());
            HirrCreditRecruitmentFeatureRedemptionEntity failedSaved = recruitmentRedemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "RECRUITMENT_FEATURE_ACTIVATION_FAILED_RELEASED", prevStatus,
                    RecruitmentFeatureRedemptionStatus.FAILED.name(),
                    "Feature activation failed; released reservation " + redemption.getReservationReference()
                            + ": " + activationEx.getMessage());

            return toResultDto(failedSaved, false);
        }

        // Step 3: Consume Reserved Credits via Module 64
        try {
            ConsumeCreditReservationRequest consumeReq = ConsumeCreditReservationRequest.builder()
                    .reservationReference(redemption.getReservationReference())
                    .consumptionAmount(redemption.getCreditsRequired())
                    .businessOperationReference(redemption.getRedemptionReference())
                    .consumptionNotes("Consumed for recruitment feature " + redemption.getOperationType().name()
                            + " (" + redemption.getRedemptionReference() + ")")
                    .idempotencyKey("REC-FEAT-CONS-" + redemption.getIdempotencyKey())
                    .correlationId(redemption.getCorrelationId())
                    .build();

            CreditConsumptionResultDto consumption = reservationService.consumeReservation(consumeReq, authentication);

            redemption.setCreditsConsumed(consumption.getConsumedCreditAmount());
            redemption.setConsumptionLedgerTxRef(consumption.getConsumptionLedgerTxReference());
            redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.COMPLETED);
            redemption.setCompletedAt(LocalDateTime.now());
            redemption.setReconciliationRequired(false);
            redemption.setFailureCode(null);
            redemption.setFailureReason(null);

            if (redemption.getPromotionId() != null) {
                jobPromotionRepository.findById(redemption.getPromotionId()).ifPresent(p -> {
                    p.setCreditConsumptionTxRef(consumption.getConsumptionLedgerTxReference());
                    jobPromotionRepository.save(p);
                });
            }

            HirrCreditRecruitmentFeatureRedemptionEntity completed = recruitmentRedemptionRepository.save(redemption);
            recordAudit(completed, principal, "RECRUITMENT_FEATURE_REDEMPTION_COMPLETED",
                    RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING.name(),
                    RecruitmentFeatureRedemptionStatus.COMPLETED.name(),
                    "Consumed " + consumption.getConsumedCreditAmount() + " credits (tx="
                            + consumption.getConsumptionLedgerTxReference() + ") and activated "
                            + completed.getOperationType().name());

            return toResultDto(completed, false);

        } catch (Exception consumeEx) {
            log.error("Credit consumption failed after recruitment feature activation for redemptionRef={}; rolling back feature activation: {}",
                    redemption.getRedemptionReference(), consumeEx.getMessage());

            rollbackActivatedRecruitmentFeature(
                    redemption, targetJob, targetCampaign,
                    previousCampaignPriority, previousCampaignBoostActive, previousCampaignExpiresAt,
                    principal.getUsername()
            );
            safelyReleaseReservation(redemption, "Rolled back feature activation after consumption failure: " + consumeEx.getMessage(), authentication);

            redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.FAILED);
            redemption.setActivationStatus(RecruitmentFeatureActivationStatus.ROLLED_BACK);
            redemption.setFailureCode("CREDIT_CONSUMPTION_FAILED_ROLLED_BACK");
            redemption.setFailureReason("Credit consumption failed; recruitment feature was rolled back and reservation released: "
                    + consumeEx.getMessage());
            HirrCreditRecruitmentFeatureRedemptionEntity failedSaved = recruitmentRedemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "RECRUITMENT_FEATURE_CONSUMPTION_FAILED_ROLLED_BACK",
                    RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING.name(),
                    RecruitmentFeatureRedemptionStatus.FAILED.name(),
                    failedSaved.getFailureReason());

            return toResultDto(failedSaved, false);
        }
    }

    private void applyTargetFeatureActivation(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            UserPrincipal principal,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign,
            JobPromotion existingPromotion,
            boolean allowExtension,
            LocalDateTime scheduledStartAt
    ) {
        LocalDateTime now = LocalDateTime.now();
        RecruitmentCreditFeatureOperationType opType = redemption.getOperationType();

        switch (opType) {
            case FEATURED_JOB_LISTING, URGENT_HIRING_JOB_PROMOTION, HIGHLIGHTED_JOB_PROMOTION, EXTEND_FEATURED_JOB_DURATION -> {
                if (targetJob == null) {
                    throw new ReferralDomainException("ERR_TARGET_JOB_NOT_AVAILABLE", "Target job posting is missing");
                }
                if (!targetJob.isPubliclyDiscoverable()) {
                    throw new ReferralDomainException("ERR_JOB_NOT_PUBLICLY_ACTIVE",
                            "Job #" + targetJob.getId() + " is no longer active and publicly discoverable (status=" + targetJob.getStatus() + ")");
                }

                JobPromotionTier tier = opType.getPromotionTier() != null ? opType.getPromotionTier() : JobPromotionTier.FEATURED;

                if (allowExtension && existingPromotion != null && existingPromotion.getStatus() == JobPromotionStatus.ACTIVE) {
                    LocalDateTime prevExp = existingPromotion.getExpiresAt() != null && existingPromotion.getExpiresAt().isAfter(now)
                            ? existingPromotion.getExpiresAt()
                            : now;
                    LocalDateTime newExp = prevExp.plusDays(redemption.getGrantedDurationDays());

                    redemption.setPreviousExpiresAt(existingPromotion.getExpiresAt());
                    redemption.setExtensionApplied(true);
                    redemption.setPromotionId(existingPromotion.getId());
                    redemption.setPromotionTier(existingPromotion.getPromotionTier().name());
                    redemption.setEffectiveFrom(now);
                    redemption.setExpiresAt(newExp);
                    redemption.setActivatedAt(now);
                    redemption.setActivationStatus(RecruitmentFeatureActivationStatus.EXTENDED);

                    existingPromotion.setExpiresAt(newExp);
                    existingPromotion.setCreditRedemptionReference(redemption.getRedemptionReference());
                    existingPromotion.setCreditReservationReference(redemption.getReservationReference());
                    existingPromotion.setBillingMode(redemption.getBillingMode().name());
                    jobPromotionRepository.save(existingPromotion);

                    targetJob.setIsFeatured(true);
                    targetJob.setPromotionTier(existingPromotion.getPromotionTier().name());
                    targetJob.setPromotionExpiresAt(newExp);
                    targetJob.setFeaturedCreditRedemptionRef(redemption.getRedemptionReference());
                    jobPostingRepository.save(targetJob);

                    evictSearchCaches();
                } else {
                    if (existingPromotion != null && existingPromotion.getStatus() == JobPromotionStatus.ACTIVE) {
                        throw new ReferralDomainException("ERR_JOB_ALREADY_FEATURED",
                                "Job #" + targetJob.getId() + " already has an active promotion (#" + existingPromotion.getId()
                                        + ") running until " + existingPromotion.getExpiresAt());
                    }

                    boolean isScheduled = scheduledStartAt != null && scheduledStartAt.isAfter(now);
                    LocalDateTime startAt = isScheduled ? scheduledStartAt : now;
                    LocalDateTime expiresAt = startAt.plusDays(redemption.getGrantedDurationDays());

                    JobPromotion newPromo = JobPromotion.builder()
                            .jobId(targetJob.getId())
                            .accountType(redemption.getCompanyId() != null ? "COMPANY" : "INDIVIDUAL")
                            .userId(targetJob.getUserId())
                            .companyId(targetJob.getCompanyId())
                            .promotionTier(tier)
                            .status(isScheduled ? JobPromotionStatus.SCHEDULED : JobPromotionStatus.ACTIVE)
                            .scheduledStartAt(isScheduled ? startAt : null)
                            .activatedAt(isScheduled ? null : now)
                            .expiresAt(expiresAt)
                            .idempotencyKey("PROMO-" + redemption.getRedemptionReference())
                            .creditRedemptionReference(redemption.getRedemptionReference())
                            .creditReservationReference(redemption.getReservationReference())
                            .billingMode(redemption.getBillingMode().name())
                            .createdBy(principal.getUsername())
                            .build();
                    newPromo = jobPromotionRepository.save(newPromo);

                    if (!isScheduled) {
                        targetJob.setIsFeatured(true);
                        targetJob.setPromotionTier(tier.name());
                        targetJob.setPromotionExpiresAt(expiresAt);
                        targetJob.setFeaturedCreditRedemptionRef(redemption.getRedemptionReference());
                        jobPostingRepository.save(targetJob);
                        evictSearchCaches();
                    }

                    redemption.setPromotionId(newPromo.getId());
                    redemption.setPromotionTier(tier.name());
                    redemption.setExtensionApplied(false);
                    redemption.setEffectiveFrom(startAt);
                    redemption.setExpiresAt(expiresAt);
                    redemption.setActivatedAt(now);
                    redemption.setActivationStatus(isScheduled
                            ? RecruitmentFeatureActivationStatus.SCHEDULED
                            : RecruitmentFeatureActivationStatus.ACTIVE);
                }
            }
            case RECRUITMENT_CAMPAIGN_VISIBILITY_BOOST -> {
                if (targetCampaign == null) {
                    throw new ReferralDomainException("ERR_TARGET_CAMPAIGN_NOT_AVAILABLE", "Target recruitment campaign is missing");
                }
                if (targetCampaign.getStatus().isTerminal() || targetCampaign.getStatus() == ReferralCampaignStatus.SUSPENDED) {
                    throw new ReferralDomainException("ERR_CAMPAIGN_NOT_ELIGIBLE_FOR_BOOST",
                            "Recruitment campaign #" + targetCampaign.getId() + " in status " + targetCampaign.getStatus()
                                    + " cannot be boosted");
                }

                boolean alreadyBoosted = Boolean.TRUE.equals(targetCampaign.getPromotedBoostActive())
                        && targetCampaign.getPromotionExpiresAt() != null
                        && targetCampaign.getPromotionExpiresAt().isAfter(now);
                LocalDateTime baseStart = alreadyBoosted ? targetCampaign.getPromotionExpiresAt() : now;
                LocalDateTime newExp = baseStart.plusDays(redemption.getGrantedDurationDays());
                if (targetCampaign.getEndDate() != null && newExp.isAfter(targetCampaign.getEndDate())) {
                    newExp = targetCampaign.getEndDate();
                }

                redemption.setPreviousExpiresAt(targetCampaign.getPromotionExpiresAt());
                redemption.setExtensionApplied(alreadyBoosted);
                redemption.setEffectiveFrom(now);
                redemption.setExpiresAt(newExp);
                redemption.setActivatedAt(now);
                redemption.setActivationStatus(alreadyBoosted
                        ? RecruitmentFeatureActivationStatus.EXTENDED
                        : RecruitmentFeatureActivationStatus.ACTIVE);

                int currentPriority = targetCampaign.getPromotionPriorityScore() != null
                        ? targetCampaign.getPromotionPriorityScore() : 0;
                targetCampaign.setPromotedBoostActive(true);
                targetCampaign.setPromotionPriorityScore(currentPriority + redemption.getPriorityBoostDelta());
                targetCampaign.setPromotionExpiresAt(newExp);
                targetCampaign.setLastCreditRedemptionRef(redemption.getRedemptionReference());
                referralCampaignRepository.save(targetCampaign);
            }
            case CAMPAIGN_JOB_PRIORITY_BOOST -> {
                if (targetCampaign == null || targetJob == null) {
                    throw new ReferralDomainException("ERR_CAMPAIGN_JOB_TARGET_MISSING",
                            "Both targetCampaignId and targetJobId are required for CAMPAIGN_JOB_PRIORITY_BOOST");
                }
                ReferralCampaignJobEntity assoc = referralCampaignJobRepository
                        .findByCompanyIdAndCampaignIdAndJobId(redemption.getCompanyId(), targetCampaign.getId(), targetJob.getId())
                        .orElseThrow(() -> new ReferralDomainException("ERR_CAMPAIGN_JOB_ASSOCIATION_NOT_FOUND",
                                "Job #" + targetJob.getId() + " is not associated with campaign #" + targetCampaign.getId()));

                if (assoc.getStatus() != ReferralCampaignJobStatus.ACTIVE) {
                    throw new ReferralDomainException("ERR_CAMPAIGN_JOB_ASSOCIATION_INACTIVE",
                            "Campaign-job association is in status " + assoc.getStatus() + " and cannot be boosted");
                }

                LocalDateTime prevExp = assoc.getBoostExpiresAt();
                boolean extending = prevExp != null && prevExp.isAfter(now);
                LocalDateTime newExp = (extending ? prevExp : now).plusDays(redemption.getGrantedDurationDays());

                redemption.setTargetCampaignJobId(assoc.getId());
                redemption.setPreviousExpiresAt(prevExp);
                redemption.setExtensionApplied(extending);
                redemption.setEffectiveFrom(now);
                redemption.setExpiresAt(newExp);
                redemption.setActivatedAt(now);
                redemption.setActivationStatus(extending
                        ? RecruitmentFeatureActivationStatus.EXTENDED
                        : RecruitmentFeatureActivationStatus.ACTIVE);

                int currentPriority = assoc.getDisplayPriority() != null ? assoc.getDisplayPriority() : 0;
                assoc.setDisplayPriority(currentPriority + redemption.getPriorityBoostDelta());
                assoc.setBoostExpiresAt(newExp);
                assoc.setLastCreditRedemptionRef(redemption.getRedemptionReference());
                referralCampaignJobRepository.save(assoc);
            }
        }
    }

    private void rollbackActivatedRecruitmentFeature(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign,
            Integer previousCampaignPriority,
            Boolean previousCampaignBoostActive,
            LocalDateTime previousCampaignExpiresAt,
            String actorUsername
    ) {
        try {
            if (redemption.getPromotionId() != null) {
                Optional<JobPromotion> promoOpt = jobPromotionRepository.findById(redemption.getPromotionId());
                if (promoOpt.isPresent()) {
                    JobPromotion promo = promoOpt.get();
                    if (Boolean.TRUE.equals(redemption.getExtensionApplied()) && redemption.getPreviousExpiresAt() != null) {
                        promo.setExpiresAt(redemption.getPreviousExpiresAt());
                        jobPromotionRepository.save(promo);
                        if (targetJob != null) {
                            targetJob.setPromotionExpiresAt(redemption.getPreviousExpiresAt());
                            jobPostingRepository.save(targetJob);
                        }
                    } else {
                        promo.setStatus(JobPromotionStatus.CANCELLED);
                        promo.setCancelledAt(LocalDateTime.now());
                        promo.setCancelledBy(actorUsername);
                        promo.setCancelReason("Rolled back due to credit consumption failure");
                        jobPromotionRepository.save(promo);
                        if (targetJob != null) {
                            targetJob.setIsFeatured(false);
                            targetJob.setPromotionTier(null);
                            targetJob.setPromotionExpiresAt(null);
                            jobPostingRepository.save(targetJob);
                        }
                    }
                    evictSearchCaches();
                }
            } else if (redemption.getOperationType() == RecruitmentCreditFeatureOperationType.RECRUITMENT_CAMPAIGN_VISIBILITY_BOOST
                    && targetCampaign != null) {
                targetCampaign.setPromotedBoostActive(previousCampaignBoostActive != null ? previousCampaignBoostActive : false);
                targetCampaign.setPromotionPriorityScore(previousCampaignPriority != null ? previousCampaignPriority : 0);
                targetCampaign.setPromotionExpiresAt(previousCampaignExpiresAt);
                referralCampaignRepository.save(targetCampaign);
            } else if (redemption.getOperationType() == RecruitmentCreditFeatureOperationType.CAMPAIGN_JOB_PRIORITY_BOOST
                    && redemption.getTargetCampaignJobId() != null) {
                referralCampaignJobRepository.findById(redemption.getTargetCampaignJobId()).ifPresent(assoc -> {
                    int cur = assoc.getDisplayPriority() != null ? assoc.getDisplayPriority() : 0;
                    assoc.setDisplayPriority(Math.max(0, cur - redemption.getPriorityBoostDelta()));
                    assoc.setBoostExpiresAt(redemption.getPreviousExpiresAt());
                    referralCampaignJobRepository.save(assoc);
                });
            }
        } catch (Exception rbEx) {
            log.error("Failed to roll back recruitment feature for redemptionRef={}: {}",
                    redemption.getRedemptionReference(), rbEx.getMessage());
            redemption.setReconciliationRequired(true);
            redemption.setReconciliationNotes("Rollback failed after consumption failure: " + rbEx.getMessage());
        }
    }

    private RecruitmentFeatureCreditResultDto retryOrRecoverInternal(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            UserPrincipal principal,
            Authentication authentication
    ) {
        if (redemption.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.COMPLETED) {
            return toResultDto(redemption, true);
        }

        redemption.setRetryCount((redemption.getRetryCount() != null ? redemption.getRetryCount() : 0) + 1);
        JobPosting targetJob = redemption.getTargetJobId() != null
                ? jobPostingRepository.findById(redemption.getTargetJobId()).orElse(null)
                : null;
        ReferralCampaignEntity targetCampaign = (redemption.getTargetCampaignId() != null && redemption.getCompanyId() != null)
                ? referralCampaignRepository.findByIdAndCompanyId(redemption.getTargetCampaignId(), redemption.getCompanyId()).orElse(null)
                : null;

        if (redemption.getReservationReference() != null) {
            CreditReservationDto res = reservationService.getReservationByReference(redemption.getReservationReference(), authentication);
            if (res.getReservationState() == CreditReservationState.CONSUMED) {
                // Reservation was already consumed; ensure feature is active or compensate via reversal if activation cannot complete
                boolean featureActive = isFeatureAlreadyActivated(redemption, targetJob, targetCampaign);
                if (!featureActive) {
                    try {
                        JobPromotion existingPromo = targetJob != null
                                ? jobPromotionRepository.findFirstByJobIdAndStatus(targetJob.getId(), JobPromotionStatus.ACTIVE).orElse(null)
                                : null;
                        applyTargetFeatureActivation(
                                redemption, principal, targetJob, targetCampaign, existingPromo,
                                Boolean.TRUE.equals(redemption.getExtensionApplied()), null
                        );
                        featureActive = true;
                    } catch (Exception ex) {
                        log.warn("Recovery activation failed after reservation {} was already consumed; reversing transaction: {}",
                                redemption.getReservationReference(), ex.getMessage());
                        if (redemption.getConsumptionLedgerTxRef() != null && redemption.getReversalLedgerTxRef() == null) {
                            CreditTransactionReversalDto rev = reservationService.reverseTransaction(
                                    ReverseCreditTransactionRequest.builder()
                                            .originalTransactionReference(redemption.getConsumptionLedgerTxRef())
                                            .reversalReasonType(CreditReversalReasonType.ENTITLEMENT_PROVISIONING_FAILURE)
                                            .reversalReasonNotes("Compensating reversal: recruitment feature activation failed after consumption: " + ex.getMessage())
                                            .idempotencyKey("REC-FEAT-REV-" + redemption.getRedemptionReference())
                                            .correlationId(redemption.getCorrelationId())
                                            .build(),
                                    authentication
                            );
                            redemption.setReversalLedgerTxRef(rev.getCompensatingTransactionReference());
                        }
                        redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.FAILED);
                        redemption.setActivationStatus(RecruitmentFeatureActivationStatus.FAILED);
                        redemption.setReconciliationRequired(false);
                        redemption.setFailureCode("RECOVERED_VIA_COMPENSATING_REVERSAL");
                        redemption.setFailureReason("Activation failed; consumed credits were reversed: " + ex.getMessage());
                        return toResultDto(recruitmentRedemptionRepository.save(redemption), false);
                    }
                }

                redemption.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.COMPLETED);
                redemption.setCompletedAt(LocalDateTime.now());
                redemption.setReconciliationRequired(false);
                return toResultDto(recruitmentRedemptionRepository.save(redemption), false);
            }

            if (res.getReservationState() == CreditReservationState.RESERVED) {
                JobPromotion existingPromo = targetJob != null
                        ? jobPromotionRepository.findFirstByJobIdAndStatus(targetJob.getId(), JobPromotionStatus.ACTIVE).orElse(null)
                        : null;
                return completeFeatureActivationAndConsumption(
                        redemption, principal, targetJob, targetCampaign, existingPromo,
                        Boolean.TRUE.equals(redemption.getExtensionApplied()), null, authentication
                );
            }
        }

        return toResultDto(recruitmentRedemptionRepository.save(redemption), false);
    }

    private boolean isFeatureAlreadyActivated(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            JobPosting targetJob,
            ReferralCampaignEntity targetCampaign
    ) {
        if (redemption.getPromotionId() != null) {
            return jobPromotionRepository.findById(redemption.getPromotionId())
                    .map(p -> p.getStatus() == JobPromotionStatus.ACTIVE || p.getStatus() == JobPromotionStatus.SCHEDULED)
                    .orElse(false);
        }
        if (redemption.getOperationType() == RecruitmentCreditFeatureOperationType.RECRUITMENT_CAMPAIGN_VISIBILITY_BOOST
                && targetCampaign != null) {
            return redemption.getRedemptionReference().equals(targetCampaign.getLastCreditRedemptionRef());
        }
        if (redemption.getOperationType() == RecruitmentCreditFeatureOperationType.CAMPAIGN_JOB_PRIORITY_BOOST
                && redemption.getTargetCampaignJobId() != null) {
            return referralCampaignJobRepository.findById(redemption.getTargetCampaignJobId())
                    .map(a -> redemption.getRedemptionReference().equals(a.getLastCreditRedemptionRef()))
                    .orElse(false);
        }
        return false;
    }

    // =========================================================================
    // VALIDATION, AUTHORIZATION & PRICING HELPERS
    // =========================================================================

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication is required for recruitment feature credit operations");
        }
        return principal;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.SUPER_ADMIN;
    }

    private void verifyCompanyMemberAccess(UserPrincipal principal, Long companyId, boolean requireSpendPermission) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("Access denied: user is not an active member of company #" + companyId);
        }
        CompanyRole role = memberOpt.get().getRole();
        if (requireSpendPermission) {
            if (role != CompanyRole.COMPANY_OWNER
                    && role != CompanyRole.COMPANY_ADMIN
                    && role != CompanyRole.RECRUITER) {
                throw new UnauthorizedException("Access denied: company role " + role
                        + " is not authorized to spend company Hirr Credits on recruitment features");
            }
        }
    }

    private void verifyAccountAndTargetAuthorization(
            UserPrincipal principal,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            boolean requireSpendPermission
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            if (companyId == null) {
                throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED",
                        "companyId is required when using a COMPANY_CREDIT_ACCOUNT");
            }
            verifyCompanyMemberAccess(principal, companyId, requireSpendPermission);
        } else if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (ownerUserId == null) {
                throw new ReferralDomainException("ERR_OWNER_USER_ID_REQUIRED",
                        "ownerUserId is required when using an INDIVIDUAL_CREDIT_ACCOUNT");
            }
            if (!isPlatformAdmin(principal) && !Objects.equals(principal.getId(), ownerUserId)) {
                throw new UnauthorizedException("Access denied: cannot use another user's individual credit account");
            }
        } else {
            throw new ReferralDomainException("ERR_UNSUPPORTED_ACCOUNT_TYPE",
                    "Account type " + accountType + " is not supported for recruitment feature redemptions");
        }
    }

    private JobPosting verifyAndLoadAuthorizedJob(
            UserPrincipal principal,
            Long jobId,
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId
    ) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        validateJobTenantAndOwnerBoundary(principal, job, isCompanyScope, ownerUserId, companyId);
        return job;
    }

    private JobPosting verifyAndLockAuthorizedJob(
            UserPrincipal principal,
            Long jobId,
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId
    ) {
        JobPosting job = jobPostingRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        validateJobTenantAndOwnerBoundary(principal, job, isCompanyScope, ownerUserId, companyId);
        return job;
    }

    private void validateJobTenantAndOwnerBoundary(
            UserPrincipal principal,
            JobPosting job,
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId
    ) {
        if (isCompanyScope) {
            if (job.getCompanyId() == null || !Objects.equals(job.getCompanyId(), companyId)) {
                throw new UnauthorizedException("Access denied: job #" + job.getId()
                        + " does not belong to company #" + companyId);
            }
        } else {
            if (job.getCompanyId() != null) {
                throw new ReferralDomainException("ERR_ACCOUNT_SCOPE_MISMATCH",
                        "Company job #" + job.getId() + " cannot be promoted using an individual credit account");
            }
            if (!isPlatformAdmin(principal) && !Objects.equals(job.getUserId(), ownerUserId)) {
                throw new UnauthorizedException("Access denied: you do not own job posting #" + job.getId());
            }
        }
    }

    private ReferralCampaignEntity verifyAndLoadAuthorizedCampaign(Long campaignId, Long companyId) {
        if (companyId == null) {
            throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED",
                    "companyId is required for recruitment campaign operations");
        }
        ReferralCampaignEntity campaign = referralCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with id: " + campaignId));
        if (!Objects.equals(campaign.getCompanyId(), companyId)) {
            throw new UnauthorizedException("Access denied: campaign #" + campaignId
                    + " does not belong to company #" + companyId);
        }
        return campaign;
    }

    private void validateJobLifecycleForPromotion(
            JobPosting job,
            RecruitmentCreditFeatureOperationType opType,
            boolean allowExtensionIfAlreadyFeatured,
            List<String> violations
    ) {
        String status = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "UNKNOWN";
        if (!"ACTIVE".equals(status)) {
            violations.add("ERR_JOB_NOT_ACTIVE: Job #" + job.getId() + " has status '" + status
                    + "'. Only ACTIVE published jobs can be featured or promoted");
        }
        if (job.getApprovalStatus() != null && !"APPROVED".equalsIgnoreCase(job.getApprovalStatus())) {
            violations.add("ERR_JOB_NOT_APPROVED: Job #" + job.getId() + " moderation status is '"
                    + job.getApprovalStatus() + "' (must be APPROVED)");
        }
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(LocalDateTime.now())) {
            violations.add("ERR_JOB_EXPIRED: Job #" + job.getId() + " expired at " + job.getExpiresAt());
        }

        Optional<JobPromotion> activePromoOpt = jobPromotionRepository.findFirstByJobIdAndStatus(job.getId(), JobPromotionStatus.ACTIVE);
        if (opType == RecruitmentCreditFeatureOperationType.EXTEND_FEATURED_JOB_DURATION) {
            if (activePromoOpt.isEmpty()) {
                violations.add("ERR_JOB_NOT_CURRENTLY_FEATURED: Job #" + job.getId()
                        + " does not have an active featured promotion to extend");
            }
        } else if (opType.getPromotionTier() != null) {
            if (activePromoOpt.isPresent() && !allowExtensionIfAlreadyFeatured) {
                violations.add("ERR_JOB_ALREADY_FEATURED: Job #" + job.getId()
                        + " already has an active promotion (#" + activePromoOpt.get().getId()
                        + ") running until " + activePromoOpt.get().getExpiresAt());
            }
        }
    }

    private void validateCampaignLifecycleForPromotion(
            ReferralCampaignEntity campaign,
            JobPosting targetJob,
            RecruitmentCreditFeatureOperationType opType,
            List<String> violations
    ) {
        ReferralCampaignStatus st = campaign.getStatus();
        if (st == null || st.isTerminal() || st == ReferralCampaignStatus.SUSPENDED || st == ReferralCampaignStatus.DRAFT || st == ReferralCampaignStatus.PENDING_APPROVAL) {
            violations.add("ERR_CAMPAIGN_STATUS_INELIGIBLE: Campaign #" + campaign.getId()
                    + " is in status " + st + ". Campaign must be ACTIVE, SCHEDULED, or APPROVED to receive a visibility boost");
        }
        if (campaign.getEndDate() != null && campaign.getEndDate().isBefore(LocalDateTime.now())) {
            violations.add("ERR_CAMPAIGN_EXPIRED: Campaign #" + campaign.getId() + " ended at " + campaign.getEndDate());
        }
        if (opType == RecruitmentCreditFeatureOperationType.CAMPAIGN_JOB_PRIORITY_BOOST && targetJob != null) {
            Optional<ReferralCampaignJobEntity> assocOpt = referralCampaignJobRepository
                    .findByCompanyIdAndCampaignIdAndJobId(campaign.getCompanyId(), campaign.getId(), targetJob.getId());
            if (assocOpt.isEmpty() || assocOpt.get().getStatus() != ReferralCampaignJobStatus.ACTIVE) {
                violations.add("ERR_CAMPAIGN_JOB_ASSOCIATION_INACTIVE: Job #" + targetJob.getId()
                        + " is not actively associated with campaign #" + campaign.getId());
            }
        }
    }

    private CreditPricingDecisionDto evaluatePricingDecision(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            String activePlanCode,
            int quantity,
            BigDecimal availableCredits,
            boolean persistQuote,
            Authentication authentication
    ) {
        try {
            CalculateCreditPriceRequest priceReq = CalculateCreditPriceRequest.builder()
                    .accountType(accountType)
                    .ownerUserId(ownerUserId)
                    .companyId(companyId)
                    .featureType(opType.getFeatureType())
                    .featureCode(featureCode)
                    .currentSubscriptionPlanCode(activePlanCode)
                    .quantity(quantity)
                    .availableCreditsOverride(availableCredits)
                    .persistDecisionQuote(persistQuote)
                    .build();
            return pricingPolicyService.calculateRedemptionPrice(priceReq, authentication);
        } catch (Exception ex) {
            log.debug("Pricing evaluation returned exception for featureCode={}: {}", featureCode, ex.getMessage());
            return null;
        }
    }

    private CreditPricingDecisionDto resolveOrCalculateAuthoritativePricingDecision(
            SubmitRecruitmentFeatureCreditRequest request,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            String activePlanCode,
            int requestedQty,
            BigDecimal availableCredits,
            Authentication authentication
    ) {
        if (request.getPricingDecisionReference() != null && !request.getPricingDecisionReference().isBlank()) {
            CreditPricingDecisionDto existingQuote = pricingPolicyService.getPricingDecisionByReference(
                    request.getPricingDecisionReference().trim(), authentication
            );
            if (existingQuote.getFeatureType() != opType.getFeatureType()
                    || !existingQuote.getFeatureCode().equalsIgnoreCase(featureCode)
                    || !Objects.equals(existingQuote.getCompanyId(), companyId)
                    || !Objects.equals(existingQuote.getOwnerUserId(), ownerUserId)
                    || !Objects.equals(existingQuote.getQuantity(), requestedQty)) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_MISMATCH",
                        "Pricing decision quote " + request.getPricingDecisionReference()
                                + " does not match the requested recruitment feature, account, or quantity");
            }
            return existingQuote;
        }

        CreditPricingDecisionDto decision = evaluatePricingDecision(
                accountType, ownerUserId, companyId, opType, featureCode,
                activePlanCode, requestedQty, availableCredits, true, authentication
        );
        if (decision == null) {
            throw new ReferralDomainException("ERR_PRICING_POLICY_NOT_CONFIGURED",
                    "No active credit pricing policy found for recruitment feature " + featureCode);
        }
        return decision;
    }

    private Optional<HirrCreditAccountPositionEntity> resolveWallet(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && companyId != null) {
            return accountPositionRepository.findByAccountTypeAndCompanyId(accountType, companyId);
        }
        if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT && ownerUserId != null) {
            return accountPositionRepository.findByAccountTypeAndOwnerUserId(accountType, ownerUserId);
        }
        return Optional.empty();
    }

    private HirrCreditAccountPositionEntity resolveAndLockWallet(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && companyId != null) {
            return accountPositionRepository.findWithLockByAccountTypeAndCompanyId(accountType, companyId)
                    .orElseThrow(() -> new ReferralDomainException("ERR_COMPANY_WALLET_NOT_FOUND",
                            "No company Hirr Credits wallet found for company #" + companyId));
        }
        if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT && ownerUserId != null) {
            return accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(accountType, ownerUserId)
                    .orElseThrow(() -> new ReferralDomainException("ERR_INDIVIDUAL_WALLET_NOT_FOUND",
                            "No individual Hirr Credits wallet found for user #" + ownerUserId));
        }
        throw new ReferralDomainException("ERR_WALLET_RESOLUTION_FAILED", "Unable to resolve credit wallet");
    }

    private String resolveActiveSubscriptionPlanCode(boolean isCompanyScope, Long ownerUserId, Long companyId) {
        Optional<SubscriptionEntity> subOpt = isCompanyScope && companyId != null
                ? subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)
                : (ownerUserId != null
                ? subscriptionRepository.findByUserIdAndStatus(ownerUserId, SubscriptionStatus.ACTIVE)
                : Optional.empty());
        if (subOpt.isPresent() && subOpt.get().getPlanId() != null) {
            return subscriptionPlanRepository.findById(subOpt.get().getPlanId())
                    .map(SubscriptionPlanEntity::getCode)
                    .orElse("ACTIVE_PLAN");
        }
        return "FREE";
    }

    private int countAvailableAddonUnits(
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType
    ) {
        return findMatchingActiveAddonPurchases(isCompanyScope, ownerUserId, companyId, opType)
                .stream()
                .mapToInt(p -> p.getRemainingCredits() != null ? p.getRemainingCredits() : 0)
                .sum();
    }

    private Optional<AddonPurchaseEntity> findFirstAvailableAddonPurchase(
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType
    ) {
        return findMatchingActiveAddonPurchases(isCompanyScope, ownerUserId, companyId, opType)
                .stream()
                .findFirst();
    }

    private List<AddonPurchaseEntity> findMatchingActiveAddonPurchases(
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType
    ) {
        Long targetAccountId = isCompanyScope ? companyId : ownerUserId;
        if (targetAccountId == null) {
            return Collections.emptyList();
        }
        com.hyrrapp.modules.billing.entity.PlanAudience audience = isCompanyScope
                ? com.hyrrapp.modules.billing.entity.PlanAudience.COMPANY
                : com.hyrrapp.modules.billing.entity.PlanAudience.INDIVIDUAL_USER;

        LocalDateTime now = LocalDateTime.now();
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository
                .findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(targetAccountId, audience, 0);
        List<AddonPurchaseEntity> matching = new ArrayList<>();
        for (AddonPurchaseEntity p : purchases) {
            if (!"ACTIVE".equalsIgnoreCase(p.getPurchaseStatus())) continue;
            if (p.getRemainingCredits() == null || p.getRemainingCredits() <= 0) continue;
            if (p.getExpiresAt() != null && !p.getExpiresAt().isAfter(now)) continue;

            String code = p.getAddonCode() != null ? p.getAddonCode().toUpperCase() : "";
            if (opType.getPromotionTier() != null || opType == RecruitmentCreditFeatureOperationType.EXTEND_FEATURED_JOB_DURATION) {
                if (code.contains("FEATURED") || code.contains("PROMO") || code.contains("JOB_BOOST")) {
                    matching.add(p);
                }
            } else if (code.contains("CAMPAIGN") || code.contains("BOOST")) {
                matching.add(p);
            }
        }
        return matching;
    }

    private void safelyReleaseReservation(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            String reason,
            Authentication authentication
    ) {
        if (redemption.getReservationReference() == null) {
            return;
        }
        try {
            CreditReservationDto res = reservationService.getReservationByReference(redemption.getReservationReference(), authentication);
            if (res.getReservationState() == CreditReservationState.RESERVED) {
                reservationService.releaseReservation(ReleaseCreditReservationRequest.builder()
                        .reservationReference(redemption.getReservationReference())
                        .releaseReason(reason)
                        .idempotencyKey("REC-FEAT-REL-" + redemption.getRedemptionReference())
                        .correlationId(redemption.getCorrelationId())
                        .build(), authentication);
            }
        } catch (Exception ex) {
            log.error("Failed to release credit reservation {} for recruitment redemption {}: {}",
                    redemption.getReservationReference(), redemption.getRedemptionReference(), ex.getMessage());
            redemption.setReconciliationRequired(true);
            redemption.setReconciliationNotes("Reservation release failed: " + ex.getMessage());
        }
    }

    private void verifyRedemptionRecordOwnership(
            UserPrincipal principal,
            HirrCreditRecruitmentFeatureRedemptionEntity entity
    ) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (entity.getCompanyId() != null) {
            verifyCompanyMemberAccess(principal, entity.getCompanyId(), false);
        } else if (entity.getOwnerUserId() != null && !Objects.equals(entity.getOwnerUserId(), principal.getId())) {
            throw new UnauthorizedException("Access denied to recruitment feature redemption " + entity.getRedemptionReference());
        }
    }

    private RecruitmentCreditFeatureOperationType resolveOperationType(String raw) {
        String normalized = raw.trim().toUpperCase();
        for (RecruitmentCreditFeatureOperationType t : RecruitmentCreditFeatureOperationType.values()) {
            if (t.name().equalsIgnoreCase(normalized) || t.getDefaultFeatureCode().equalsIgnoreCase(normalized)) {
                return t;
            }
        }
        throw new ReferralDomainException("ERR_UNSUPPORTED_RECRUITMENT_OPERATION_TYPE",
                "Unsupported recruitment credit feature operation type: " + raw);
    }

    private String buildRequestFingerprint(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RecruitmentCreditFeatureOperationType opType,
            String featureCode,
            Long targetJobId,
            Long targetCampaignId,
            int quantity
    ) {
        String raw = String.format("%s|%s|%s|%s|%s|%s|%s|%d",
                accountType.name(),
                ownerUserId != null ? ownerUserId : "NONE",
                companyId != null ? companyId : "NONE",
                opType.name(),
                featureCode,
                targetJobId != null ? targetJobId : "NONE",
                targetCampaignId != null ? targetCampaignId : "NONE",
                quantity);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return raw;
        }
    }

    private void recordAudit(
            HirrCreditRecruitmentFeatureRedemptionEntity redemption,
            UserPrincipal principal,
            String action,
            String previousState,
            String newState,
            String reason
    ) {
        try {
            HirrCreditDomainAuditLogEntity logEntity = HirrCreditDomainAuditLogEntity.builder()
                    .auditReference("AUD-RF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                    .entityType("HIRR_CREDIT_RECRUITMENT_FEATURE_REDEMPTION")
                    .entityId(redemption.getId() != null ? redemption.getId() : 0L)
                    .companyId(redemption.getCompanyId())
                    .actorUserId(principal != null ? principal.getId() : redemption.getInitiatedByUserId())
                    .actorRole(principal != null && principal.getRole() != null ? principal.getRole().name() : "USER")
                    .action(action)
                    .previousState(previousState)
                    .newState(newState)
                    .reason(reason)
                    .correlationId(redemption.getCorrelationId())
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception ex) {
            log.warn("Non-fatal error saving recruitment feature credit audit log: {}", ex.getMessage());
        }
    }

    private void evictSearchCaches() {
        if (jobSearchService != null) {
            try {
                jobSearchService.evictSearchCache();
            } catch (Exception ex) {
                log.debug("Search cache eviction skipped: {}", ex.getMessage());
            }
        }
    }

    private RecruitmentFeatureCreditResultDto toResultDto(
            HirrCreditRecruitmentFeatureRedemptionEntity e,
            boolean idempotentReplay
    ) {
        BigDecimal remainingCredits = null;
        if (e.getAccountPositionId() != null) {
            remainingCredits = accountPositionRepository.findById(e.getAccountPositionId())
                    .map(HirrCreditAccountPositionEntity::getAvailableCredits)
                    .orElse(null);
        }

        String jobTitle = null;
        Boolean jobFeatured = null;
        if (e.getTargetJobId() != null) {
            Optional<JobPosting> jobOpt = jobPostingRepository.findById(e.getTargetJobId());
            if (jobOpt.isPresent()) {
                jobTitle = jobOpt.get().getTitle();
                jobFeatured = jobOpt.get().getIsFeatured();
            }
        }

        String campaignCode = null;
        if (e.getTargetCampaignId() != null) {
            campaignCode = referralCampaignRepository.findById(e.getTargetCampaignId())
                    .map(ReferralCampaignEntity::getCampaignCode)
                    .orElse(null);
        }

        return RecruitmentFeatureCreditResultDto.builder()
                .id(e.getId())
                .redemptionReference(e.getRedemptionReference())
                .operationType(e.getOperationType())
                .operationDisplayName(e.getOperationType() != null ? e.getOperationType().getDisplayName() : null)
                .featureType(e.getFeatureType())
                .featureCode(e.getFeatureCode())
                .billingMode(e.getBillingMode())
                .redemptionStatus(e.getRedemptionStatus())
                .activationStatus(e.getActivationStatus())
                .companyId(e.getCompanyId())
                .ownerUserId(e.getOwnerUserId())
                .accountType(e.getAccountType())
                .walletReference(e.getWalletReference())
                .targetJobId(e.getTargetJobId())
                .targetJobTitle(jobTitle)
                .jobFeaturedActive(jobFeatured)
                .targetCampaignId(e.getTargetCampaignId())
                .targetCampaignCode(campaignCode)
                .targetCampaignJobId(e.getTargetCampaignJobId())
                .promotionId(e.getPromotionId())
                .promotionTier(e.getPromotionTier())
                .addonPurchaseId(e.getAddonPurchaseId())
                .subscriptionPlanCode(e.getSubscriptionPlanCode())
                .requestedQuantity(e.getRequestedQuantity())
                .grantedDurationDays(e.getGrantedDurationDays())
                .priorityBoostDelta(e.getPriorityBoostDelta())
                .extensionApplied(Boolean.TRUE.equals(e.getExtensionApplied()))
                .previousExpiresAt(e.getPreviousExpiresAt())
                .effectiveFrom(e.getEffectiveFrom())
                .expiresAt(e.getExpiresAt())
                .pricingDecisionReference(e.getPricingDecisionReference())
                .pricingPolicyCode(e.getPricingPolicyCode())
                .pricingPolicyVersion(e.getPricingPolicyVersion())
                .unitCreditPrice(e.getUnitCreditPrice())
                .discountCredits(e.getDiscountCredits())
                .creditsRequired(e.getCreditsRequired())
                .creditsReserved(e.getCreditsReserved())
                .creditsConsumed(e.getCreditsConsumed())
                .remainingAvailableCredits(remainingCredits)
                .reservationReference(e.getReservationReference())
                .consumptionLedgerTxRef(e.getConsumptionLedgerTxRef())
                .reversalLedgerTxRef(e.getReversalLedgerTxRef())
                .idempotentReplay(idempotentReplay)
                .reconciliationRequired(Boolean.TRUE.equals(e.getReconciliationRequired()))
                .failureCode(e.getFailureCode())
                .failureReason(e.getFailureReason())
                .activatedAt(e.getActivatedAt())
                .completedAt(e.getCompletedAt())
                .cancelledAt(e.getCancelledAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

