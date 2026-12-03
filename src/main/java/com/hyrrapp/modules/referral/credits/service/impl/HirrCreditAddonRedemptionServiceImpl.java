package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.AddonProductRepository;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAddonRedemptionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAddonRedemptionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditAddonRedemptionService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditAddonRedemptionServiceImpl implements HirrCreditAddonRedemptionService {

    private final HirrCreditAddonRedemptionRepository addonRedemptionRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final HirrCreditPricingPolicyService pricingPolicyService;
    private final HirrCreditReservationService reservationService;
    private final AddonProductRepository addonProductRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionEntitlementRepository subscriptionEntitlementRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService recruitmentEntitlementEvaluationService;

    // =========================================================================
    // 1. LIST ELIGIBLE REDEEMABLE ADD-ONS (Sections 4 & 11)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<CreditRedeemableAddonDto> listRedeemableAddons(Long companyId, Authentication authentication) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        boolean isCompanyScope = companyId != null;
        if (isCompanyScope) {
            assertCanViewCompanyAddonRedemption(principal, companyId);
        }

        PlanAudience targetAudience = isCompanyScope ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER;
        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : principal.getId();

        Optional<HirrCreditAccountPositionEntity> walletOpt = resolveWallet(accountType, ownerUserId, companyId);
        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        Optional<SubscriptionEntity> existingSubOpt = resolveExistingActiveSubscription(isCompanyScope, ownerUserId, companyId);
        SubscriptionEntity existingSub = existingSubOpt.orElse(null);
        SubscriptionPlanEntity currentPlan = existingSub != null
                ? subscriptionPlanRepository.findById(existingSub.getPlanId()).orElse(null)
                : null;

        List<AddonProductEntity> activeAddons = addonProductRepository.findByAudienceAndStatus(
                targetAudience, PlanStatus.ACTIVE
        );

        RedeemableFeatureType featureType = isCompanyScope
                ? RedeemableFeatureType.COMPANY_ADD_ON_ENTITLEMENT
                : RedeemableFeatureType.ADD_ON_ENTITLEMENT;

        List<CreditRedeemableAddonDto> results = new ArrayList<>();
        for (AddonProductEntity addon : activeAddons) {
            CreditPricingDecisionDto decision = evaluateAddonPricingDecision(
                    accountType, ownerUserId, companyId, featureType, addon.getCode(),
                    currentPlan != null ? currentPlan.getCode() : null, 1, availableCredits, false, authentication
            );

            List<String> reasons = new ArrayList<>();
            boolean creditRedemptionEnabled = decision != null
                    && !"NO_ACTIVE_PRICING_POLICY".equals(decision.getEligibilityDecisionCode());

            if (!creditRedemptionEnabled) {
                reasons.add("Credit redemption is not configured for add-on " + addon.getCode());
            } else if (!decision.isEligible() && decision.getRejectionReasons() != null) {
                reasons.addAll(decision.getRejectionReasons());
            }

            if (Boolean.TRUE.equals(addon.getRequiresActiveSubscription()) && existingSub == null) {
                reasons.add("ERR_ADDON_REQUIRES_ACTIVE_SUBSCRIPTION: Add-on " + addon.getCode() + " requires an active subscription plan");
            }

            String resolvedFeatureCode = resolveAddonFeatureCode(addon);
            if (Boolean.FALSE.equals(addon.getAllowStacking()) && hasActiveNonStackableAddonEntitlement(existingSub, resolvedFeatureCode)) {
                reasons.add("ERR_ADDON_ALREADY_ACTIVE_NON_STACKABLE: Non-stackable add-on entitlement " + resolvedFeatureCode + " is already active");
            }

            BigDecimal unitCreditsReq = (decision != null && creditRedemptionEnabled)
                    ? decision.getTotalCreditRequirement()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal discount = (decision != null && creditRedemptionEnabled)
                    ? decision.getDiscountCreditAmount()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            boolean sufficient = creditRedemptionEnabled && availableCredits.compareTo(unitCreditsReq) >= 0;

            results.add(CreditRedeemableAddonDto.builder()
                    .addonId(addon.getId())
                    .addonCode(addon.getCode())
                    .addonName(addon.getName())
                    .description(addon.getDescription())
                    .category(addon.getCategory())
                    .audience(addon.getAudience())
                    .billingType(addon.getBillingType())
                    .featureCode(resolvedFeatureCode)
                    .entitlementValueType(addon.getEntitlementValueType() != null ? addon.getEntitlementValueType() : EntitlementValueType.NUMERIC)
                    .quantityUnitsPerPack(addon.getQuantityUnits() != null ? addon.getQuantityUnits() : 1)
                    .requiresActiveSubscription(Boolean.TRUE.equals(addon.getRequiresActiveSubscription()))
                    .allowStacking(!Boolean.FALSE.equals(addon.getAllowStacking()))
                    .maxQuantityPerRedemption(addon.getMaxQuantityPerRedemption() != null ? addon.getMaxQuantityPerRedemption() : 10)
                    .defaultDurationDays(addon.getDefaultDurationDays())
                    .requiredAccountType(accountType)
                    .creditRedemptionEnabled(creditRedemptionEnabled)
                    .eligibleForAccount(creditRedemptionEnabled && reasons.isEmpty())
                    .unitCreditsRequired(unitCreditsReq)
                    .discountCredits(discount)
                    .availableCreditsInWallet(availableCredits)
                    .sufficientCreditsForSinglePack(sufficient)
                    .pricingPolicyCode(decision != null ? decision.getPolicyCode() : null)
                    .pricingPolicyVersion(decision != null ? decision.getPolicyVersion() : null)
                    .ineligibilityReasons(reasons)
                    .build());
        }

        return results;
    }

    // =========================================================================
    // 2. PREVIEW & VALIDATE ADD-ON CREDIT REDEMPTION (Sections 4, 5, 8, 11)
    // =========================================================================

    @Override
    @Transactional
    public AddonCreditRedemptionPreviewDto previewAddonRedemption(
            PreviewAddonCreditRedemptionRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null) {
            throw new ReferralDomainException("ERR_INVALID_PREVIEW_REQUEST", "Add-on preview request cannot be null");
        }

        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT;
        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());
        Long companyId = isCompanyScope ? request.getCompanyId() : null;

        verifyAccountAuthorizationForRedemption(principal, accountType, ownerUserId, companyId);

        AddonProductEntity addon = resolveAddon(request.getAddonId(), request.getAddonCode());
        int requestedQty = request.getQuantity() != null ? request.getQuantity() : 1;
        List<String> violations = new ArrayList<>();

        validateAddonEligibilityAndQuantity(addon, isCompanyScope, accountType, requestedQty, violations);

        Optional<SubscriptionEntity> existingSubOpt = resolveExistingActiveSubscription(isCompanyScope, ownerUserId, companyId);
        SubscriptionEntity existingSub = existingSubOpt.orElse(null);
        SubscriptionPlanEntity existingPlan = existingSub != null
                ? subscriptionPlanRepository.findById(existingSub.getPlanId()).orElse(null)
                : null;

        if (Boolean.TRUE.equals(addon.getRequiresActiveSubscription()) && existingSub == null) {
            violations.add("ERR_ADDON_REQUIRES_ACTIVE_SUBSCRIPTION: Add-on " + addon.getCode() + " requires an active subscription");
        }

        String featureCode = resolveAddonFeatureCode(addon);
        if (Boolean.FALSE.equals(addon.getAllowStacking()) && hasActiveNonStackableAddonEntitlement(existingSub, featureCode)) {
            violations.add("ERR_ADDON_ALREADY_ACTIVE_NON_STACKABLE: Non-stackable add-on entitlement " + featureCode + " is already active");
        }

        Optional<HirrCreditAccountPositionEntity> walletOpt = resolveWallet(accountType, ownerUserId, companyId);
        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        String walletRef = walletOpt.map(HirrCreditAccountPositionEntity::getAccountReference).orElse(null);

        if (walletOpt.isEmpty()) {
            violations.add("ERR_WALLET_NOT_FOUND: No Hirr Credits wallet found for account");
        } else if (Boolean.TRUE.equals(walletOpt.get().getFrozenForFraud())
                || walletOpt.get().getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            violations.add("ERR_WALLET_INACTIVE_OR_FROZEN: Wallet " + walletRef + " is not active or is frozen under fraud review");
        }

        RedeemableFeatureType featureType = isCompanyScope
                ? RedeemableFeatureType.COMPANY_ADD_ON_ENTITLEMENT
                : RedeemableFeatureType.ADD_ON_ENTITLEMENT;

        CreditPricingDecisionDto pricingDecision = evaluateAddonPricingDecision(
                accountType, ownerUserId, companyId, featureType, addon.getCode(),
                existingPlan != null ? existingPlan.getCode() : null, requestedQty, availableCredits, true, authentication
        );

        if (pricingDecision == null || !pricingDecision.isEligible()) {
            if (pricingDecision != null && pricingDecision.getRejectionReasons() != null) {
                violations.addAll(pricingDecision.getRejectionReasons());
            } else {
                violations.add("ERR_PRICING_DECISION_UNAVAILABLE: No active pricing policy available for add-on " + addon.getCode());
            }
        }

        BigDecimal totalReq = pricingDecision != null ? pricingDecision.getTotalCreditRequirement() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal unitPrice = pricingDecision != null ? pricingDecision.getUnitCreditPrice() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = pricingDecision != null ? pricingDecision.getDiscountCreditAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        int unitsPerPack = addon.getQuantityUnits() != null && addon.getQuantityUnits() > 0 ? addon.getQuantityUnits() : 1;
        int policyEntUnits = pricingDecision != null && pricingDecision.getEntitlementQuantityGranted() != null && pricingDecision.getEntitlementQuantityGranted() > 1
                ? pricingDecision.getEntitlementQuantityGranted()
                : unitsPerPack;
        int grantedUnits = policyEntUnits * requestedQty;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = calculateAddonExpiration(now, addon,
                pricingDecision != null ? pricingDecision.getEntitlementDurationDays() : null, existingSub);

        boolean eligible = violations.isEmpty() && pricingDecision != null && pricingDecision.isEligible();
        String decisionCode = eligible
                ? "ADDON_REDEMPTION_ELIGIBLE"
                : (pricingDecision != null && !pricingDecision.isEligible()
                ? pricingDecision.getEligibilityDecisionCode()
                : "ADDON_REDEMPTION_INELIGIBLE");

        return AddonCreditRedemptionPreviewDto.builder()
                .eligible(eligible)
                .decisionCode(decisionCode)
                .addonId(addon.getId())
                .addonCode(addon.getCode())
                .addonName(addon.getName())
                .addonAudience(addon.getAudience())
                .billingType(addon.getBillingType())
                .featureCode(featureCode)
                .entitlementValueType(addon.getEntitlementValueType() != null ? addon.getEntitlementValueType() : EntitlementValueType.NUMERIC)
                .requestedQuantity(requestedQty)
                .grantedUnits(grantedUnits)
                .relatedSubscriptionId(existingSub != null ? existingSub.getId() : null)
                .activeSubscriptionPlanCode(existingPlan != null ? existingPlan.getCode() : null)
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .walletReference(walletRef)
                .availableCredits(availableCredits)
                .unitCreditPrice(unitPrice)
                .discountCreditAmount(discount)
                .totalCreditsRequired(totalReq)
                .projectedAvailableCreditsAfter(eligible ? availableCredits.subtract(totalReq) : availableCredits)
                .pricingDecisionReference(pricingDecision != null ? pricingDecision.getDecisionReference() : null)
                .pricingPolicyCode(pricingDecision != null ? pricingDecision.getPolicyCode() : null)
                .pricingPolicyVersion(pricingDecision != null ? pricingDecision.getPolicyVersion() : null)
                .pricingScopeResolved(pricingDecision != null ? pricingDecision.getScopeResolved() : null)
                .quoteExpiresAt(pricingDecision != null ? pricingDecision.getExpiresAt() : null)
                .projectedEffectiveFrom(now)
                .projectedExpiresAt(expiresAt)
                .violations(violations)
                .build();
    }

    // =========================================================================
    // 3. EXECUTE ADD-ON CREDIT REDEMPTION (Sections 6, 7, 8, 9, 10)
    // =========================================================================

    @Override
    @Transactional
    public AddonCreditRedemptionResultDto redeemAddon(
            SubmitAddonCreditRedemptionRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("ERR_IDEMPOTENCY_KEY_REQUIRED",
                    "idempotencyKey is required for add-on credit redemption");
        }

        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT;
        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());
        Long companyId = isCompanyScope ? request.getCompanyId() : null;

        verifyAccountAuthorizationForRedemption(principal, accountType, ownerUserId, companyId);

        AddonProductEntity addon = resolveAddon(request.getAddonId(), request.getAddonCode());
        int requestedQty = request.getQuantity() != null ? request.getQuantity() : 1;

        String idemKey = request.getIdempotencyKey().trim();
        String fingerprint = buildRequestFingerprint(accountType, ownerUserId, companyId, addon.getCode(), requestedQty);

        // 1. Idempotency & Replay Check
        Optional<HirrCreditAddonRedemptionEntity> existingRedemptionOpt =
                addonRedemptionRepository.findWithLockByIdempotencyKey(idemKey);
        if (existingRedemptionOpt.isPresent()) {
            HirrCreditAddonRedemptionEntity existing = existingRedemptionOpt.get();
            verifyRedemptionRecordOwnership(principal, existing);
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ReferralDomainException("ERR_IDEMPOTENCY_PARAMETER_MISMATCH",
                        "Idempotency key '" + idemKey + "' was already used with different add-on redemption parameters");
            }
            if (existing.getRedemptionStatus() == AddonRedemptionStatus.COMPLETED) {
                log.info("Idempotent replay for completed add-on credit redemption ref={}", existing.getRedemptionReference());
                return toRedemptionResultDto(existing, true);
            }
            return retryOrRecoverInternal(existing, principal, authentication);
        }

        // 2. Validate Add-On Eligibility, Quantity, Subscription Prerequisite, and Stacking
        List<String> violations = new ArrayList<>();
        validateAddonEligibilityAndQuantity(addon, isCompanyScope, accountType, requestedQty, violations);

        Optional<SubscriptionEntity> existingSubOpt = resolveExistingActiveSubscription(isCompanyScope, ownerUserId, companyId);
        SubscriptionEntity existingSub = existingSubOpt.orElse(null);
        SubscriptionPlanEntity existingPlan = existingSub != null
                ? subscriptionPlanRepository.findById(existingSub.getPlanId()).orElse(null)
                : null;

        if (Boolean.TRUE.equals(addon.getRequiresActiveSubscription()) && existingSub == null) {
            violations.add("ERR_ADDON_REQUIRES_ACTIVE_SUBSCRIPTION: Add-on " + addon.getCode() + " requires an active subscription");
        }

        String featureCode = resolveAddonFeatureCode(addon);
        if (Boolean.FALSE.equals(addon.getAllowStacking()) && hasActiveNonStackableAddonEntitlement(existingSub, featureCode)) {
            violations.add("ERR_ADDON_ALREADY_ACTIVE_NON_STACKABLE: Non-stackable add-on entitlement " + featureCode + " is already active");
        }

        if (!violations.isEmpty()) {
            throw new ReferralDomainException("ERR_ADDON_REDEMPTION_INELIGIBLE", String.join("; ", violations));
        }

        // 3. Resolve & Lock Wallet
        HirrCreditAccountPositionEntity wallet = resolveAndLockWallet(accountType, ownerUserId, companyId);
        if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) || wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("ERR_CREDIT_ACCOUNT_FROZEN",
                    "Credit wallet " + wallet.getAccountReference() + " is frozen or inactive and cannot redeem add-ons");
        }

        // 4. Resolve Authoritative Pricing Decision (Module 65)
        RedeemableFeatureType featureType = isCompanyScope
                ? RedeemableFeatureType.COMPANY_ADD_ON_ENTITLEMENT
                : RedeemableFeatureType.ADD_ON_ENTITLEMENT;

        CreditPricingDecisionDto pricingDecision = resolveOrCalculateAuthoritativePricingDecision(
                request, accountType, ownerUserId, companyId, featureType, addon,
                existingPlan != null ? existingPlan.getCode() : null, requestedQty, wallet.getAvailableCredits(), authentication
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
            throw new ReferralDomainException("ERR_ADDON_REDEMPTION_INELIGIBLE",
                    "Add-on credit redemption rejected by pricing policy (" + pricingDecision.getEligibilityDecisionCode()
                            + "): " + String.join("; ", pricingDecision.getRejectionReasons()));
        }

        int unitsPerPack = addon.getQuantityUnits() != null && addon.getQuantityUnits() > 0 ? addon.getQuantityUnits() : 1;
        int policyEntUnits = pricingDecision.getEntitlementQuantityGranted() != null && pricingDecision.getEntitlementQuantityGranted() > 1
                ? pricingDecision.getEntitlementQuantityGranted()
                : unitsPerPack;
        int grantedUnits = policyEntUnits * requestedQty;

        // 5. Create Persistent Redemption Record & Reserve Credits via Module 64
        String redemptionRef = "CARED-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        ReserveCreditsFromPricingDecisionRequest reserveReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference(pricingDecision.getDecisionReference())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .businessOperationType("ADDON_REDEMPTION")
                .businessOperationReference(redemptionRef)
                .reservationNotes("Add-on redemption " + redemptionRef + " for " + addon.getCode() + " (qty=" + requestedQty + ")")
                .clientAssertedCreditAmount(pricingDecision.getTotalCreditRequirement())
                .idempotencyKey("ADDON-RES-" + idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        CreditReservationDto reservation = pricingPolicyService.reserveCreditsForPricingDecision(reserveReq, authentication);

        HirrCreditAddonRedemptionEntity redemption = HirrCreditAddonRedemptionEntity.builder()
                .redemptionReference(redemptionRef)
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .relatedSubscriptionId(existingSub != null ? existingSub.getId() : null)
                .addonId(addon.getId())
                .addonCode(addon.getCode())
                .addonName(addon.getName())
                .addonAudience(addon.getAudience())
                .featureCode(featureCode)
                .requestedQuantity(requestedQty)
                .grantedUnits(grantedUnits)
                .pricingDecisionReference(pricingDecision.getDecisionReference())
                .pricingPolicyCode(pricingDecision.getPolicyCode() != null ? pricingDecision.getPolicyCode() : "DEFAULT")
                .pricingPolicyVersion(pricingDecision.getPolicyVersion() != null ? pricingDecision.getPolicyVersion() : 1)
                .unitCreditPrice(pricingDecision.getUnitCreditPrice() != null ? pricingDecision.getUnitCreditPrice() : BigDecimal.ZERO)
                .discountCredits(pricingDecision.getDiscountCreditAmount() != null ? pricingDecision.getDiscountCreditAmount() : BigDecimal.ZERO)
                .creditsRequired(pricingDecision.getTotalCreditRequirement())
                .reservationReference(reservation.getReservationReference())
                .redemptionStatus(AddonRedemptionStatus.CREDITS_RESERVED)
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .requestedByUserId(principal.getId())
                .build();

        redemption = addonRedemptionRepository.save(redemption);
        recordAudit(redemption, principal, "ADDON_CREDITS_RESERVED", AddonRedemptionStatus.REQUESTED.name(),
                AddonRedemptionStatus.CREDITS_RESERVED.name(),
                "Reserved " + redemption.getCreditsRequired() + " credits (" + reservation.getReservationReference()
                        + ") for add-on " + addon.getCode() + " x" + requestedQty);

        // 6. Execute Add-On Purchase Creation, Entitlement Activation & Credit Consumption
        return completeActivationAndConsumption(redemption, addon, existingSub, pricingDecision.getEntitlementDurationDays(), principal, authentication);
    }

    // =========================================================================
    // 4. RETRIEVE, LIST, RETRY/RECOVER & CANCEL REDEMPTIONS (Sections 10 & 11)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public AddonCreditRedemptionResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditAddonRedemptionEntity entity = addonRedemptionRepository
                .findByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Add-on credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, entity);
        return toRedemptionResultDto(entity, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddonCreditRedemptionResultDto> listAccountRedemptions(
            Long companyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        List<HirrCreditAddonRedemptionEntity> list;
        if (companyId != null) {
            assertCanViewCompanyAddonRedemption(principal, companyId);
            list = addonRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        } else {
            list = addonRedemptionRepository.findByOwnerUserIdOrderByCreatedAtDesc(principal.getId());
        }
        return list.stream()
                .map(e -> toRedemptionResultDto(e, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AddonCreditRedemptionResultDto retryOrRecoverRedemption(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditAddonRedemptionEntity redemption = addonRedemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Add-on credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, redemption);
        return retryOrRecoverInternal(redemption, principal, authentication);
    }

    @Override
    @Transactional
    public AddonCreditRedemptionResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditAddonRedemptionEntity redemption = addonRedemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Add-on credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, redemption);

        if (redemption.getRedemptionStatus() == AddonRedemptionStatus.COMPLETED) {
            throw new ReferralDomainException("ERR_CANNOT_CANCEL_COMPLETED_REDEMPTION",
                    "Completed add-on redemption " + redemptionReference + " cannot be cancelled as an in-flight hold");
        }
        if (redemption.getRedemptionStatus() == AddonRedemptionStatus.CANCELLED) {
            return toRedemptionResultDto(redemption, true);
        }

        String prevStatus = redemption.getRedemptionStatus().name();
        if (redemption.getReservationReference() != null && redemption.getConsumptionTxReference() == null) {
            CreditReservationDto res = reservationService.getReservationByReference(redemption.getReservationReference(), authentication);
            if (res.getReservationState() == CreditReservationState.RESERVED) {
                reservationService.releaseReservation(ReleaseCreditReservationRequest.builder()
                        .reservationReference(redemption.getReservationReference())
                        .releaseReason(reason != null ? reason : "Add-on redemption cancelled by user")
                        .idempotencyKey("ADDON-REL-CANCEL-" + redemption.getRedemptionReference())
                        .build(), authentication);
            }
        }

        redemption.setRedemptionStatus(AddonRedemptionStatus.CANCELLED);
        redemption.setFailureCode("CANCELLED_BY_CALLER");
        redemption.setFailureReason(reason != null ? reason : "Cancelled before completion");
        HirrCreditAddonRedemptionEntity saved = addonRedemptionRepository.save(redemption);

        recordAudit(saved, principal, "CANCEL_ADDON_REDEMPTION", prevStatus,
                AddonRedemptionStatus.CANCELLED.name(), saved.getFailureReason());

        return toRedemptionResultDto(saved, false);
    }

    // =========================================================================
    // INTERNAL WORKFLOW & RECOVERY ENGINE
    // =========================================================================

    private AddonCreditRedemptionResultDto completeActivationAndConsumption(
            HirrCreditAddonRedemptionEntity redemption,
            AddonProductEntity addon,
            SubscriptionEntity existingSub,
            Integer policyDurationDays,
            UserPrincipal principal,
            Authentication authentication
    ) {
        String prevStatus = redemption.getRedemptionStatus().name();
        redemption.setRedemptionStatus(AddonRedemptionStatus.ACTIVATION_PENDING);
        redemption = addonRedemptionRepository.save(redemption);

        AddonPurchaseEntity savedPurchase = null;
        SubscriptionEntitlementEntity savedEntitlement = null;
        boolean newlyCreatedEntitlement = false;
        Long previousEntitlementNumericValue = null;

        try {
            if (addon.getStatus() != PlanStatus.ACTIVE) {
                throw new ReferralDomainException("ERR_ADDON_INACTIVE_AT_ACTIVATION",
                        "Add-on " + addon.getCode() + " became inactive prior to activation");
            }

            BillingAccountEntity billingAccount = resolveOrProvisionBillingAccount(
                    redemption.getAccountType(), redemption.getOwnerUserId(), redemption.getCompanyId(), principal
            );
            if (billingAccount.getStatus() != BillingAccountStatus.ACTIVE) {
                throw new ReferralDomainException("ERR_BILLING_ACCOUNT_SUSPENDED",
                        "Billing account " + billingAccount.getAccountNumber() + " is not active (" + billingAccount.getStatus() + ")");
            }
            redemption.setBillingAccountId(billingAccount.getId());

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime expiresAt = calculateAddonExpiration(now, addon, policyDurationDays, existingSub);

            // 1. Idempotently create or retrieve AddonPurchaseEntity
            Optional<AddonPurchaseEntity> existingPurchaseOpt = addonPurchaseRepository
                    .findByRedemptionReference(redemption.getRedemptionReference());
            if (existingPurchaseOpt.isPresent()) {
                savedPurchase = existingPurchaseOpt.get();
            } else {
                AddonPurchaseEntity purchase = AddonPurchaseEntity.builder()
                        .accountId(billingAccount.getId())
                        .billingAccountId(billingAccount.getId())
                        .subscriptionId(existingSub != null ? existingSub.getId() : null)
                        .audience(addon.getAudience())
                        .addonId(addon.getId())
                        .addonCode(addon.getCode())
                        .purchasedQuantity(redemption.getRequestedQuantity())
                        .totalCredits(redemption.getGrantedUnits())
                        .remainingCredits(redemption.getGrantedUnits())
                        .expiresAt(expiresAt)
                        .redemptionReference(redemption.getRedemptionReference())
                        .purchaseStatus("ACTIVE")
                        .build();
                savedPurchase = addonPurchaseRepository.save(purchase);
            }

            // 2. Provision or stack SubscriptionEntitlementEntity (EntitlementSource.ADDON) when subscription exists
            if (existingSub != null) {
                Optional<SubscriptionEntitlementEntity> existingEntOpt = subscriptionEntitlementRepository
                        .findBySubscriptionIdAndFeatureCodeAndSource(
                                existingSub.getId(), redemption.getFeatureCode(), EntitlementSource.ADDON
                        );

                EntitlementValueType valType = addon.getEntitlementValueType() != null
                        ? addon.getEntitlementValueType()
                        : EntitlementValueType.NUMERIC;

                if (existingEntOpt.isPresent()) {
                    SubscriptionEntitlementEntity ent = existingEntOpt.get();
                    if (!redemption.getRedemptionReference().equals(ent.getProvisionedOperationRef())) {
                        previousEntitlementNumericValue = ent.getNumericValue();
                        if (valType == EntitlementValueType.BOOLEAN) {
                            ent.setBooleanValue(true);
                        } else {
                            long baseUnits = (ent.isCurrentlyEffective() && ent.getNumericValue() != null && !Boolean.FALSE.equals(addon.getAllowStacking()))
                                    ? ent.getNumericValue()
                                    : 0L;
                            ent.setNumericValue(baseUnits + redemption.getGrantedUnits());
                        }
                        ent.setEffectiveFrom(now);
                        if (expiresAt != null && (ent.getEffectiveTo() == null || expiresAt.isAfter(ent.getEffectiveTo()))) {
                            ent.setEffectiveTo(expiresAt);
                        }
                        ent.setStatus(EntitlementStatus.ACTIVE);
                        ent.setProvisionedOperationRef(redemption.getRedemptionReference());
                        savedEntitlement = subscriptionEntitlementRepository.save(ent);
                    } else {
                        savedEntitlement = ent;
                    }
                } else {
                    newlyCreatedEntitlement = true;
                    SubscriptionEntitlementEntity newEnt = SubscriptionEntitlementEntity.builder()
                            .subscriptionId(existingSub.getId())
                            .billingAccountId(billingAccount.getId())
                            .planId(existingSub.getPlanId())
                            .planVersionId(existingSub.getPlanVersionId())
                            .featureCode(redemption.getFeatureCode())
                            .featureName(addon.getName())
                            .valueType(valType)
                            .booleanValue(valType == EntitlementValueType.BOOLEAN ? Boolean.TRUE : null)
                            .numericValue(valType != EntitlementValueType.BOOLEAN ? Long.valueOf(redemption.getGrantedUnits()) : null)
                            .source(EntitlementSource.ADDON)
                            .effectiveFrom(now)
                            .effectiveTo(expiresAt)
                            .status(EntitlementStatus.ACTIVE)
                            .provisionedOperationRef(redemption.getRedemptionReference())
                            .build();
                    savedEntitlement = subscriptionEntitlementRepository.save(newEnt);
                }

                if (savedEntitlement != null) {
                    savedPurchase.setProvisionedEntitlementId(savedEntitlement.getId());
                    addonPurchaseRepository.save(savedPurchase);
                    redemption.setActivatedEntitlementId(savedEntitlement.getId());
                }
            }

            redemption.setAddonPurchaseId(savedPurchase.getId());
            redemption.setEntitlementSource(EntitlementSource.ADDON);
            redemption.setEffectiveFrom(now);
            redemption.setExpiresAt(expiresAt);

            invalidateEntitlementCaches(billingAccount.getId(), redemption.getCompanyId(),
                    "Activated add-on " + addon.getCode() + " (" + redemption.getRedemptionReference() + ")");

        } catch (Exception activationEx) {
            log.warn("Add-on purchase or entitlement activation failed for redemptionRef={}; releasing reservation {}: {}",
                    redemption.getRedemptionReference(), redemption.getReservationReference(), activationEx.getMessage());
            safelyReleaseReservationOnActivationFailure(redemption, activationEx.getMessage(), authentication);

            redemption.setRedemptionStatus(AddonRedemptionStatus.FAILED);
            redemption.setFailureCode(activationEx instanceof ReferralDomainException rde && rde.getErrorCode() != null
                    ? rde.getErrorCode()
                    : "ADDON_ACTIVATION_FAILED");
            redemption.setFailureReason(activationEx.getMessage());
            HirrCreditAddonRedemptionEntity failedSaved = addonRedemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "ADDON_ACTIVATION_FAILED_RELEASED", prevStatus,
                    AddonRedemptionStatus.FAILED.name(),
                    "Add-on activation failed; released credit reservation " + redemption.getReservationReference() + ": " + activationEx.getMessage());

            return toRedemptionResultDto(failedSaved, false);
        }

        // Step 2: Consume Reserved Credits via Module 64
        try {
            ConsumeCreditReservationRequest consumeReq = ConsumeCreditReservationRequest.builder()
                    .reservationReference(redemption.getReservationReference())
                    .consumptionAmount(redemption.getCreditsRequired())
                    .businessOperationReference(redemption.getRedemptionReference())
                    .consumptionNotes("Consumed for add-on purchase #" + savedPurchase.getId() + " (" + addon.getCode() + " x" + redemption.getRequestedQuantity() + ")")
                    .idempotencyKey("ADDON-CONS-" + redemption.getIdempotencyKey())
                    .correlationId(redemption.getCorrelationId())
                    .build();

            CreditConsumptionResultDto consumption = reservationService.consumeReservation(consumeReq, authentication);
            redemption.setConsumptionTxReference(consumption.getConsumptionLedgerTxReference());
            redemption.setRedemptionStatus(AddonRedemptionStatus.COMPLETED);
            redemption.setFailureCode(null);
            redemption.setFailureReason(null);
            redemption.setCompletedAt(LocalDateTime.now());

            HirrCreditAddonRedemptionEntity completed = addonRedemptionRepository.save(redemption);
            recordAudit(completed, principal, "COMPLETE_ADDON_REDEMPTION",
                    AddonRedemptionStatus.ACTIVATION_PENDING.name(),
                    AddonRedemptionStatus.COMPLETED.name(),
                    "Completed add-on credit redemption " + completed.getRedemptionReference()
                            + "; addonPurchaseId=" + savedPurchase.getId()
                            + ", consumptionTx=" + completed.getConsumptionTxReference());

            return toRedemptionResultDto(completed, false);

        } catch (Exception consumeEx) {
            log.error("Credit consumption failed after add-on activation for redemptionRef={}: {}",
                    redemption.getRedemptionReference(), consumeEx.getMessage());

            // Roll back add-on purchase & entitlement so no unpaid add-on remains active!
            if (savedPurchase != null) {
                savedPurchase.setRemainingCredits(0);
                savedPurchase.setPurchaseStatus("REVOKED");
                addonPurchaseRepository.save(savedPurchase);
            }
            if (savedEntitlement != null) {
                if (newlyCreatedEntitlement) {
                    savedEntitlement.setStatus(EntitlementStatus.REVOKED);
                } else if (previousEntitlementNumericValue != null) {
                    savedEntitlement.setNumericValue(previousEntitlementNumericValue);
                }
                subscriptionEntitlementRepository.save(savedEntitlement);
            }
            invalidateEntitlementCaches(redemption.getBillingAccountId(), redemption.getCompanyId(),
                    "Revoked add-on after credit consumption failure (" + redemption.getRedemptionReference() + ")");

            redemption.setRedemptionStatus(AddonRedemptionStatus.FAILED);
            redemption.setFailureCode("CREDIT_CONSUMPTION_FAILED");
            redemption.setFailureReason(consumeEx.getMessage());
            HirrCreditAddonRedemptionEntity failedSaved = addonRedemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "ADDON_CONSUMPTION_FAILED",
                    AddonRedemptionStatus.ACTIVATION_PENDING.name(),
                    AddonRedemptionStatus.FAILED.name(),
                    "Credit consumption failed; add-on purchase & entitlement revoked: " + consumeEx.getMessage());

            throw new ReferralDomainException("ERR_CREDIT_CONSUMPTION_FAILED",
                    "Credit consumption failed for add-on redemption " + redemption.getRedemptionReference() + ": " + consumeEx.getMessage());
        }
    }

    private AddonCreditRedemptionResultDto retryOrRecoverInternal(
            HirrCreditAddonRedemptionEntity redemption,
            UserPrincipal principal,
            Authentication authentication
    ) {
        if (redemption.getRedemptionStatus() == AddonRedemptionStatus.COMPLETED
                || redemption.getRedemptionStatus() == AddonRedemptionStatus.COMPENSATED
                || redemption.getRedemptionStatus() == AddonRedemptionStatus.CANCELLED) {
            return toRedemptionResultDto(redemption, true);
        }

        redemption.setRetryCount(redemption.getRetryCount() + 1);

        // Case 1: Compensation pending (credits were consumed, but add-on was not activated or failed permanently)
        if (redemption.getRedemptionStatus() == AddonRedemptionStatus.COMPENSATION_PENDING
                && redemption.getConsumptionTxReference() != null) {
            CreditTransactionReversalDto reversal = reservationService.reverseTransaction(
                    ReverseCreditTransactionRequest.builder()
                            .originalTransactionReference(redemption.getConsumptionTxReference())
                            .reversalReasonType(CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE)
                            .reversalReasonNotes("Compensating refund for unactivated add-on redemption " + redemption.getRedemptionReference())
                            .idempotencyKey("ADDON-COMP-" + redemption.getRedemptionReference())
                            .correlationId(redemption.getCorrelationId())
                            .build(),
                    authentication
            );
            redemption.setCompensationTxReference(reversal.getCompensatingTransactionReference());
            redemption.setRedemptionStatus(AddonRedemptionStatus.COMPENSATED);
            HirrCreditAddonRedemptionEntity saved = addonRedemptionRepository.save(redemption);
            recordAudit(saved, principal, "COMPENSATE_ADDON_REDEMPTION",
                    AddonRedemptionStatus.COMPENSATION_PENDING.name(),
                    AddonRedemptionStatus.COMPENSATED.name(),
                    "Issued compensating credit refund " + reversal.getCompensatingTransactionReference());
            return toRedemptionResultDto(saved, false);
        }

        // Case 2: Credits were reserved (or previous attempt failed), check reservation state and resume activation
        Long targetAddonId = redemption.getAddonId();
        AddonProductEntity addon = addonProductRepository.findById(targetAddonId)
                .orElseThrow(() -> new ReferralNotFoundException("Add-on product not found: " + targetAddonId));

        CreditReservationDto currentRes = reservationService.getReservationByReference(
                redemption.getReservationReference(), authentication);

        if (currentRes.getReservationState() == CreditReservationState.RELEASED
                || currentRes.getReservationState() == CreditReservationState.EXPIRED) {
            RedeemableFeatureType featureType = redemption.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                    ? RedeemableFeatureType.COMPANY_ADD_ON_ENTITLEMENT
                    : RedeemableFeatureType.ADD_ON_ENTITLEMENT;
            CreateCreditReservationRequest reReserveReq = CreateCreditReservationRequest.builder()
                    .accountPositionId(redemption.getAccountPositionId())
                    .walletReference(redemption.getWalletReference())
                    .amount(redemption.getCreditsRequired())
                    .featureType(featureType)
                    .businessOperationType("ADDON_REDEMPTION")
                    .businessOperationReference(redemption.getRedemptionReference())
                    .reservationNotes("Retry reservation for add-on redemption " + redemption.getRedemptionReference())
                    .pricingDecisionReference(redemption.getPricingDecisionReference())
                    .pricingPolicyCode(redemption.getPricingPolicyCode())
                    .pricingPolicyVersion(redemption.getPricingPolicyVersion())
                    .idempotencyKey("ADDON-RES-RETRY-" + redemption.getRedemptionReference() + "-" + redemption.getRetryCount())
                    .correlationId(redemption.getCorrelationId())
                    .build();
            currentRes = reservationService.createReservation(reReserveReq, authentication);
            redemption.setReservationReference(currentRes.getReservationReference());
            redemption.setRedemptionStatus(AddonRedemptionStatus.CREDITS_RESERVED);
            redemption = addonRedemptionRepository.save(redemption);
        }

        Optional<SubscriptionEntity> existingSubOpt = redemption.getRelatedSubscriptionId() != null
                ? subscriptionRepository.findById(redemption.getRelatedSubscriptionId())
                : Optional.empty();

        return completeActivationAndConsumption(redemption, addon, existingSubOpt.orElse(null), null, principal, authentication);
    }

    private void safelyReleaseReservationOnActivationFailure(
            HirrCreditAddonRedemptionEntity redemption,
            String failureMessage,
            Authentication authentication
    ) {
        if (redemption.getReservationReference() == null) {
            return;
        }
        try {
            CreditReservationDto res = reservationService.getReservationByReference(
                    redemption.getReservationReference(), authentication);
            if (res.getReservationState() == CreditReservationState.RESERVED) {
                reservationService.releaseReservation(ReleaseCreditReservationRequest.builder()
                        .reservationReference(redemption.getReservationReference())
                        .releaseReason("Add-on activation failed: " + failureMessage)
                        .idempotencyKey("ADDON-REL-FAIL-" + redemption.getRedemptionReference() + "-" + redemption.getRetryCount())
                        .correlationId(redemption.getCorrelationId())
                        .build(), authentication);
            }
        } catch (Exception relEx) {
            log.error("Failed to release reservation {} after add-on activation error: {}",
                    redemption.getReservationReference(), relEx.getMessage());
        }
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private void validateAddonEligibilityAndQuantity(
            AddonProductEntity addon,
            boolean isCompanyScope,
            HirrCreditAccountType accountType,
            int requestedQty,
            List<String> violations
    ) {
        if (addon.getStatus() != PlanStatus.ACTIVE) {
            violations.add("ERR_ADDON_NOT_ACTIVE: Add-on " + addon.getCode() + " is not active (" + addon.getStatus() + ")");
        }
        if ((isCompanyScope && addon.getAudience() != PlanAudience.COMPANY)
                || (!isCompanyScope && addon.getAudience() != PlanAudience.INDIVIDUAL_USER)) {
            violations.add("ERR_ADDON_AUDIENCE_MISMATCH: Account type " + accountType
                    + " cannot redeem add-on " + addon.getCode() + " with audience " + addon.getAudience());
        }
        int maxAllowed = addon.getMaxQuantityPerRedemption() != null && addon.getMaxQuantityPerRedemption() > 0
                ? addon.getMaxQuantityPerRedemption()
                : 10;
        if (requestedQty < 1 || requestedQty > maxAllowed) {
            violations.add("ERR_ADDON_QUANTITY_INVALID: Requested quantity (" + requestedQty
                    + ") must be between 1 and " + maxAllowed + " for add-on " + addon.getCode());
        }
        if (Boolean.FALSE.equals(addon.getAllowStacking()) && requestedQty > 1) {
            violations.add("ERR_ADDON_NON_STACKABLE_MULTI_QUANTITY: Non-stackable add-on " + addon.getCode()
                    + " cannot be redeemed with quantity > 1");
        }
    }

    private boolean hasActiveNonStackableAddonEntitlement(SubscriptionEntity existingSub, String featureCode) {
        if (existingSub == null || featureCode == null) {
            return false;
        }
        return subscriptionEntitlementRepository
                .findBySubscriptionIdAndFeatureCodeAndSource(existingSub.getId(), featureCode, EntitlementSource.ADDON)
                .filter(SubscriptionEntitlementEntity::isCurrentlyEffective)
                .isPresent();
    }

    private String resolveAddonFeatureCode(AddonProductEntity addon) {
        if (addon.getFeatureCode() != null && !addon.getFeatureCode().isBlank()) {
            return addon.getFeatureCode().trim().toUpperCase();
        }
        return addon.getCode().trim().toUpperCase().replace("-", "_");
    }

    private LocalDateTime calculateAddonExpiration(
            LocalDateTime start,
            AddonProductEntity addon,
            Integer policyDurationDays,
            SubscriptionEntity existingSub
    ) {
        if (policyDurationDays != null && policyDurationDays > 0) {
            return start.plusDays(policyDurationDays);
        }
        if (addon.getDefaultDurationDays() != null && addon.getDefaultDurationDays() > 0) {
            return start.plusDays(addon.getDefaultDurationDays());
        }
        if (addon.getBillingType() != null && addon.getBillingType() != BillingInterval.ONE_TIME) {
            return switch (addon.getBillingType()) {
                case DAILY -> start.plusDays(1);
                case WEEKLY -> start.plusWeeks(1);
                case BIWEEKLY -> start.plusWeeks(2);
                case MONTHLY -> start.plusMonths(1);
                case QUARTERLY -> start.plusMonths(3);
                case SEMI_ANNUAL -> start.plusMonths(6);
                case ANNUAL -> start.plusYears(1);
                case BIENNIAL -> start.plusYears(2);
                default -> start.plusDays(30);
            };
        }
        if (existingSub != null && existingSub.getEffectiveCurrentPeriodEnd() != null
                && existingSub.getEffectiveCurrentPeriodEnd().isAfter(start)) {
            return existingSub.getEffectiveCurrentPeriodEnd();
        }
        return start.plusDays(30);
    }

    private CreditPricingDecisionDto resolveOrCalculateAuthoritativePricingDecision(
            SubmitAddonCreditRedemptionRequest request,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RedeemableFeatureType featureType,
            AddonProductEntity addon,
            String currentPlanCode,
            int requestedQty,
            BigDecimal availableCredits,
            Authentication authentication
    ) {
        if (request.getPricingDecisionReference() != null && !request.getPricingDecisionReference().isBlank()) {
            CreditPricingDecisionDto existingDec = pricingPolicyService.getPricingDecisionByReference(
                    request.getPricingDecisionReference().trim(), authentication);

            if (!existingDec.getFeatureCode().equalsIgnoreCase(addon.getCode())) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_PRODUCT_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " was issued for "
                                + existingDec.getFeatureCode() + ", not " + addon.getCode());
            }
            if (existingDec.getAccountType() != accountType
                    || !Objects.equals(existingDec.getOwnerUserId(), ownerUserId)
                    || !Objects.equals(existingDec.getCompanyId(), companyId)) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_TENANT_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " does not belong to the target account/tenant");
            }
            if (existingDec.getQuantity() != null && existingDec.getQuantity() != requestedQty) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_QUANTITY_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " was issued for quantity "
                                + existingDec.getQuantity() + ", not " + requestedQty);
            }
            return existingDec;
        }

        return evaluateAddonPricingDecision(
                accountType, ownerUserId, companyId, featureType, addon.getCode(),
                currentPlanCode, requestedQty, availableCredits, true, authentication
        );
    }

    private CreditPricingDecisionDto evaluateAddonPricingDecision(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RedeemableFeatureType featureType,
            String addonCode,
            String currentSubscriptionPlanCode,
            int quantity,
            BigDecimal availableCredits,
            boolean persistQuote,
            Authentication authentication
    ) {
        CalculateCreditPriceRequest calcReq = CalculateCreditPriceRequest.builder()
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .featureType(featureType)
                .featureCode(addonCode)
                .currentSubscriptionPlanCode(currentSubscriptionPlanCode)
                .quantity(quantity)
                .availableCreditsOverride(availableCredits)
                .persistDecisionQuote(persistQuote)
                .build();

        return pricingPolicyService.calculateRedemptionPrice(calcReq, authentication);
    }

    private AddonProductEntity resolveAddon(Long addonId, String addonCode) {
        if (addonId != null) {
            return addonProductRepository.findById(addonId)
                    .orElseThrow(() -> new ReferralNotFoundException("Add-on product not found for id: " + addonId));
        }
        if (addonCode != null && !addonCode.isBlank()) {
            return addonProductRepository.findByCodeIgnoreCase(addonCode.trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Add-on product not found for code: " + addonCode));
        }
        throw new ReferralDomainException("ERR_ADDON_IDENTIFIER_REQUIRED",
                "Either addonId or addonCode is required for add-on credit redemption");
    }

    private Optional<SubscriptionEntity> resolveExistingActiveSubscription(
            boolean isCompanyScope,
            Long ownerUserId,
            Long companyId
    ) {
        if (isCompanyScope && companyId != null) {
            List<SubscriptionEntity> subs = subscriptionRepository.findActiveSubscriptionsByCompanyId(companyId);
            return subs != null && !subs.isEmpty() ? Optional.of(subs.getFirst()) : Optional.empty();
        }
        if (!isCompanyScope && ownerUserId != null) {
            List<SubscriptionEntity> subs = subscriptionRepository.findActiveSubscriptionsByUserId(ownerUserId);
            return subs != null && !subs.isEmpty() ? Optional.of(subs.getFirst()) : Optional.empty();
        }
        return Optional.empty();
    }

    private Optional<HirrCreditAccountPositionEntity> resolveWallet(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && companyId != null) {
            return accountPositionRepository.findByAccountTypeAndCompanyId(
                    HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId);
        }
        if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT && ownerUserId != null) {
            return accountPositionRepository.findByAccountTypeAndOwnerUserId(
                    HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, ownerUserId);
        }
        return Optional.empty();
    }

    private HirrCreditAccountPositionEntity resolveAndLockWallet(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && companyId != null) {
            return accountPositionRepository.findWithLockByAccountTypeAndCompanyId(
                            HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId)
                    .orElseThrow(() -> new ReferralNotFoundException("Company Hirr Credits wallet not found for companyId=" + companyId));
        }
        return accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                        HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, ownerUserId)
                .orElseThrow(() -> new ReferralNotFoundException("Individual Hirr Credits wallet not found for userId=" + ownerUserId));
    }

    private BillingAccountEntity resolveOrProvisionBillingAccount(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            UserPrincipal principal
    ) {
        if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                    .orElseGet(() -> billingAccountRepository.save(BillingAccountEntity.builder()
                            .accountNumber("BA-CMP-" + companyId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                            .accountType(BillingAccountType.COMPANY)
                            .companyId(companyId)
                            .billingName("Company #" + companyId)
                            .billingEmail(principal.getEmail() != null ? principal.getEmail() : "billing@company" + companyId + ".com")
                            .currency("INR")
                            .status(BillingAccountStatus.ACTIVE)
                            .createdBy(principal.getEmail() != null ? principal.getEmail() : "system")
                            .build()));
        }
        return billingAccountRepository.findByUserIdAndAccountType(ownerUserId, BillingAccountType.INDIVIDUAL)
                .orElseGet(() -> billingAccountRepository.save(BillingAccountEntity.builder()
                        .accountNumber("BA-IND-" + ownerUserId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                        .accountType(BillingAccountType.INDIVIDUAL)
                        .userId(ownerUserId)
                        .billingName(principal.getEmail() != null ? principal.getEmail() : "User #" + ownerUserId)
                        .billingEmail(principal.getEmail() != null ? principal.getEmail() : "user" + ownerUserId + "@hirrapp.com")
                        .currency("INR")
                        .status(BillingAccountStatus.ACTIVE)
                        .createdBy(principal.getEmail() != null ? principal.getEmail() : "system")
                        .build()));
    }

    private void invalidateEntitlementCaches(Long billingAccountId, Long companyId, String reason) {
        if (subscriptionCacheService != null && billingAccountId != null) {
            subscriptionCacheService.invalidateEntitlements(billingAccountId, reason, "addon-redemption-engine");
        }
        if (recruitmentEntitlementEvaluationService != null && companyId != null) {
            recruitmentEntitlementEvaluationService.invalidateTenantCache(companyId);
        }
    }

    private String buildRequestFingerprint(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            String addonCode,
            int quantity
    ) {
        return accountType.name()
                + ":" + (ownerUserId != null ? ownerUserId : "NULL")
                + ":" + (companyId != null ? companyId : "NULL")
                + ":" + addonCode.trim().toUpperCase()
                + ":" + quantity;
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication is required for add-on credit redemption operations");
        }
        return principal;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.SUPER_ADMIN;
    }

    private void verifyAccountAuthorizationForRedemption(
            UserPrincipal principal,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (ownerUserId == null) {
                throw new ReferralDomainException("ERR_OWNER_USER_ID_REQUIRED", "ownerUserId is required for individual add-on redemption");
            }
            if (!principal.getId().equals(ownerUserId) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied: Cannot redeem add-ons using another user's credit wallet");
            }
        } else if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            if (companyId == null) {
                throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED", "companyId is required for company add-on redemption");
            }
            if (isPlatformAdmin(principal)) {
                return;
            }
            Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
            if (member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE
                    || (member.get().getRole() != CompanyRole.COMPANY_OWNER && member.get().getRole() != CompanyRole.COMPANY_ADMIN)) {
                throw new UnauthorizedException("Access denied: Only active COMPANY_OWNER or COMPANY_ADMIN of company "
                        + companyId + " can redeem company add-ons");
            }
        }
    }

    private void verifyRedemptionRecordOwnership(
            UserPrincipal principal,
            HirrCreditAddonRedemptionEntity redemption
    ) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (redemption.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(redemption.getOwnerUserId())) {
                throw new UnauthorizedException("Access denied to add-on credit redemption " + redemption.getRedemptionReference());
            }
        } else if (redemption.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            assertCanViewCompanyAddonRedemption(principal, redemption.getCompanyId());
        }
    }

    private void assertCanViewCompanyAddonRedemption(UserPrincipal principal, Long companyId) {
        if (companyId == null || isPlatformAdmin(principal)) {
            return;
        }
        boolean activeMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!activeMember) {
            throw new UnauthorizedException("Access denied: Caller is not an active member of company " + companyId);
        }
    }

    private void recordAudit(
            HirrCreditAddonRedemptionEntity redemption,
            UserPrincipal principal,
            String action,
            String previousState,
            String newState,
            String reason
    ) {
        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCDA-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .entityType("HIRR_CREDIT_ADDON_REDEMPTION")
                .entityId(redemption.getId())
                .companyId(redemption.getCompanyId())
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole(principal != null && principal.getRole() != null ? principal.getRole().name() : "SYSTEM")
                .action(action)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .correlationId(redemption.getCorrelationId())
                .build();
        auditLogRepository.save(audit);
    }

    private AddonCreditRedemptionResultDto toRedemptionResultDto(
            HirrCreditAddonRedemptionEntity e,
            boolean idempotentReplay
    ) {
        BigDecimal remainingAvail = resolveWallet(e.getAccountType(), e.getOwnerUserId(), e.getCompanyId())
                .map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(null);

        return AddonCreditRedemptionResultDto.builder()
                .id(e.getId())
                .redemptionReference(e.getRedemptionReference())
                .redemptionStatus(e.getRedemptionStatus())
                .accountType(e.getAccountType())
                .ownerUserId(e.getOwnerUserId())
                .companyId(e.getCompanyId())
                .walletReference(e.getWalletReference())
                .billingAccountId(e.getBillingAccountId())
                .relatedSubscriptionId(e.getRelatedSubscriptionId())
                .addonId(e.getAddonId())
                .addonCode(e.getAddonCode())
                .addonName(e.getAddonName())
                .addonAudience(e.getAddonAudience())
                .featureCode(e.getFeatureCode())
                .requestedQuantity(e.getRequestedQuantity())
                .grantedUnits(e.getGrantedUnits())
                .pricingDecisionReference(e.getPricingDecisionReference())
                .pricingPolicyCode(e.getPricingPolicyCode())
                .pricingPolicyVersion(e.getPricingPolicyVersion())
                .unitCreditPrice(e.getUnitCreditPrice())
                .discountCredits(e.getDiscountCredits())
                .creditsRequired(e.getCreditsRequired())
                .remainingAvailableCredits(remainingAvail)
                .reservationReference(e.getReservationReference())
                .consumptionTxReference(e.getConsumptionTxReference())
                .compensationTxReference(e.getCompensationTxReference())
                .addonPurchaseId(e.getAddonPurchaseId())
                .activatedEntitlementId(e.getActivatedEntitlementId())
                .entitlementSource(e.getEntitlementSource())
                .effectiveFrom(e.getEffectiveFrom())
                .expiresAt(e.getExpiresAt())
                .failureCode(e.getFailureCode())
                .failureReason(e.getFailureReason())
                .retryCount(e.getRetryCount())
                .idempotencyKey(e.getIdempotencyKey())
                .idempotentReplay(idempotentReplay)
                .createdAt(e.getCreatedAt())
                .completedAt(e.getCompletedAt())
                .build();
    }
}

