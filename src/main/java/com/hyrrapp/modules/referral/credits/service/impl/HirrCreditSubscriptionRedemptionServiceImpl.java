package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.lifecycle.LifecycleEventType;
import com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleEventEntity;
import com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleEventRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditSubscriptionRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditSubscriptionRedemptionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditSubscriptionRedemptionService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class HirrCreditSubscriptionRedemptionServiceImpl implements HirrCreditSubscriptionRedemptionService {

    private final HirrCreditSubscriptionRedemptionRepository redemptionRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final HirrCreditPricingPolicyService pricingPolicyService;
    private final HirrCreditReservationService reservationService;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionEntitlementRepository subscriptionEntitlementRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementProvisioningService entitlementProvisioningService;
    private final SubscriptionLifecycleEventRepository lifecycleEventRepository;
    private final CompanyMemberRepository companyMemberRepository;

    // =========================================================================
    // 1. LIST ELIGIBLE REDEEMABLE SUBSCRIPTION PLANS (Section 4 & 11)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<CreditRedeemableSubscriptionPlanDto> listRedeemableSubscriptionPlans(
            Long companyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        boolean isCompanyScope = companyId != null;
        if (isCompanyScope) {
            assertCanViewCompanySubscriptionRedemption(principal, companyId);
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
        SubscriptionPlanEntity currentPlan = existingSubOpt
                .flatMap(sub -> subscriptionPlanRepository.findById(sub.getPlanId()))
                .orElse(null);

        List<SubscriptionPlanEntity> activePlans = subscriptionPlanRepository.findByAudienceAndStatus(
                targetAudience, PlanStatus.ACTIVE
        );

        List<CreditRedeemableSubscriptionPlanDto> results = new ArrayList<>();
        for (SubscriptionPlanEntity plan : activePlans) {
            SubscriptionRedemptionOperationType recommendedOp = determineRecommendedOperation(plan, existingSubOpt.orElse(null), currentPlan);
            RedeemableFeatureType featureType = resolveFeatureType(targetAudience, recommendedOp);

            CreditPricingDecisionDto decision = evaluatePricingDecisionWithFallback(
                    accountType, ownerUserId, companyId, featureType, targetAudience, plan.getCode(),
                    currentPlan != null ? currentPlan.getCode() : null, availableCredits, false, authentication
            );

            List<String> reasons = new ArrayList<>();
            boolean creditRedemptionEnabled = decision != null
                    && !"NO_ACTIVE_PRICING_POLICY".equals(decision.getEligibilityDecisionCode());

            if (!creditRedemptionEnabled) {
                reasons.add("Credit redemption is not configured for plan " + plan.getCode());
            } else if (!decision.isEligible()) {
                reasons.addAll(decision.getRejectionReasons());
            }

            if (currentPlan != null && recommendedOp == SubscriptionRedemptionOperationType.UPGRADE
                    && plan.getPrice() != null && currentPlan.getPrice() != null
                    && plan.getPrice().compareTo(currentPlan.getPrice()) <= 0
                    && !plan.getId().equals(currentPlan.getId())) {
                reasons.add("ERR_CREDIT_REDEMPTION_DOWNGRADE_FORBIDDEN: Plan " + plan.getCode() + " is a lower or equal tier than current plan " + currentPlan.getCode());
            }

            BigDecimal creditsReq = (decision != null && creditRedemptionEnabled)
                    ? decision.getTotalCreditRequirement()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal discount = (decision != null && creditRedemptionEnabled)
                    ? decision.getDiscountCreditAmount()
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            boolean sufficient = creditRedemptionEnabled && availableCredits.compareTo(creditsReq) >= 0;

            results.add(CreditRedeemableSubscriptionPlanDto.builder()
                    .planId(plan.getId())
                    .planCode(plan.getCode())
                    .planName(plan.getName())
                    .description(plan.getDescription())
                    .audience(plan.getAudience())
                    .billingInterval(plan.getBillingInterval())
                    .activeVersionId(plan.getActiveVersionId())
                    .requiredAccountType(accountType)
                    .creditRedemptionEnabled(creditRedemptionEnabled)
                    .eligibleForAccount(creditRedemptionEnabled && reasons.isEmpty())
                    .creditsRequired(creditsReq)
                    .discountCredits(discount)
                    .availableCreditsInWallet(availableCredits)
                    .sufficientCredits(sufficient)
                    .pricingPolicyCode(decision != null ? decision.getPolicyCode() : null)
                    .pricingPolicyVersion(decision != null ? decision.getPolicyVersion() : null)
                    .recommendedOperationType(recommendedOp)
                    .ineligibilityReasons(reasons)
                    .build());
        }

        return results;
    }

    // =========================================================================
    // 2. PREVIEW & VALIDATE SUBSCRIPTION REDEMPTION (Sections 4, 5, 11)
    // =========================================================================

    @Override
    @Transactional
    public SubscriptionCreditRedemptionPreviewDto previewSubscriptionRedemption(
            PreviewSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null) {
            throw new ReferralDomainException("ERR_INVALID_PREVIEW_REQUEST", "Preview request cannot be null");
        }

        // Resolve authoritative ownership and tenant context
        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT;
        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());
        Long companyId = isCompanyScope ? request.getCompanyId() : null;

        verifyAccountAuthorizationForRedemption(principal, accountType, ownerUserId, companyId);

        SubscriptionPlanEntity plan = resolvePlan(request.getPlanId(), request.getPlanCode());
        List<String> violations = new ArrayList<>();

        // Validate plan status & audience compatibility
        if (plan.getStatus() != PlanStatus.ACTIVE) {
            violations.add("ERR_PLAN_NOT_ACTIVE: Subscription plan " + plan.getCode() + " is in status " + plan.getStatus());
        }
        if ((isCompanyScope && plan.getAudience() != PlanAudience.COMPANY)
                || (!isCompanyScope && plan.getAudience() != PlanAudience.INDIVIDUAL_USER)) {
            violations.add("ERR_PLAN_AUDIENCE_MISMATCH: Account type " + accountType + " cannot redeem plan with audience " + plan.getAudience());
        }

        // Check existing subscription compatibility
        Optional<SubscriptionEntity> existingSubOpt = resolveExistingActiveSubscription(isCompanyScope, ownerUserId, companyId);
        SubscriptionEntity existingSub = existingSubOpt.orElse(null);
        SubscriptionPlanEntity existingPlan = existingSub != null
                ? subscriptionPlanRepository.findById(existingSub.getPlanId()).orElse(null)
                : null;

        SubscriptionRedemptionOperationType opType = request.getOperationType() != null
                ? request.getOperationType()
                : determineRecommendedOperation(plan, existingSub, existingPlan);

        validateSubscriptionOperationCompatibility(opType, plan, existingSub, existingPlan, violations);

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

        // Resolve authoritative pricing decision via Module 65 (persisting quote for subsequent submission)
        RedeemableFeatureType featureType = resolveFeatureType(plan.getAudience(), opType);
        CreditPricingDecisionDto pricingDecision = evaluatePricingDecisionWithFallback(
                accountType, ownerUserId, companyId, featureType, plan.getAudience(), plan.getCode(),
                existingPlan != null ? existingPlan.getCode() : null, availableCredits, true, authentication
        );

        if (pricingDecision == null || !pricingDecision.isEligible()) {
            if (pricingDecision != null && pricingDecision.getRejectionReasons() != null) {
                violations.addAll(pricingDecision.getRejectionReasons());
            } else {
                violations.add("ERR_PRICING_DECISION_UNAVAILABLE: No active pricing policy available for plan " + plan.getCode());
            }
        }

        BigDecimal totalReq = pricingDecision != null ? pricingDecision.getTotalCreditRequirement() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal unitPrice = pricingDecision != null ? pricingDecision.getUnitCreditPrice() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = pricingDecision != null ? pricingDecision.getDiscountCreditAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodStart = (opType == SubscriptionRedemptionOperationType.RENEWAL
                && existingSub != null && existingSub.getEffectiveCurrentPeriodEnd() != null
                && existingSub.getEffectiveCurrentPeriodEnd().isAfter(now))
                ? existingSub.getEffectiveCurrentPeriodEnd()
                : now;
        LocalDateTime periodEnd = calculatePeriodEnd(periodStart, plan.getBillingInterval(),
                pricingDecision != null ? pricingDecision.getEntitlementDurationDays() : null);

        boolean eligible = violations.isEmpty() && pricingDecision != null && pricingDecision.isEligible();
        String decisionCode = eligible
                ? "SUBSCRIPTION_REDEMPTION_ELIGIBLE"
                : (pricingDecision != null && !pricingDecision.isEligible()
                ? pricingDecision.getEligibilityDecisionCode()
                : "SUBSCRIPTION_REDEMPTION_INELIGIBLE");

        return SubscriptionCreditRedemptionPreviewDto.builder()
                .eligible(eligible)
                .decisionCode(decisionCode)
                .planId(plan.getId())
                .planCode(plan.getCode())
                .planName(plan.getName())
                .planVersionId(plan.getActiveVersionId())
                .planAudience(plan.getAudience())
                .billingInterval(plan.getBillingInterval())
                .operationType(opType)
                .existingSubscriptionId(existingSub != null ? existingSub.getId() : null)
                .existingPlanCode(existingPlan != null ? existingPlan.getCode() : null)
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
                .projectedPeriodStart(periodStart)
                .projectedPeriodEnd(periodEnd)
                .violations(violations)
                .build();
    }

    // =========================================================================
    // 3. EXECUTE SUBSCRIPTION PLAN CREDIT REDEMPTION (Sections 6, 7, 8, 9, 10)
    // =========================================================================

    @Override
    @Transactional
    public SubscriptionCreditRedemptionResultDto redeemSubscriptionPlan(
            SubmitSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("ERR_IDEMPOTENCY_KEY_REQUIRED",
                    "idempotencyKey is required for subscription credit redemption");
        }

        boolean isCompanyScope = request.getCompanyId() != null
                || request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT;
        HirrCreditAccountType accountType = isCompanyScope
                ? HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT
                : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;
        Long ownerUserId = isCompanyScope ? null : (request.getOwnerUserId() != null ? request.getOwnerUserId() : principal.getId());
        Long companyId = isCompanyScope ? request.getCompanyId() : null;

        verifyAccountAuthorizationForRedemption(principal, accountType, ownerUserId, companyId);

        SubscriptionPlanEntity plan = resolvePlan(request.getPlanId(), request.getPlanCode());
        Optional<SubscriptionEntity> existingSubOpt = resolveExistingActiveSubscription(isCompanyScope, ownerUserId, companyId);
        SubscriptionEntity existingSub = existingSubOpt.orElse(null);
        SubscriptionPlanEntity existingPlan = existingSub != null
                ? subscriptionPlanRepository.findById(existingSub.getPlanId()).orElse(null)
                : null;

        SubscriptionRedemptionOperationType opType = request.getOperationType() != null
                ? request.getOperationType()
                : determineRecommendedOperation(plan, existingSub, existingPlan);

        String idemKey = request.getIdempotencyKey().trim();
        String fingerprint = buildRequestFingerprint(accountType, ownerUserId, companyId, plan.getCode(), opType);

        // 1. Idempotency & Replay Check
        Optional<HirrCreditSubscriptionRedemptionEntity> existingRedemptionOpt =
                redemptionRepository.findWithLockByIdempotencyKey(idemKey);
        if (existingRedemptionOpt.isPresent()) {
            HirrCreditSubscriptionRedemptionEntity existing = existingRedemptionOpt.get();
            verifyRedemptionRecordOwnership(principal, existing);
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ReferralDomainException("ERR_IDEMPOTENCY_PARAMETER_MISMATCH",
                        "Idempotency key '" + idemKey + "' was already used with different subscription redemption parameters");
            }
            if (existing.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPLETED) {
                log.info("Idempotent replay for completed subscription credit redemption ref={}", existing.getRedemptionReference());
                return toRedemptionResultDto(existing, true);
            }
            return retryOrRecoverInternal(existing, principal, authentication);
        }

        // 2. Plan & Subscription Eligibility Validation
        if (plan.getStatus() != PlanStatus.ACTIVE) {
            throw new ReferralDomainException("ERR_PLAN_NOT_ACTIVE",
                    "Subscription plan " + plan.getCode() + " is not active (" + plan.getStatus() + ")");
        }
        if ((isCompanyScope && plan.getAudience() != PlanAudience.COMPANY)
                || (!isCompanyScope && plan.getAudience() != PlanAudience.INDIVIDUAL_USER)) {
            throw new ReferralDomainException("ERR_PLAN_AUDIENCE_MISMATCH",
                    "Account type " + accountType + " cannot redeem plan " + plan.getCode() + " with audience " + plan.getAudience());
        }

        List<String> opViolations = new ArrayList<>();
        validateSubscriptionOperationCompatibility(opType, plan, existingSub, existingPlan, opViolations);
        if (!opViolations.isEmpty()) {
            throw new ReferralDomainException("ERR_SUBSCRIPTION_OPERATION_INELIGIBLE", String.join("; ", opViolations));
        }

        // 3. Resolve & Lock Wallet
        HirrCreditAccountPositionEntity wallet = resolveAndLockWallet(accountType, ownerUserId, companyId);
        if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) || wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("ERR_CREDIT_ACCOUNT_FROZEN",
                    "Credit wallet " + wallet.getAccountReference() + " is frozen or inactive and cannot redeem subscriptions");
        }

        // 4. Resolve Authoritative Pricing Decision (Module 65)
        RedeemableFeatureType featureType = resolveFeatureType(plan.getAudience(), opType);
        CreditPricingDecisionDto pricingDecision = resolveOrCalculateAuthoritativePricingDecision(
                request, accountType, ownerUserId, companyId, featureType, plan,
                existingPlan != null ? existingPlan.getCode() : null, wallet.getAvailableCredits(), authentication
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
            throw new ReferralDomainException("ERR_SUBSCRIPTION_REDEMPTION_INELIGIBLE",
                    "Subscription credit redemption rejected by pricing policy (" + pricingDecision.getEligibilityDecisionCode()
                            + "): " + String.join("; ", pricingDecision.getRejectionReasons()));
        }

        // 5. Create Persistent Redemption Record & Reserve Credits via Module 64
        String redemptionRef = "CSRED-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        ReserveCreditsFromPricingDecisionRequest reserveReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference(pricingDecision.getDecisionReference())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .businessOperationType("SUBSCRIPTION_" + opType.name())
                .businessOperationReference(redemptionRef)
                .reservationNotes("Subscription redemption " + redemptionRef + " for plan " + plan.getCode() + " (" + opType + ")")
                .clientAssertedCreditAmount(pricingDecision.getTotalCreditRequirement())
                .idempotencyKey("SUB-RES-" + idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        CreditReservationDto reservation = pricingPolicyService.reserveCreditsForPricingDecision(reserveReq, authentication);

        HirrCreditSubscriptionRedemptionEntity redemption = HirrCreditSubscriptionRedemptionEntity.builder()
                .redemptionReference(redemptionRef)
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .planId(plan.getId())
                .planCode(plan.getCode())
                .planName(plan.getName())
                .planVersionId(plan.getActiveVersionId())
                .planAudience(plan.getAudience())
                .billingInterval(plan.getBillingInterval())
                .operationType(opType)
                .existingSubscriptionId(existingSub != null ? existingSub.getId() : null)
                .pricingDecisionReference(pricingDecision.getDecisionReference())
                .pricingPolicyCode(pricingDecision.getPolicyCode() != null ? pricingDecision.getPolicyCode() : "DEFAULT")
                .pricingPolicyVersion(pricingDecision.getPolicyVersion() != null ? pricingDecision.getPolicyVersion() : 1)
                .creditsRequired(pricingDecision.getTotalCreditRequirement())
                .reservationReference(reservation.getReservationReference())
                .redemptionStatus(SubscriptionRedemptionStatus.CREDITS_RESERVED)
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .requestedByUserId(principal.getId())
                .build();

        redemption = redemptionRepository.save(redemption);
        recordAudit(redemption, principal, "CREDITS_RESERVED", SubscriptionRedemptionStatus.REQUESTED.name(),
                SubscriptionRedemptionStatus.CREDITS_RESERVED.name(),
                "Reserved " + redemption.getCreditsRequired() + " credits (" + reservation.getReservationReference()
                        + ") for plan " + plan.getCode());

        // 6. Execute Subscription Activation, Entitlement Provisioning & Credit Consumption
        return completeActivationAndConsumption(redemption, plan, existingSub, pricingDecision.getEntitlementDurationDays(), principal, authentication);
    }

    // =========================================================================
    // 4. RETRIEVE, LIST, RETRY/RECOVER & CANCEL REDEMPTIONS (Sections 10 & 11)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public SubscriptionCreditRedemptionResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditSubscriptionRedemptionEntity entity = redemptionRepository
                .findByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Subscription credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, entity);
        return toRedemptionResultDto(entity, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionCreditRedemptionResultDto> listAccountRedemptions(
            Long companyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        List<HirrCreditSubscriptionRedemptionEntity> list;
        if (companyId != null) {
            assertCanViewCompanySubscriptionRedemption(principal, companyId);
            list = redemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        } else {
            list = redemptionRepository.findByOwnerUserIdOrderByCreatedAtDesc(principal.getId());
        }
        return list.stream()
                .map(e -> toRedemptionResultDto(e, false))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SubscriptionCreditRedemptionResultDto retryOrRecoverRedemption(
            String redemptionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditSubscriptionRedemptionEntity redemption = redemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Subscription credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, redemption);
        return retryOrRecoverInternal(redemption, principal, authentication);
    }

    @Override
    @Transactional
    public SubscriptionCreditRedemptionResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditSubscriptionRedemptionEntity redemption = redemptionRepository
                .findWithLockByRedemptionReference(redemptionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Subscription credit redemption not found: " + redemptionReference));

        verifyRedemptionRecordOwnership(principal, redemption);

        if (redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPLETED) {
            throw new ReferralDomainException("ERR_CANNOT_CANCEL_COMPLETED_REDEMPTION",
                    "Completed subscription redemption " + redemptionReference + " cannot be cancelled as an in-flight hold");
        }
        if (redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.CANCELLED) {
            return toRedemptionResultDto(redemption, true);
        }

        String prevStatus = redemption.getRedemptionStatus().name();
        if (redemption.getReservationReference() != null && redemption.getConsumptionTxReference() == null) {
            CreditReservationDto res = reservationService.getReservationByReference(redemption.getReservationReference(), authentication);
            if (res.getReservationState() == CreditReservationState.RESERVED) {
                reservationService.releaseReservation(ReleaseCreditReservationRequest.builder()
                        .reservationReference(redemption.getReservationReference())
                        .releaseReason(reason != null ? reason : "Subscription redemption cancelled by user")
                        .idempotencyKey("SUB-REL-CANCEL-" + redemption.getRedemptionReference())
                        .build(), authentication);
            }
        }

        redemption.setRedemptionStatus(SubscriptionRedemptionStatus.CANCELLED);
        redemption.setFailureCode("CANCELLED_BY_CALLER");
        redemption.setFailureReason(reason != null ? reason : "Cancelled before completion");
        HirrCreditSubscriptionRedemptionEntity saved = redemptionRepository.save(redemption);

        recordAudit(saved, principal, "CANCEL_SUBSCRIPTION_REDEMPTION", prevStatus,
                SubscriptionRedemptionStatus.CANCELLED.name(), saved.getFailureReason());

        return toRedemptionResultDto(saved, false);
    }

    // =========================================================================
    // INTERNAL WORKFLOW & RECOVERY ENGINE
    // =========================================================================

    private SubscriptionCreditRedemptionResultDto completeActivationAndConsumption(
            HirrCreditSubscriptionRedemptionEntity redemption,
            SubscriptionPlanEntity plan,
            SubscriptionEntity existingSub,
            Integer policyDurationDays,
            UserPrincipal principal,
            Authentication authentication
    ) {
        String prevStatus = redemption.getRedemptionStatus().name();
        redemption.setRedemptionStatus(SubscriptionRedemptionStatus.ACTIVATION_PENDING);
        redemption = redemptionRepository.save(redemption);

        // Step 1: Activate / Upgrade / Renew Subscription & Provision Entitlements
        SubscriptionEntity activatedSub;
        List<SubscriptionEntitlementEntity> provisionedEntitlements;
        try {
            // Re-verify plan is still ACTIVE at activation time
            if (plan.getStatus() != PlanStatus.ACTIVE) {
                throw new ReferralDomainException("ERR_PLAN_INACTIVE_AT_ACTIVATION",
                        "Subscription plan " + plan.getCode() + " became inactive prior to activation");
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
            if (redemption.getOperationType() == SubscriptionRedemptionOperationType.RENEWAL && existingSub != null) {
                LocalDateTime baseStart = (existingSub.getEffectiveCurrentPeriodEnd() != null
                        && existingSub.getEffectiveCurrentPeriodEnd().isAfter(now))
                        ? existingSub.getEffectiveCurrentPeriodEnd()
                        : now;
                LocalDateTime newEnd = calculatePeriodEnd(baseStart, plan.getBillingInterval(), policyDurationDays);

                existingSub.setStatus(SubscriptionStatus.ACTIVE);
                existingSub.setCurrentPeriodStart(now);
                existingSub.setCurrentPeriodEnd(newEnd);
                existingSub.setRenewalDate(newEnd);
                existingSub.setNextBillingDate(newEnd);
                existingSub.setLastSuccessfulRenewalDate(now);
                existingSub.setPaymentStatus("PAID_BY_CREDITS");
                existingSub.setLastCreditRedemptionReference(redemption.getRedemptionReference());
                existingSub.setRedeemedWithCredits(true);
                activatedSub = subscriptionRepository.save(existingSub);

                entitlementProvisioningService.onSubscriptionRenewed(activatedSub, newEnd, redemption.getRedemptionReference());
                provisionedEntitlements = entitlementProvisioningService.provisionForSubscription(
                        activatedSub, redemption.getRedemptionReference());
                recordSubscriptionLifecycleEvent(activatedSub, LifecycleEventType.SUBSCRIPTION_RENEWED,
                        SubscriptionStatus.ACTIVE, SubscriptionStatus.ACTIVE, principal.getEmail(),
                        "Renewed subscription plan " + plan.getCode() + " using " + redemption.getCreditsRequired() + " Hirr Credits");

                redemption.setPeriodStart(now);
                redemption.setPeriodEnd(newEnd);

            } else if (redemption.getOperationType() == SubscriptionRedemptionOperationType.UPGRADE && existingSub != null) {
                SubscriptionStatus fromStatus = existingSub.getStatus();
                LocalDateTime newEnd = calculatePeriodEnd(now, plan.getBillingInterval(), policyDurationDays);

                existingSub.setPlanId(plan.getId());
                existingSub.setPlanVersionId(plan.getActiveVersionId());
                existingSub.setBillingInterval(plan.getBillingInterval());
                existingSub.setStatus(SubscriptionStatus.ACTIVE);
                existingSub.setCurrentPeriodStart(now);
                existingSub.setCurrentPeriodEnd(newEnd);
                existingSub.setRenewalDate(newEnd);
                existingSub.setNextBillingDate(newEnd);
                existingSub.setPaymentStatus("PAID_BY_CREDITS");
                existingSub.setLastCreditRedemptionReference(redemption.getRedemptionReference());
                existingSub.setRedeemedWithCredits(true);
                activatedSub = subscriptionRepository.save(existingSub);

                entitlementProvisioningService.onSubscriptionUpgradedOrDowngraded(
                        activatedSub, plan.getId(), plan.getActiveVersionId(), redemption.getRedemptionReference());
                provisionedEntitlements = subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(
                        activatedSub.getId(), EntitlementStatus.ACTIVE);
                if (provisionedEntitlements.isEmpty()) {
                    provisionedEntitlements = entitlementProvisioningService.provisionForSubscription(
                            activatedSub, redemption.getRedemptionReference());
                }
                recordSubscriptionLifecycleEvent(activatedSub, LifecycleEventType.SUBSCRIPTION_ACTIVATED,
                        fromStatus, SubscriptionStatus.ACTIVE, principal.getEmail(),
                        "Upgraded subscription to " + plan.getCode() + " using " + redemption.getCreditsRequired() + " Hirr Credits");

                redemption.setPeriodStart(now);
                redemption.setPeriodEnd(newEnd);

            } else {
                // NEW_SUBSCRIPTION
                LocalDateTime periodEnd = calculatePeriodEnd(now, plan.getBillingInterval(), policyDurationDays);
                SubscriptionEntity newSub = SubscriptionEntity.builder()
                        .billingAccountId(billingAccount.getId())
                        .companyId(redemption.getCompanyId())
                        .userId(redemption.getOwnerUserId())
                        .planId(plan.getId())
                        .planVersionId(plan.getActiveVersionId())
                        .subscriberType(plan.getAudience())
                        .status(SubscriptionStatus.ACTIVE)
                        .billingInterval(plan.getBillingInterval())
                        .currentPrice(plan.getPrice() != null ? plan.getPrice() : BigDecimal.ZERO)
                        .currency(plan.getCurrency() != null ? plan.getCurrency() : "INR")
                        .startDate(now)
                        .currentPeriodStart(now)
                        .currentPeriodEnd(periodEnd)
                        .renewalDate(periodEnd)
                        .nextBillingDate(periodEnd)
                        .paymentStatus("PAID_BY_CREDITS")
                        .autoRenew(false)
                        .lastCreditRedemptionReference(redemption.getRedemptionReference())
                        .redeemedWithCredits(true)
                        .build();
                activatedSub = subscriptionRepository.save(newSub);

                provisionedEntitlements = entitlementProvisioningService.provisionForSubscription(
                        activatedSub, redemption.getRedemptionReference());
                recordSubscriptionLifecycleEvent(activatedSub, LifecycleEventType.SUBSCRIPTION_ACTIVATED,
                        null, SubscriptionStatus.ACTIVE, principal.getEmail(),
                        "Activated subscription plan " + plan.getCode() + " using " + redemption.getCreditsRequired() + " Hirr Credits");

                redemption.setPeriodStart(now);
                redemption.setPeriodEnd(periodEnd);
            }

            if (provisionedEntitlements == null || provisionedEntitlements.isEmpty()) {
                throw new ReferralDomainException("ERR_ENTITLEMENT_PROVISIONING_EMPTY",
                        "Subscription entitlement provisioning returned 0 active entitlements for plan " + plan.getCode());
            }

            redemption.setActivatedSubscriptionId(activatedSub.getId());
            redemption.setEntitlementsProvisionedCount(provisionedEntitlements.size());

        } catch (Exception activationEx) {
            log.warn("Subscription or entitlement activation failed for redemptionRef={}; releasing reservation {}: {}",
                    redemption.getRedemptionReference(), redemption.getReservationReference(), activationEx.getMessage());
            safelyReleaseReservationOnActivationFailure(redemption, activationEx.getMessage(), authentication);

            redemption.setRedemptionStatus(SubscriptionRedemptionStatus.FAILED);
            redemption.setFailureCode(activationEx instanceof ReferralDomainException rde && rde.getErrorCode() != null
                    ? rde.getErrorCode()
                    : "SUBSCRIPTION_ACTIVATION_FAILED");
            redemption.setFailureReason(activationEx.getMessage());
            HirrCreditSubscriptionRedemptionEntity failedSaved = redemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "REDEMPTION_ACTIVATION_FAILED_RELEASED", prevStatus,
                    SubscriptionRedemptionStatus.FAILED.name(),
                    "Activation failed; released credit reservation " + redemption.getReservationReference() + ": " + activationEx.getMessage());

            return toRedemptionResultDto(failedSaved, false);
        }

        // Step 2: Consume Reserved Credits via Module 64
        try {
            ConsumeCreditReservationRequest consumeReq = ConsumeCreditReservationRequest.builder()
                    .reservationReference(redemption.getReservationReference())
                    .consumptionAmount(redemption.getCreditsRequired())
                    .businessOperationReference(redemption.getRedemptionReference())
                    .consumptionNotes("Consumed for subscription #" + activatedSub.getId() + " (" + plan.getCode() + ")")
                    .idempotencyKey("SUB-CONS-" + redemption.getIdempotencyKey())
                    .correlationId(redemption.getCorrelationId())
                    .build();

            CreditConsumptionResultDto consumption = reservationService.consumeReservation(consumeReq, authentication);
            redemption.setConsumptionTxReference(consumption.getConsumptionLedgerTxReference());
            redemption.setRedemptionStatus(SubscriptionRedemptionStatus.COMPLETED);
            redemption.setFailureCode(null);
            redemption.setFailureReason(null);
            redemption.setCompletedAt(LocalDateTime.now());

            HirrCreditSubscriptionRedemptionEntity completed = redemptionRepository.save(redemption);
            recordAudit(completed, principal, "COMPLETE_SUBSCRIPTION_REDEMPTION",
                    SubscriptionRedemptionStatus.ACTIVATION_PENDING.name(),
                    SubscriptionRedemptionStatus.COMPLETED.name(),
                    "Completed subscription credit redemption " + completed.getRedemptionReference()
                            + "; subscriptionId=" + activatedSub.getId()
                            + ", consumptionTx=" + completed.getConsumptionTxReference());

            return toRedemptionResultDto(completed, false);

        } catch (Exception consumeEx) {
            log.error("Credit consumption failed after subscription activation for redemptionRef={}: {}",
                    redemption.getRedemptionReference(), consumeEx.getMessage());

            // Revert newly created subscription and revoke provisioned entitlements so subscription is never active without credit consumption!
            if (redemption.getOperationType() == SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION && activatedSub != null) {
                activatedSub.setStatus(SubscriptionStatus.INCOMPLETE);
                activatedSub.setPaymentStatus("CREDIT_CONSUMPTION_FAILED");
                subscriptionRepository.save(activatedSub);
                entitlementProvisioningService.onSubscriptionCancelled(activatedSub, true);
            }

            redemption.setRedemptionStatus(SubscriptionRedemptionStatus.FAILED);
            redemption.setFailureCode("CREDIT_CONSUMPTION_FAILED");
            redemption.setFailureReason(consumeEx.getMessage());
            HirrCreditSubscriptionRedemptionEntity failedSaved = redemptionRepository.save(redemption);

            recordAudit(failedSaved, principal, "REDEMPTION_CONSUMPTION_FAILED",
                    SubscriptionRedemptionStatus.ACTIVATION_PENDING.name(),
                    SubscriptionRedemptionStatus.FAILED.name(),
                    "Credit consumption failed; subscription reverted to INCOMPLETE: " + consumeEx.getMessage());

            throw new ReferralDomainException("ERR_CREDIT_CONSUMPTION_FAILED",
                    "Credit consumption failed for subscription redemption " + redemption.getRedemptionReference() + ": " + consumeEx.getMessage());
        }
    }

    private SubscriptionCreditRedemptionResultDto retryOrRecoverInternal(
            HirrCreditSubscriptionRedemptionEntity redemption,
            UserPrincipal principal,
            Authentication authentication
    ) {
        if (redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPLETED
                || redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPENSATED
                || redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.CANCELLED) {
            return toRedemptionResultDto(redemption, true);
        }

        redemption.setRetryCount(redemption.getRetryCount() + 1);

        // Case 1: Compensation pending (credits were consumed, but subscription was not activated or failed permanently)
        if (redemption.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPENSATION_PENDING
                && redemption.getConsumptionTxReference() != null) {
            CreditTransactionReversalDto reversal = reservationService.reverseTransaction(
                    ReverseCreditTransactionRequest.builder()
                            .originalTransactionReference(redemption.getConsumptionTxReference())
                            .reversalReasonType(CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE)
                            .reversalReasonNotes("Compensating refund for unactivated subscription redemption " + redemption.getRedemptionReference())
                            .idempotencyKey("SUB-COMP-" + redemption.getRedemptionReference())
                            .correlationId(redemption.getCorrelationId())
                            .build(),
                    authentication
            );
            redemption.setCompensationTxReference(reversal.getCompensatingTransactionReference());
            redemption.setRedemptionStatus(SubscriptionRedemptionStatus.COMPENSATED);
            HirrCreditSubscriptionRedemptionEntity saved = redemptionRepository.save(redemption);
            recordAudit(saved, principal, "COMPENSATE_SUBSCRIPTION_REDEMPTION",
                    SubscriptionRedemptionStatus.COMPENSATION_PENDING.name(),
                    SubscriptionRedemptionStatus.COMPENSATED.name(),
                    "Issued compensating credit refund " + reversal.getCompensatingTransactionReference());
            return toRedemptionResultDto(saved, false);
        }

        // Case 2: Credits were reserved (or previous attempt failed), check reservation state and resume activation
        Long targetPlanId = redemption.getPlanId();
        SubscriptionPlanEntity plan = subscriptionPlanRepository.findById(targetPlanId)
                .orElseThrow(() -> new ReferralNotFoundException("Subscription plan not found: " + targetPlanId));

        CreditReservationDto currentRes = reservationService.getReservationByReference(
                redemption.getReservationReference(), authentication);

        if (currentRes.getReservationState() == CreditReservationState.RELEASED
                || currentRes.getReservationState() == CreditReservationState.EXPIRED) {
            // Re-reserve credits using a fresh retry reservation key
            CreateCreditReservationRequest reReserveReq = CreateCreditReservationRequest.builder()
                    .accountPositionId(redemption.getAccountPositionId())
                    .walletReference(redemption.getWalletReference())
                    .amount(redemption.getCreditsRequired())
                    .featureType(resolveFeatureType(redemption.getPlanAudience(), redemption.getOperationType()))
                    .businessOperationType("SUBSCRIPTION_" + redemption.getOperationType().name())
                    .businessOperationReference(redemption.getRedemptionReference())
                    .reservationNotes("Retry reservation for subscription redemption " + redemption.getRedemptionReference())
                    .pricingDecisionReference(redemption.getPricingDecisionReference())
                    .pricingPolicyCode(redemption.getPricingPolicyCode())
                    .pricingPolicyVersion(redemption.getPricingPolicyVersion())
                    .idempotencyKey("SUB-RES-RETRY-" + redemption.getRedemptionReference() + "-" + redemption.getRetryCount())
                    .correlationId(redemption.getCorrelationId())
                    .build();
            currentRes = reservationService.createReservation(reReserveReq, authentication);
            redemption.setReservationReference(currentRes.getReservationReference());
            redemption.setRedemptionStatus(SubscriptionRedemptionStatus.CREDITS_RESERVED);
            redemption = redemptionRepository.save(redemption);
        }

        Optional<SubscriptionEntity> existingSubOpt = redemption.getExistingSubscriptionId() != null
                ? subscriptionRepository.findById(redemption.getExistingSubscriptionId())
                : Optional.empty();

        return completeActivationAndConsumption(redemption, plan, existingSubOpt.orElse(null), null, principal, authentication);
    }

    private void safelyReleaseReservationOnActivationFailure(
            HirrCreditSubscriptionRedemptionEntity redemption,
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
                        .releaseReason("Subscription activation failed: " + failureMessage)
                        .idempotencyKey("SUB-REL-FAIL-" + redemption.getRedemptionReference() + "-" + redemption.getRetryCount())
                        .correlationId(redemption.getCorrelationId())
                        .build(), authentication);
            }
        } catch (Exception relEx) {
            log.error("Failed to release reservation {} after activation error: {}",
                    redemption.getReservationReference(), relEx.getMessage());
        }
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private CreditPricingDecisionDto resolveOrCalculateAuthoritativePricingDecision(
            SubmitSubscriptionCreditRedemptionRequest request,
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RedeemableFeatureType featureType,
            SubscriptionPlanEntity plan,
            String currentPlanCode,
            BigDecimal availableCredits,
            Authentication authentication
    ) {
        if (request.getPricingDecisionReference() != null && !request.getPricingDecisionReference().isBlank()) {
            CreditPricingDecisionDto existingDec = pricingPolicyService.getPricingDecisionByReference(
                    request.getPricingDecisionReference().trim(), authentication);

            if (!existingDec.getFeatureCode().equalsIgnoreCase(plan.getCode())) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_PRODUCT_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " was issued for "
                                + existingDec.getFeatureCode() + ", not " + plan.getCode());
            }
            if (existingDec.getAccountType() != accountType
                    || !Objects.equals(existingDec.getOwnerUserId(), ownerUserId)
                    || !Objects.equals(existingDec.getCompanyId(), companyId)) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_TENANT_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " does not belong to the target account/tenant");
            }
            return existingDec;
        }

        return evaluatePricingDecisionWithFallback(
                accountType, ownerUserId, companyId, featureType, plan.getAudience(), plan.getCode(),
                currentPlanCode, availableCredits, true, authentication
        );
    }

    private CreditPricingDecisionDto evaluatePricingDecisionWithFallback(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            RedeemableFeatureType primaryFeatureType,
            PlanAudience audience,
            String planCode,
            String currentSubscriptionPlanCode,
            BigDecimal availableCredits,
            boolean persistQuote,
            Authentication authentication
    ) {
        CalculateCreditPriceRequest calcReq = CalculateCreditPriceRequest.builder()
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .featureType(primaryFeatureType)
                .featureCode(planCode)
                .currentSubscriptionPlanCode(currentSubscriptionPlanCode)
                .quantity(1)
                .availableCreditsOverride(availableCredits)
                .persistDecisionQuote(persistQuote)
                .build();

        CreditPricingDecisionDto decision = pricingPolicyService.calculateRedemptionPrice(calcReq, authentication);

        // If operation was UPGRADE or RENEWAL on an individual plan and no specific UPGRADE/RENEWAL policy was found,
        // fallback to checking SUBSCRIPTION_PLAN policy for the same planCode
        if ("NO_ACTIVE_PRICING_POLICY".equals(decision.getEligibilityDecisionCode())
                && audience == PlanAudience.INDIVIDUAL_USER
                && primaryFeatureType != RedeemableFeatureType.SUBSCRIPTION_PLAN) {
            CalculateCreditPriceRequest fallbackReq = CalculateCreditPriceRequest.builder()
                    .accountType(accountType)
                    .ownerUserId(ownerUserId)
                    .companyId(companyId)
                    .featureType(RedeemableFeatureType.SUBSCRIPTION_PLAN)
                    .featureCode(planCode)
                    .currentSubscriptionPlanCode(currentSubscriptionPlanCode)
                    .quantity(1)
                    .availableCreditsOverride(availableCredits)
                    .persistDecisionQuote(persistQuote)
                    .build();
            decision = pricingPolicyService.calculateRedemptionPrice(fallbackReq, authentication);
        }

        return decision;
    }

    private SubscriptionRedemptionOperationType determineRecommendedOperation(
            SubscriptionPlanEntity targetPlan,
            SubscriptionEntity existingSub,
            SubscriptionPlanEntity currentPlan
    ) {
        if (existingSub == null || currentPlan == null) {
            return SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION;
        }
        if (targetPlan.getId().equals(currentPlan.getId())
                || targetPlan.getCode().equalsIgnoreCase(currentPlan.getCode())) {
            return SubscriptionRedemptionOperationType.RENEWAL;
        }
        return SubscriptionRedemptionOperationType.UPGRADE;
    }

    private RedeemableFeatureType resolveFeatureType(
            PlanAudience audience,
            SubscriptionRedemptionOperationType operationType
    ) {
        if (audience == PlanAudience.COMPANY) {
            return RedeemableFeatureType.COMPANY_SUBSCRIPTION_PLAN;
        }
        if (operationType == SubscriptionRedemptionOperationType.UPGRADE) {
            return RedeemableFeatureType.SUBSCRIPTION_UPGRADE;
        }
        if (operationType == SubscriptionRedemptionOperationType.RENEWAL) {
            return RedeemableFeatureType.SUBSCRIPTION_RENEWAL;
        }
        return RedeemableFeatureType.SUBSCRIPTION_PLAN;
    }

    private void validateSubscriptionOperationCompatibility(
            SubscriptionRedemptionOperationType opType,
            SubscriptionPlanEntity targetPlan,
            SubscriptionEntity existingSub,
            SubscriptionPlanEntity currentPlan,
            List<String> violations
    ) {
        if (opType == SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION) {
            if (existingSub != null && existingSub.getStatus() == SubscriptionStatus.ACTIVE
                    && existingSub.getPlanId().equals(targetPlan.getId())) {
                violations.add("ERR_ALREADY_SUBSCRIBED_TO_PLAN: Account already has an active subscription on plan "
                        + targetPlan.getCode() + "; use RENEWAL instead of NEW_SUBSCRIPTION.");
            }
        } else if (opType == SubscriptionRedemptionOperationType.UPGRADE) {
            if (existingSub == null) {
                violations.add("ERR_UPGRADE_REQUIRES_EXISTING_SUBSCRIPTION: Cannot execute UPGRADE without an existing subscription.");
            } else if (existingSub.getPlanId().equals(targetPlan.getId())) {
                violations.add("ERR_UPGRADE_SAME_PLAN: Cannot upgrade to the identical plan " + targetPlan.getCode() + "; use RENEWAL.");
            } else if (currentPlan != null && targetPlan.getPrice() != null && currentPlan.getPrice() != null
                    && targetPlan.getPrice().compareTo(currentPlan.getPrice()) <= 0) {
                violations.add("ERR_CREDIT_REDEMPTION_DOWNGRADE_FORBIDDEN: Target plan " + targetPlan.getCode()
                        + " is not a higher tier than current plan " + currentPlan.getCode() + ".");
            }
        } else if (opType == SubscriptionRedemptionOperationType.RENEWAL) {
            if (existingSub == null || !existingSub.getPlanId().equals(targetPlan.getId())) {
                violations.add("ERR_RENEWAL_SUBSCRIPTION_NOT_FOUND: Cannot renew plan " + targetPlan.getCode()
                        + " because account does not have an existing subscription on this plan.");
            }
        }
    }

    private LocalDateTime calculatePeriodEnd(
            LocalDateTime start,
            BillingInterval interval,
            Integer policyDurationDays
    ) {
        if (policyDurationDays != null && policyDurationDays > 0) {
            return start.plusDays(policyDurationDays);
        }
        if (interval == null) {
            return start.plusMonths(1);
        }
        return switch (interval) {
            case DAILY -> start.plusDays(1);
            case WEEKLY -> start.plusWeeks(1);
            case BIWEEKLY -> start.plusWeeks(2);
            case MONTHLY -> start.plusMonths(1);
            case QUARTERLY -> start.plusMonths(3);
            case SEMI_ANNUAL -> start.plusMonths(6);
            case ANNUAL -> start.plusYears(1);
            case BIENNIAL -> start.plusYears(2);
            case ONE_TIME -> start.plusYears(10);
        };
    }

    private SubscriptionPlanEntity resolvePlan(Long planId, String planCode) {
        if (planId != null) {
            return subscriptionPlanRepository.findById(planId)
                    .orElseThrow(() -> new ReferralNotFoundException("Subscription plan not found for id: " + planId));
        }
        if (planCode != null && !planCode.isBlank()) {
            return subscriptionPlanRepository.findByCodeIgnoreCase(planCode.trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Subscription plan not found for code: " + planCode));
        }
        throw new ReferralDomainException("ERR_PLAN_IDENTIFIER_REQUIRED",
                "Either planId or planCode is required for subscription redemption");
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

    private void recordSubscriptionLifecycleEvent(
            SubscriptionEntity subscription,
            LifecycleEventType eventType,
            SubscriptionStatus fromStatus,
            SubscriptionStatus toStatus,
            String actor,
            String reason
    ) {
        SubscriptionLifecycleEventEntity evt = SubscriptionLifecycleEventEntity.builder()
                .subscriptionId(subscription.getId())
                .billingAccountId(subscription.getBillingAccountId())
                .eventType(eventType)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .effectiveDate(LocalDateTime.now())
                .reason(reason)
                .actor(actor != null ? actor : "SYSTEM")
                .build();
        lifecycleEventRepository.save(evt);
    }

    private String buildRequestFingerprint(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            String planCode,
            SubscriptionRedemptionOperationType opType
    ) {
        return accountType.name()
                + ":" + (ownerUserId != null ? ownerUserId : "NULL")
                + ":" + (companyId != null ? companyId : "NULL")
                + ":" + planCode.trim().toUpperCase()
                + ":" + opType.name();
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication is required for subscription credit redemption operations");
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
                throw new ReferralDomainException("ERR_OWNER_USER_ID_REQUIRED", "ownerUserId is required for individual subscription redemption");
            }
            if (!principal.getId().equals(ownerUserId) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied: Cannot redeem subscription plans using another user's credit wallet");
            }
        } else if (accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            if (companyId == null) {
                throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED", "companyId is required for company subscription redemption");
            }
            if (isPlatformAdmin(principal)) {
                return;
            }
            Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
            if (member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE
                    || (member.get().getRole() != CompanyRole.COMPANY_OWNER && member.get().getRole() != CompanyRole.COMPANY_ADMIN)) {
                throw new UnauthorizedException("Access denied: Only active COMPANY_OWNER or COMPANY_ADMIN of company "
                        + companyId + " can redeem company subscription plans");
            }
        }
    }

    private void verifyRedemptionRecordOwnership(
            UserPrincipal principal,
            HirrCreditSubscriptionRedemptionEntity redemption
    ) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (redemption.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(redemption.getOwnerUserId())) {
                throw new UnauthorizedException("Access denied to subscription credit redemption " + redemption.getRedemptionReference());
            }
        } else if (redemption.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            assertCanViewCompanySubscriptionRedemption(principal, redemption.getCompanyId());
        }
    }

    private void assertCanViewCompanySubscriptionRedemption(UserPrincipal principal, Long companyId) {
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
            HirrCreditSubscriptionRedemptionEntity redemption,
            UserPrincipal principal,
            String action,
            String previousState,
            String newState,
            String reason
    ) {
        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCDA-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .entityType("HIRR_CREDIT_SUBSCRIPTION_REDEMPTION")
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

    private SubscriptionCreditRedemptionResultDto toRedemptionResultDto(
            HirrCreditSubscriptionRedemptionEntity e,
            boolean idempotentReplay
    ) {
        BigDecimal remainingAvail = resolveWallet(e.getAccountType(), e.getOwnerUserId(), e.getCompanyId())
                .map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(null);

        SubscriptionStatus subStatus = null;
        List<SubscriptionEntitlementDto> entitlementDtos = List.of();
        if (e.getActivatedSubscriptionId() != null) {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(e.getActivatedSubscriptionId());
            if (subOpt.isPresent()) {
                subStatus = subOpt.get().getStatus();
            }
            List<SubscriptionEntitlementEntity> ents = subscriptionEntitlementRepository.findBySubscriptionIdAndStatus(
                    e.getActivatedSubscriptionId(), EntitlementStatus.ACTIVE);
            if (ents != null) {
                entitlementDtos = ents.stream()
                        .map(ent -> SubscriptionEntitlementDto.builder()
                                .id(ent.getId())
                                .subscriptionId(ent.getSubscriptionId())
                                .billingAccountId(ent.getBillingAccountId())
                                .planId(ent.getPlanId())
                                .planVersionId(ent.getPlanVersionId())
                                .featureCode(ent.getFeatureCode())
                                .featureName(ent.getFeatureName())
                                .valueType(ent.getValueType())
                                .booleanValue(ent.getBooleanValue())
                                .numericValue(ent.getNumericValue())
                                .source(ent.getSource())
                                .effectiveFrom(ent.getEffectiveFrom())
                                .effectiveTo(ent.getEffectiveTo())
                                .status(ent.getStatus())
                                .currentlyEffective(ent.isCurrentlyEffective())
                                .build())
                        .collect(Collectors.toList());
            }
        }

        return SubscriptionCreditRedemptionResultDto.builder()
                .id(e.getId())
                .redemptionReference(e.getRedemptionReference())
                .redemptionStatus(e.getRedemptionStatus())
                .operationType(e.getOperationType())
                .accountType(e.getAccountType())
                .ownerUserId(e.getOwnerUserId())
                .companyId(e.getCompanyId())
                .walletReference(e.getWalletReference())
                .billingAccountId(e.getBillingAccountId())
                .planId(e.getPlanId())
                .planCode(e.getPlanCode())
                .planName(e.getPlanName())
                .planVersionId(e.getPlanVersionId())
                .planAudience(e.getPlanAudience())
                .billingInterval(e.getBillingInterval())
                .existingSubscriptionId(e.getExistingSubscriptionId())
                .activatedSubscriptionId(e.getActivatedSubscriptionId())
                .subscriptionStatus(subStatus)
                .pricingDecisionReference(e.getPricingDecisionReference())
                .pricingPolicyCode(e.getPricingPolicyCode())
                .pricingPolicyVersion(e.getPricingPolicyVersion())
                .creditsRequired(e.getCreditsRequired())
                .remainingAvailableCredits(remainingAvail)
                .reservationReference(e.getReservationReference())
                .consumptionTxReference(e.getConsumptionTxReference())
                .compensationTxReference(e.getCompensationTxReference())
                .entitlementsProvisionedCount(e.getEntitlementsProvisionedCount())
                .provisionedEntitlements(entitlementDtos)
                .periodStart(e.getPeriodStart())
                .periodEnd(e.getPeriodEnd())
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

