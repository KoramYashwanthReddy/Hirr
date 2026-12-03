package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRefundAndReversalPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of Module 71 — Credit Refunds, Cancellations,
 * Expiration & Spent-Credit Reversal Policies.
 *
 * Guarantees:
 * 1. Keeps reservation release, consumed-credit refund, award reversal, cancellation adjustment,
 *    expiration settlement, and administrative correction semantically distinct.
 * 2. Never mutates or deletes committed ledger transactions; all refunds and reversals execute
 *    via linked compensating transactions through Module 61/64.
 * 3. Enforces cumulative partial-refund caps so total refunded credits never exceed original credit quantity.
 * 4. Applies explicit policy-driven spent-credit handling (REVERSE_UNSPENT_ONLY, ALLOW_DEFICIT_WITH_RESTRICTION,
 *    or MANUAL_REVIEW_REQUIRED) when reversing referral credit awards whose credits were already spent.
 * 5. Enforces separation-of-duties approval for high-value or restricted adjustments and provides
 *    idempotent failure recovery.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditRefundAndReversalPolicyServiceImpl implements HirrCreditRefundAndReversalPolicyService {

    private final HirrCreditRefundPolicyRepository refundPolicyRepository;
    private final HirrCreditRefundRequestRepository refundRequestRepository;

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditReservationRepository reservationRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;

    private final HirrCreditSubscriptionRedemptionRepository subscriptionRedemptionRepository;
    private final HirrCreditAddonRedemptionRepository addonRedemptionRepository;
    private final HirrCreditResumeOperationRepository resumeOperationRepository;
    private final HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;

    private final HirrCreditLedgerService ledgerService;
    private final HirrCreditReservationService reservationService;

    private final SubscriptionRepository subscriptionRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final JobPromotionRepository jobPromotionRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyMemberRepository companyMemberRepository;

    // =========================================================================
    // 1. POLICY CONFIGURATION MANAGEMENT
    // =========================================================================

    @Override
    @Transactional
    public CreditRefundPolicyDto createOrUpdateRefundPolicy(
            CreateCreditRefundPolicyRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (!isPlatformAdmin(principal)) {
            throw new ReferralAccessDeniedException("Only platform administrators can create or update credit refund policies");
        }
        if (request == null || request.getPolicyCode() == null || request.getPolicyCode().isBlank()) {
            throw new ReferralDomainException("policyCode is required");
        }

        String policyCode = request.getPolicyCode().trim().toUpperCase();
        Optional<HirrCreditRefundPolicyEntity> existingLatestOpt = refundPolicyRepository
                .findFirstByPolicyCodeAndPolicyStatusOrderByPolicyVersionDesc(policyCode, "ACTIVE");

        int nextVersion = 1;
        if (existingLatestOpt.isPresent()) {
            HirrCreditRefundPolicyEntity previous = existingLatestOpt.get();
            nextVersion = previous.getPolicyVersion() + 1;
            previous.setPolicyStatus("SUPERSEDED");
            previous.setEffectiveTo(LocalDateTime.now());
            previous.setUpdatedByUserId(principal.getId());
            refundPolicyRepository.save(previous);
        }

        BigDecimal maxPct = request.getMaxRefundPercentage() != null
                ? request.getMaxRefundPercentage().setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal("100.00");
        BigDecimal threshold = request.getApprovalRequiredThresholdCredits() != null
                ? request.getApprovalRequiredThresholdCredits().setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal("500.00");

        HirrCreditRefundPolicyEntity policy = HirrCreditRefundPolicyEntity.builder()
                .policyCode(policyCode)
                .policyVersion(nextVersion)
                .policyName(request.getPolicyName().trim())
                .description(request.getDescription())
                .adjustmentCategory(request.getAdjustmentCategory())
                .targetWorkflowType(request.getTargetWorkflowType().trim().toUpperCase())
                .targetFeatureType(request.getTargetFeatureType())
                .reasonType(request.getReasonType())
                .calculationMode(request.getCalculationMode())
                .maxRefundPercentage(maxPct)
                .cancellationWindowHours(request.getCancellationWindowHours())
                .allowPartialRefund(request.getAllowPartialRefund() != null ? request.getAllowPartialRefund() : true)
                .allowAfterBenefitStarted(request.getAllowAfterBenefitStarted() != null ? request.getAllowAfterBenefitStarted() : true)
                .allowAfterBenefitCompleted(request.getAllowAfterBenefitCompleted() != null ? request.getAllowAfterBenefitCompleted() : false)
                .spentCreditReversalMode(request.getSpentCreditReversalMode() != null
                        ? request.getSpentCreditReversalMode()
                        : SpentCreditReversalPolicyMode.ALLOW_DEFICIT_WITH_RESTRICTION)
                .approvalRequiredThresholdCredits(threshold)
                .requireSeparationOfDuties(request.getRequireSeparationOfDuties() != null ? request.getRequireSeparationOfDuties() : true)
                .policyStatus("ACTIVE")
                .effectiveFrom(LocalDateTime.now())
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        HirrCreditRefundPolicyEntity saved = refundPolicyRepository.save(policy);
        recordAuditLog(
                saved.getId(),
                null,
                principal.getId(),
                principal.getRole().name(),
                "PUBLISH_CREDIT_REFUND_POLICY",
                nextVersion > 1 ? "VERSION_" + (nextVersion - 1) : null,
                "VERSION_" + nextVersion,
                "Published credit refund policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion(),
                saved.getPolicyCode()
        );
        return toPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditRefundPolicyDto> listActiveRefundPolicies(Authentication authentication) {
        requireAuthenticatedPrincipal(authentication);
        return refundPolicyRepository.findByPolicyStatusOrderByPolicyCodeAscPolicyVersionDesc("ACTIVE")
                .stream()
                .map(this::toPolicyDto)
                .toList();
    }

    // =========================================================================
    // 2. ELIGIBILITY EVALUATION (READ-ONLY)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CreditRefundEligibilityDecisionDto evaluateRefundOrReversalEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getAdjustmentCategory() == null) {
            throw new ReferralDomainException("adjustmentCategory is required for refund/reversal eligibility evaluation");
        }
        return evaluateEligibilityInternal(request, principal);
    }

    private CreditRefundEligibilityDecisionDto evaluateEligibilityInternal(
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal
    ) {
        CreditAdjustmentCategory category = request.getAdjustmentCategory();

        // Case A: Referral Credit Award Reversal (Module 62 / Module 63 / Module 71)
        if (category == CreditAdjustmentCategory.AWARD_REVERSAL
                || (request.getOriginalAwardReference() != null && !request.getOriginalAwardReference().isBlank())) {
            return evaluateAwardReversalEligibility(request, principal);
        }

        // Case B: Unconsumed Reservation Release
        if (category == CreditAdjustmentCategory.RESERVATION_RELEASE
                || (request.getOriginalReservationReference() != null
                && (request.getOriginalOperationReference() == null || request.getOriginalOperationReference().isBlank())
                && (request.getOriginalLedgerTxReference() == null || request.getOriginalLedgerTxReference().isBlank()))) {
            return evaluateReservationReleaseEligibility(request, principal);
        }

        // Case C: Operation-backed Redemption Refund or Cancellation Adjustment (Modules 66–69)
        if (request.getOriginalOperationReference() != null && !request.getOriginalOperationReference().isBlank()) {
            return evaluateOperationRefundOrCancellationEligibility(request, principal);
        }

        // Case D: Direct Ledger Transaction Refund or Administrative Correction
        if (request.getOriginalLedgerTxReference() != null && !request.getOriginalLedgerTxReference().isBlank()) {
            return evaluateDirectLedgerTxRefundEligibility(request, principal);
        }

        throw new ReferralDomainException("At least one target reference (originalOperationReference, originalAwardReference, originalReservationReference, or originalLedgerTxReference) is required");
    }

    private CreditRefundEligibilityDecisionDto evaluateAwardReversalEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal
    ) {
        ReferralCreditAwardRecordEntity award = resolveAwardEntity(request);
        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(award.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found for award: " + award.getCreditAwardReference()));

        verifyAdjustmentAuthorization(wallet.getCompanyId(), wallet.getOwnerUserId(), CreditAdjustmentCategory.AWARD_REVERSAL, principal);

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                CreditAdjustmentCategory.AWARD_REVERSAL,
                "CREDIT_AWARD",
                request.getPolicyCodeOverride()
        );

        SpentCreditReversalPolicyMode spentMode = request.getSpentCreditReversalModeOverride() != null
                ? request.getSpentCreditReversalModeOverride()
                : policy.getSpentCreditReversalMode();

        BigDecimal originalAmount = safeScale(award.getCreditQuantity());
        BigDecimal alreadyReversed = safeScale(award.getReversedCreditQuantity());
        BigDecimal remainingReversible = originalAmount.subtract(alreadyReversed).max(BigDecimal.ZERO);

        if (award.getLifecycleState() == CreditRewardLifecycleState.REVERSED
                || award.getLifecycleState() == CreditRewardLifecycleState.CANCELLED
                || remainingReversible.compareTo(BigDecimal.ZERO) <= 0) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                    .workflowType("CREDIT_AWARD")
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .companyId(wallet.getCompanyId())
                    .ownerUserId(wallet.getOwnerUserId())
                    .originalAwardReference(award.getCreditAwardReference())
                    .originalLedgerTxReference(award.getLedgerTransactionReference())
                    .originalCreditAmount(originalAmount)
                    .previouslyRefundedAmount(alreadyReversed)
                    .remainingReversibleAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .requestedCreditAmount(safeScale(request.getRequestedCreditAmount()))
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .spentCreditHandlingMode(spentMode)
                    .reversalDisposition(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED)
                    .ineligibilityCode("AWARD_ALREADY_REVERSED")
                    .eligibilitySummary("Credit award " + award.getCreditAwardReference() + " has already been reversed or cancelled")
                    .build();
        }

        if (award.getLifecycleState() == CreditRewardLifecycleState.EXPIRED) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                    .workflowType("CREDIT_AWARD")
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .companyId(wallet.getCompanyId())
                    .ownerUserId(wallet.getOwnerUserId())
                    .originalAwardReference(award.getCreditAwardReference())
                    .originalLedgerTxReference(award.getLedgerTransactionReference())
                    .originalCreditAmount(originalAmount)
                    .previouslyRefundedAmount(alreadyReversed)
                    .remainingReversibleAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .spentCreditHandlingMode(spentMode)
                    .reversalDisposition(CreditReversalDisposition.EXPIRED_CREDITS_AUDIT_RECORD_ONLY)
                    .ineligibilityCode("AWARD_ALREADY_EXPIRED")
                    .eligibilitySummary("Credit award " + award.getCreditAwardReference() + " has already expired under Module 63")
                    .build();
        }

        BigDecimal requested = request.getRequestedCreditAmount() != null
                ? safeScale(request.getRequestedCreditAmount())
                : remainingReversible;

        if (requested.compareTo(remainingReversible) > 0) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                    .workflowType("CREDIT_AWARD")
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .companyId(wallet.getCompanyId())
                    .ownerUserId(wallet.getOwnerUserId())
                    .originalAwardReference(award.getCreditAwardReference())
                    .originalLedgerTxReference(award.getLedgerTransactionReference())
                    .originalCreditAmount(originalAmount)
                    .previouslyRefundedAmount(alreadyReversed)
                    .remainingReversibleAmount(remainingReversible)
                    .requestedCreditAmount(requested)
                    .eligibleCreditAmount(remainingReversible)
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .spentCreditHandlingMode(spentMode)
                    .ineligibilityCode("EXCEEDS_REMAINING_REVERSIBLE_AMOUNT")
                    .eligibilitySummary("Requested reversal (" + requested + ") exceeds remaining reversible award credits (" + remainingReversible + ")")
                    .build();
        }

        // Determine unspent vs spent portions
        boolean isPending = award.getLifecycleState() == CreditRewardLifecycleState.PENDING;
        BigDecimal walletPool = isPending ? safeScale(wallet.getPendingCredits()) : safeScale(wallet.getAvailableCredits());
        BigDecimal unspentReversible = requested.min(walletPool);
        BigDecimal spentDeficit = requested.subtract(unspentReversible).max(BigDecimal.ZERO);

        CreditReversalDisposition disposition;
        BigDecimal eligibleAmount = requested;
        boolean manualReviewRequired = false;

        if (isPending) {
            disposition = CreditReversalDisposition.CANCEL_PENDING_REWARD;
        } else if (spentDeficit.compareTo(BigDecimal.ZERO) == 0) {
            disposition = CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS;
        } else {
            // Credits from this award have been partially or fully spent
            if (spentMode == SpentCreditReversalPolicyMode.REVERSE_UNSPENT_ONLY) {
                eligibleAmount = unspentReversible;
                spentDeficit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                disposition = unspentReversible.compareTo(BigDecimal.ZERO) > 0
                        ? CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS
                        : CreditReversalDisposition.FLAG_RECOVERY_RESTRICTION_NO_NEGATIVE_BALANCE;
            } else if (spentMode == SpentCreditReversalPolicyMode.MANUAL_REVIEW_REQUIRED) {
                manualReviewRequired = true;
                disposition = CreditReversalDisposition.SUSPEND_PENDING_INVESTIGATION;
            } else {
                // ALLOW_DEFICIT_WITH_RESTRICTION
                disposition = unspentReversible.compareTo(BigDecimal.ZERO) > 0
                        ? CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION
                        : CreditReversalDisposition.FLAG_RECOVERY_RESTRICTION_NO_NEGATIVE_BALANCE;
            }
        }

        boolean approvalRequired = eligibleAmount.compareTo(policy.getApprovalRequiredThresholdCredits()) >= 0;

        return CreditRefundEligibilityDecisionDto.builder()
                .eligible(eligibleAmount.compareTo(BigDecimal.ZERO) > 0 || manualReviewRequired)
                .resolvedAdjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                .workflowType("CREDIT_AWARD")
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .companyId(wallet.getCompanyId())
                .ownerUserId(wallet.getOwnerUserId())
                .originalAwardReference(award.getCreditAwardReference())
                .originalLedgerTxReference(award.getLedgerTransactionReference())
                .originalCreditAmount(originalAmount)
                .previouslyRefundedAmount(alreadyReversed)
                .remainingReversibleAmount(remainingReversible)
                .requestedCreditAmount(requested)
                .eligibleCreditAmount(eligibleAmount)
                .unspentReversibleAmount(unspentReversible)
                .projectedUnrecoveredDeficitAmount(spentDeficit)
                .unusedBenefitRatio(new BigDecimal("1.0000"))
                .benefitStarted(!isPending)
                .benefitCompleted(false)
                .policyCode(policy.getPolicyCode())
                .policyVersion(policy.getPolicyVersion())
                .calculationMode(policy.getCalculationMode())
                .spentCreditHandlingMode(spentMode)
                .reversalDisposition(disposition)
                .approvalRequired(approvalRequired)
                .manualReviewRequired(manualReviewRequired)
                .ineligibilityCode(eligibleAmount.compareTo(BigDecimal.ZERO) <= 0 && !manualReviewRequired ? "NO_UNSPENT_CREDITS_TO_REVERSE" : null)
                .eligibilitySummary("Award reversal evaluated under " + policy.getPolicyCode()
                        + ": unspent=" + unspentReversible + ", projectedDeficit=" + spentDeficit
                        + ", disposition=" + disposition)
                .build();
    }

    private CreditRefundEligibilityDecisionDto evaluateReservationReleaseEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal
    ) {
        if (request.getOriginalReservationReference() == null || request.getOriginalReservationReference().isBlank()) {
            throw new ReferralDomainException("originalReservationReference is required for RESERVATION_RELEASE evaluation");
        }
        HirrCreditReservationEntity reservation = reservationRepository
                .findByReservationReference(request.getOriginalReservationReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reservation not found: " + request.getOriginalReservationReference()));

        verifyAdjustmentAuthorization(reservation.getCompanyId(), reservation.getOwnerUserId(), CreditAdjustmentCategory.RESERVATION_RELEASE, principal);

        BigDecimal remainingReserved = safeScale(reservation.getRemainingReservedAmount());
        boolean canRelease = reservation.getReservationState() == CreditReservationState.RESERVED
                && remainingReserved.compareTo(BigDecimal.ZERO) > 0;

        BigDecimal requested = request.getRequestedCreditAmount() != null
                ? safeScale(request.getRequestedCreditAmount())
                : remainingReserved;
        BigDecimal eligible = canRelease ? requested.min(remainingReserved) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return CreditRefundEligibilityDecisionDto.builder()
                .eligible(canRelease && requested.compareTo(remainingReserved) <= 0)
                .resolvedAdjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                .workflowType("RESERVATION")
                .featureType(reservation.getFeatureType() != null ? reservation.getFeatureType().name() : null)
                .accountPositionId(reservation.getAccountPositionId())
                .walletReference(reservation.getWalletReference())
                .companyId(reservation.getCompanyId())
                .ownerUserId(reservation.getOwnerUserId())
                .originalOperationReference(reservation.getBusinessOperationReference())
                .originalReservationReference(reservation.getReservationReference())
                .originalLedgerTxReference(reservation.getReservationTxReference())
                .originalCreditAmount(safeScale(reservation.getReservedCreditAmount()))
                .previouslyRefundedAmount(safeScale(reservation.getReleasedCreditAmount()))
                .remainingReversibleAmount(remainingReserved)
                .requestedCreditAmount(requested)
                .eligibleCreditAmount(eligible)
                .unspentReversibleAmount(eligible)
                .projectedUnrecoveredDeficitAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .unusedBenefitRatio(new BigDecimal("1.0000"))
                .benefitStarted(false)
                .benefitCompleted(false)
                .policyCode("POL-RESERVATION-RELEASE")
                .policyVersion(1)
                .calculationMode(CreditRefundCalculationMode.FULL_REFUND)
                .approvalRequired(false)
                .manualReviewRequired(false)
                .ineligibilityCode(!canRelease ? "RESERVATION_NOT_ACTIVE_OR_ALREADY_CONSUMED"
                        : (requested.compareTo(remainingReserved) > 0 ? "EXCEEDS_RESERVED_AMOUNT" : null))
                .eligibilitySummary(canRelease
                        ? "Active unconsumed reservation eligible for release of " + eligible + " credits"
                        : "Reservation " + reservation.getReservationReference() + " is in state " + reservation.getReservationState() + " and cannot be released as unconsumed")
                .build();
    }

    private CreditRefundEligibilityDecisionDto evaluateOperationRefundOrCancellationEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal
    ) {
        String opRef = request.getOriginalOperationReference().trim();
        LocalDateTime now = LocalDateTime.now();

        if (opRef.startsWith("CSRED-")) {
            return evaluateSubscriptionOperationEligibility(opRef, request, principal, now);
        } else if (opRef.startsWith("CARED-")) {
            return evaluateAddonOperationEligibility(opRef, request, principal, now);
        } else if (opRef.startsWith("RCROP-")) {
            return evaluateResumeOperationEligibility(opRef, request, principal, now);
        } else if (opRef.startsWith("RFCRED-")) {
            return evaluateRecruitmentOperationEligibility(opRef, request, principal, now);
        }

        // Try lookup across all 4 tables if custom prefix was used
        if (subscriptionRedemptionRepository.findByRedemptionReference(opRef).isPresent()) {
            return evaluateSubscriptionOperationEligibility(opRef, request, principal, now);
        }
        if (addonRedemptionRepository.findByRedemptionReference(opRef).isPresent()) {
            return evaluateAddonOperationEligibility(opRef, request, principal, now);
        }
        if (resumeOperationRepository.findByOperationReference(opRef).isPresent()) {
            return evaluateResumeOperationEligibility(opRef, request, principal, now);
        }
        if (recruitmentRedemptionRepository.findByRedemptionReference(opRef).isPresent()) {
            return evaluateRecruitmentOperationEligibility(opRef, request, principal, now);
        }

        throw new ReferralNotFoundException("Redemption or consumption operation not found: " + opRef);
    }

    private CreditRefundEligibilityDecisionDto evaluateSubscriptionOperationEligibility(
            String opRef,
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal,
            LocalDateTime now
    ) {
        HirrCreditSubscriptionRedemptionEntity subRed = subscriptionRedemptionRepository.findByRedemptionReference(opRef)
                .orElseThrow(() -> new ReferralNotFoundException("Subscription redemption not found: " + opRef));

        verifyAdjustmentAuthorization(subRed.getCompanyId(), subRed.getOwnerUserId(), request.getAdjustmentCategory(), principal);

        // If credits were reserved but never consumed, classify as RESERVATION_RELEASE
        if ((subRed.getConsumptionTxReference() == null || subRed.getConsumptionTxReference().isBlank())
                && subRed.getReservationReference() != null) {
            EvaluateCreditRefundEligibilityRequest relReq = EvaluateCreditRefundEligibilityRequest.builder()
                    .adjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                    .originalReservationReference(subRed.getReservationReference())
                    .originalOperationReference(opRef)
                    .requestedCreditAmount(request.getRequestedCreditAmount())
                    .reasonType(request.getReasonType())
                    .build();
            return evaluateReservationReleaseEligibility(relReq, principal);
        }

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "SUBSCRIPTION_REDEMPTION",
                request.getPolicyCodeOverride()
        );

        BigDecimal originalCredits = safeScale(subRed.getCreditsRequired());
        BigDecimal alreadyRefunded = calculateAlreadyReversedForTx(subRed.getConsumptionTxReference());
        BigDecimal remainingReversible = originalCredits.subtract(alreadyRefunded).max(BigDecimal.ZERO);

        boolean benefitStarted = subRed.getPeriodStart() == null || !now.isBefore(subRed.getPeriodStart());
        boolean benefitCompleted = subRed.getPeriodEnd() != null && !now.isBefore(subRed.getPeriodEnd());

        BigDecimal unusedRatio = new BigDecimal("1.0000");
        if (benefitCompleted) {
            unusedRatio = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        } else if (subRed.getPeriodStart() != null && subRed.getPeriodEnd() != null && now.isAfter(subRed.getPeriodStart())) {
            long totalMinutes = Math.max(1L, Duration.between(subRed.getPeriodStart(), subRed.getPeriodEnd()).toMinutes());
            long elapsedMinutes = Math.max(0L, Duration.between(subRed.getPeriodStart(), now).toMinutes());
            // Full refund within first 24 hours if configured, otherwise prorated unused ratio
            if (elapsedMinutes <= 24 * 60L) {
                unusedRatio = new BigDecimal("1.0000");
            } else {
                long remainingMinutes = Math.max(0L, totalMinutes - elapsedMinutes);
                unusedRatio = BigDecimal.valueOf(remainingMinutes)
                        .divide(BigDecimal.valueOf(totalMinutes), 4, RoundingMode.HALF_UP);
            }
        }

        return buildRedemptionEligibilityDecision(
                request,
                policy,
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "SUBSCRIPTION_REDEMPTION",
                "SUBSCRIPTION_PLAN",
                subRed.getAccountPositionId(),
                subRed.getWalletReference(),
                subRed.getCompanyId(),
                subRed.getOwnerUserId(),
                opRef,
                subRed.getReservationReference(),
                subRed.getConsumptionTxReference(),
                originalCredits,
                alreadyRefunded,
                remainingReversible,
                unusedRatio,
                benefitStarted,
                benefitCompleted
        );
    }

    private CreditRefundEligibilityDecisionDto evaluateAddonOperationEligibility(
            String opRef,
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal,
            LocalDateTime now
    ) {
        HirrCreditAddonRedemptionEntity addonRed = addonRedemptionRepository.findByRedemptionReference(opRef)
                .orElseThrow(() -> new ReferralNotFoundException("Add-on redemption not found: " + opRef));

        verifyAdjustmentAuthorization(addonRed.getCompanyId(), addonRed.getOwnerUserId(), request.getAdjustmentCategory(), principal);

        if ((addonRed.getConsumptionTxReference() == null || addonRed.getConsumptionTxReference().isBlank())
                && addonRed.getReservationReference() != null) {
            EvaluateCreditRefundEligibilityRequest relReq = EvaluateCreditRefundEligibilityRequest.builder()
                    .adjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                    .originalReservationReference(addonRed.getReservationReference())
                    .originalOperationReference(opRef)
                    .requestedCreditAmount(request.getRequestedCreditAmount())
                    .reasonType(request.getReasonType())
                    .build();
            return evaluateReservationReleaseEligibility(relReq, principal);
        }

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "ADDON_REDEMPTION",
                request.getPolicyCodeOverride()
        );

        BigDecimal originalCredits = safeScale(addonRed.getCreditsRequired());
        BigDecimal alreadyRefunded = calculateAlreadyReversedForTx(addonRed.getConsumptionTxReference());
        BigDecimal remainingReversible = originalCredits.subtract(alreadyRefunded).max(BigDecimal.ZERO);

        int grantedUnits = addonRed.getGrantedUnits() != null && addonRed.getGrantedUnits() > 0 ? addonRed.getGrantedUnits() : 1;
        int remainingUnits = grantedUnits;

        if (addonRed.getAddonPurchaseId() != null) {
            AddonPurchaseEntity purchase = addonPurchaseRepository.findById(addonRed.getAddonPurchaseId()).orElse(null);
            if (purchase != null && purchase.getRemainingCredits() != null) {
                remainingUnits = Math.max(0, Math.min(grantedUnits, purchase.getRemainingCredits()));
            }
        }

        boolean benefitStarted = remainingUnits < grantedUnits;
        boolean benefitCompleted = remainingUnits == 0
                || (addonRed.getExpiresAt() != null && !now.isBefore(addonRed.getExpiresAt()));

        BigDecimal unusedRatio = benefitCompleted
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(remainingUnits).divide(BigDecimal.valueOf(grantedUnits), 4, RoundingMode.HALF_UP);

        return buildRedemptionEligibilityDecision(
                request,
                policy,
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "ADDON_REDEMPTION",
                addonRed.getFeatureCode(),
                addonRed.getAccountPositionId(),
                addonRed.getWalletReference(),
                addonRed.getCompanyId(),
                addonRed.getOwnerUserId(),
                opRef,
                addonRed.getReservationReference(),
                addonRed.getConsumptionTxReference(),
                originalCredits,
                alreadyRefunded,
                remainingReversible,
                unusedRatio,
                benefitStarted,
                benefitCompleted
        );
    }

    private CreditRefundEligibilityDecisionDto evaluateResumeOperationEligibility(
            String opRef,
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal,
            LocalDateTime now
    ) {
        HirrCreditResumeOperationEntity resumeOp = resumeOperationRepository.findByOperationReference(opRef)
                .orElseThrow(() -> new ReferralNotFoundException("Resume credit operation not found: " + opRef));

        verifyAdjustmentAuthorization(resumeOp.getCompanyId(), resumeOp.getOwnerUserId(), request.getAdjustmentCategory(), principal);

        if ((resumeOp.getConsumptionLedgerTxRef() == null || resumeOp.getConsumptionLedgerTxRef().isBlank())
                && resumeOp.getReservationReference() != null) {
            EvaluateCreditRefundEligibilityRequest relReq = EvaluateCreditRefundEligibilityRequest.builder()
                    .adjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                    .originalReservationReference(resumeOp.getReservationReference())
                    .originalOperationReference(opRef)
                    .requestedCreditAmount(request.getRequestedCreditAmount())
                    .reasonType(request.getReasonType())
                    .build();
            return evaluateReservationReleaseEligibility(relReq, principal);
        }

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND,
                "RESUME_OPERATION",
                request.getPolicyCodeOverride()
        );

        BigDecimal originalCredits = safeScale(resumeOp.getCreditsConsumed().compareTo(BigDecimal.ZERO) > 0
                ? resumeOp.getCreditsConsumed()
                : resumeOp.getCreditsRequired());
        BigDecimal alreadyRefunded = calculateAlreadyReversedForTx(resumeOp.getConsumptionLedgerTxRef());
        BigDecimal remainingReversible = originalCredits.subtract(alreadyRefunded).max(BigDecimal.ZERO);

        boolean benefitCompleted = resumeOp.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED;
        boolean benefitStarted = resumeOp.getOperationStatus() == ResumeCreditOperationStatus.PROCESSING || benefitCompleted;
        BigDecimal unusedRatio = benefitCompleted
                ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : new BigDecimal("1.0000");

        return buildRedemptionEligibilityDecision(
                request,
                policy,
                CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND,
                "RESUME_OPERATION",
                resumeOp.getFeatureType() != null ? resumeOp.getFeatureType().name() : resumeOp.getFeatureCode(),
                resumeOp.getAccountPositionId(),
                resumeOp.getWalletReference(),
                resumeOp.getCompanyId(),
                resumeOp.getOwnerUserId(),
                opRef,
                resumeOp.getReservationReference(),
                resumeOp.getConsumptionLedgerTxRef(),
                originalCredits,
                alreadyRefunded,
                remainingReversible,
                unusedRatio,
                benefitStarted,
                benefitCompleted
        );
    }

    private CreditRefundEligibilityDecisionDto evaluateRecruitmentOperationEligibility(
            String opRef,
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal,
            LocalDateTime now
    ) {
        HirrCreditRecruitmentFeatureRedemptionEntity recRed = recruitmentRedemptionRepository.findByRedemptionReference(opRef)
                .orElseThrow(() -> new ReferralNotFoundException("Recruitment feature redemption not found: " + opRef));

        verifyAdjustmentAuthorization(recRed.getCompanyId(), recRed.getOwnerUserId(), request.getAdjustmentCategory(), principal);

        if ((recRed.getConsumptionLedgerTxRef() == null || recRed.getConsumptionLedgerTxRef().isBlank())
                && recRed.getReservationReference() != null) {
            EvaluateCreditRefundEligibilityRequest relReq = EvaluateCreditRefundEligibilityRequest.builder()
                    .adjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                    .originalReservationReference(recRed.getReservationReference())
                    .originalOperationReference(opRef)
                    .requestedCreditAmount(request.getRequestedCreditAmount())
                    .reasonType(request.getReasonType())
                    .build();
            return evaluateReservationReleaseEligibility(relReq, principal);
        }

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "RECRUITMENT_FEATURE",
                request.getPolicyCodeOverride()
        );

        BigDecimal originalCredits = safeScale(recRed.getCreditsConsumed().compareTo(BigDecimal.ZERO) > 0
                ? recRed.getCreditsConsumed()
                : recRed.getCreditsRequired());
        BigDecimal alreadyRefunded = calculateAlreadyReversedForTx(recRed.getConsumptionLedgerTxRef());
        BigDecimal remainingReversible = originalCredits.subtract(alreadyRefunded).max(BigDecimal.ZERO);

        boolean benefitStarted = recRed.getEffectiveFrom() == null || !now.isBefore(recRed.getEffectiveFrom());
        boolean benefitCompleted = (recRed.getExpiresAt() != null && !now.isBefore(recRed.getExpiresAt()))
                || recRed.getActivationStatus() == RecruitmentFeatureActivationStatus.EXPIRED;

        BigDecimal unusedRatio = new BigDecimal("1.0000");
        if (benefitCompleted) {
            unusedRatio = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        } else if (recRed.getEffectiveFrom() != null && recRed.getExpiresAt() != null && now.isAfter(recRed.getEffectiveFrom())) {
            long totalHours = Math.max(1L, Duration.between(recRed.getEffectiveFrom(), recRed.getExpiresAt()).toHours());
            long remainingHours = Math.max(0L, Duration.between(now, recRed.getExpiresAt()).toHours());
            unusedRatio = BigDecimal.valueOf(remainingHours)
                    .divide(BigDecimal.valueOf(totalHours), 4, RoundingMode.HALF_UP);
        }

        return buildRedemptionEligibilityDecision(
                request,
                policy,
                CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT,
                "RECRUITMENT_FEATURE",
                recRed.getFeatureType() != null ? recRed.getFeatureType().name() : recRed.getFeatureCode(),
                recRed.getAccountPositionId(),
                recRed.getWalletReference(),
                recRed.getCompanyId(),
                recRed.getOwnerUserId(),
                opRef,
                recRed.getReservationReference(),
                recRed.getConsumptionLedgerTxRef(),
                originalCredits,
                alreadyRefunded,
                remainingReversible,
                unusedRatio,
                benefitStarted,
                benefitCompleted
        );
    }

    private CreditRefundEligibilityDecisionDto evaluateDirectLedgerTxRefundEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            UserPrincipal principal
    ) {
        HirrCreditLedgerTransactionEntity origTx = ledgerTransactionRepository
                .findByTransactionReference(request.getOriginalLedgerTxReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException("Original ledger transaction not found: " + request.getOriginalLedgerTxReference()));

        verifyAdjustmentAuthorization(origTx.getCompanyId(), origTx.getOwnerUserId(), request.getAdjustmentCategory(), principal);

        if (origTx.getTransactionType() == HirrCreditTransactionType.REFERRAL_CREDIT_AWARD
                || origTx.getTransactionType() == HirrCreditTransactionType.PROMOTIONAL_CREDIT_AWARD) {
            if (origTx.getCreditAwardReference() != null) {
                EvaluateCreditRefundEligibilityRequest awardReq = EvaluateCreditRefundEligibilityRequest.builder()
                        .adjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                        .originalAwardReference(origTx.getCreditAwardReference())
                        .originalLedgerTxReference(origTx.getTransactionReference())
                        .requestedCreditAmount(request.getRequestedCreditAmount())
                        .reasonType(request.getReasonType())
                        .policyCodeOverride(request.getPolicyCodeOverride())
                        .spentCreditReversalModeOverride(request.getSpentCreditReversalModeOverride())
                        .build();
                return evaluateAwardReversalEligibility(awardReq, principal);
            }
        }

        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(origTx.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found for ledger transaction"));

        CreditAdjustmentCategory resolvedCat = request.getAdjustmentCategory() == CreditAdjustmentCategory.ADMINISTRATIVE_CORRECTION
                ? CreditAdjustmentCategory.ADMINISTRATIVE_CORRECTION
                : CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND;

        HirrCreditRefundPolicyEntity policy = resolveApplicablePolicy(
                resolvedCat,
                request.getWorkflowType() != null ? request.getWorkflowType() : "GENERAL_LEDGER",
                request.getPolicyCodeOverride()
        );

        BigDecimal originalCredits = safeScale(origTx.getCreditQuantity());
        BigDecimal alreadyRefunded = calculateAlreadyReversedForTx(origTx.getTransactionReference());
        BigDecimal remainingReversible = originalCredits.subtract(alreadyRefunded).max(BigDecimal.ZERO);

        return buildRedemptionEligibilityDecision(
                request,
                policy,
                resolvedCat,
                request.getWorkflowType() != null ? request.getWorkflowType() : "GENERAL_LEDGER",
                null,
                wallet.getId(),
                wallet.getAccountReference(),
                wallet.getCompanyId(),
                wallet.getOwnerUserId(),
                request.getOriginalOperationReference(),
                request.getOriginalReservationReference(),
                origTx.getTransactionReference(),
                originalCredits,
                alreadyRefunded,
                remainingReversible,
                new BigDecimal("1.0000"),
                false,
                false
        );
    }

    private CreditRefundEligibilityDecisionDto buildRedemptionEligibilityDecision(
            EvaluateCreditRefundEligibilityRequest request,
            HirrCreditRefundPolicyEntity policy,
            CreditAdjustmentCategory category,
            String workflowType,
            String featureType,
            Long accountPositionId,
            String walletReference,
            Long companyId,
            Long ownerUserId,
            String operationReference,
            String reservationReference,
            String consumptionTxReference,
            BigDecimal originalCredits,
            BigDecimal alreadyRefunded,
            BigDecimal remainingReversible,
            BigDecimal unusedRatio,
            boolean benefitStarted,
            boolean benefitCompleted
    ) {
        if (consumptionTxReference == null || consumptionTxReference.isBlank()) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalReservationReference(reservationReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("NO_CONSUMED_CREDITS_TO_REFUND")
                    .eligibilitySummary("Operation " + operationReference + " has no committed credit consumption transaction to refund")
                    .build();
        }

        if (remainingReversible.compareTo(BigDecimal.ZERO) <= 0) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalReservationReference(reservationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("ALREADY_FULLY_REFUNDED")
                    .eligibilitySummary("Original consumption transaction " + consumptionTxReference + " has already been fully refunded")
                    .build();
        }

        if (policy.getCalculationMode() == CreditRefundCalculationMode.NO_REFUND) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(remainingReversible)
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("POLICY_NO_REFUND")
                    .eligibilitySummary("Policy " + policy.getPolicyCode() + " does not permit credit refunds for " + workflowType)
                    .build();
        }

        if (benefitCompleted && !Boolean.TRUE.equals(policy.getAllowAfterBenefitCompleted())) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(remainingReversible)
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .unusedBenefitRatio(unusedRatio)
                    .benefitStarted(benefitStarted)
                    .benefitCompleted(true)
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("BENEFIT_ALREADY_COMPLETED_OR_CONSUMED")
                    .eligibilitySummary("Benefit for " + operationReference + " has already completed or been fully consumed; ineligible under " + policy.getPolicyCode())
                    .build();
        }

        if (benefitStarted && !Boolean.TRUE.equals(policy.getAllowAfterBenefitStarted())) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(remainingReversible)
                    .eligibleCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .unusedBenefitRatio(unusedRatio)
                    .benefitStarted(true)
                    .benefitCompleted(benefitCompleted)
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("BENEFIT_ALREADY_STARTED")
                    .eligibilitySummary("Benefit for " + operationReference + " has already started; ineligible under " + policy.getPolicyCode())
                    .build();
        }

        // Calculate policy-capped maximum eligible refund
        BigDecimal policyMaxRefund;
        if (policy.getCalculationMode() == CreditRefundCalculationMode.PRORATED_UNUSED) {
            policyMaxRefund = originalCredits.multiply(unusedRatio).setScale(2, RoundingMode.HALF_UP);
        } else if (policy.getCalculationMode() == CreditRefundCalculationMode.FIXED_PERCENTAGE) {
            BigDecimal pctFactor = policy.getMaxRefundPercentage().divide(new BigDecimal("100.00"), 4, RoundingMode.HALF_UP);
            policyMaxRefund = originalCredits.multiply(pctFactor).setScale(2, RoundingMode.HALF_UP);
        } else {
            BigDecimal pctFactor = policy.getMaxRefundPercentage().divide(new BigDecimal("100.00"), 4, RoundingMode.HALF_UP);
            policyMaxRefund = originalCredits.multiply(pctFactor).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal maxEligibleNow = policyMaxRefund.min(remainingReversible).max(BigDecimal.ZERO);
        BigDecimal requested = request.getRequestedCreditAmount() != null
                ? safeScale(request.getRequestedCreditAmount())
                : maxEligibleNow;

        if (request.getRequestedCreditAmount() != null && requested.compareTo(remainingReversible) > 0) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(remainingReversible)
                    .requestedCreditAmount(requested)
                    .eligibleCreditAmount(maxEligibleNow)
                    .unusedBenefitRatio(unusedRatio)
                    .benefitStarted(benefitStarted)
                    .benefitCompleted(benefitCompleted)
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("EXCEEDS_REMAINING_REFUNDABLE_AMOUNT")
                    .eligibilitySummary("Requested refund (" + requested + ") exceeds remaining refundable credits (" + remainingReversible + ")")
                    .build();
        }

        if (request.getRequestedCreditAmount() != null
                && requested.compareTo(originalCredits) < 0
                && !Boolean.TRUE.equals(policy.getAllowPartialRefund())) {
            return CreditRefundEligibilityDecisionDto.builder()
                    .eligible(false)
                    .resolvedAdjustmentCategory(category)
                    .workflowType(workflowType)
                    .featureType(featureType)
                    .accountPositionId(accountPositionId)
                    .walletReference(walletReference)
                    .companyId(companyId)
                    .ownerUserId(ownerUserId)
                    .originalOperationReference(operationReference)
                    .originalLedgerTxReference(consumptionTxReference)
                    .originalCreditAmount(originalCredits)
                    .previouslyRefundedAmount(alreadyRefunded)
                    .remainingReversibleAmount(remainingReversible)
                    .requestedCreditAmount(requested)
                    .eligibleCreditAmount(maxEligibleNow)
                    .policyCode(policy.getPolicyCode())
                    .policyVersion(policy.getPolicyVersion())
                    .calculationMode(policy.getCalculationMode())
                    .ineligibilityCode("PARTIAL_REFUND_NOT_ALLOWED")
                    .eligibilitySummary("Policy " + policy.getPolicyCode() + " does not permit partial refunds")
                    .build();
        }

        BigDecimal finalEligible = requested.min(maxEligibleNow);
        boolean isEligible = finalEligible.compareTo(BigDecimal.ZERO) > 0;
        boolean approvalRequired = finalEligible.compareTo(policy.getApprovalRequiredThresholdCredits()) >= 0;

        return CreditRefundEligibilityDecisionDto.builder()
                .eligible(isEligible)
                .resolvedAdjustmentCategory(category)
                .workflowType(workflowType)
                .featureType(featureType)
                .accountPositionId(accountPositionId)
                .walletReference(walletReference)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .originalOperationReference(operationReference)
                .originalReservationReference(reservationReference)
                .originalLedgerTxReference(consumptionTxReference)
                .originalCreditAmount(originalCredits)
                .previouslyRefundedAmount(alreadyRefunded)
                .remainingReversibleAmount(remainingReversible)
                .requestedCreditAmount(requested)
                .eligibleCreditAmount(finalEligible)
                .unspentReversibleAmount(finalEligible)
                .projectedUnrecoveredDeficitAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .unusedBenefitRatio(unusedRatio)
                .benefitStarted(benefitStarted)
                .benefitCompleted(benefitCompleted)
                .policyCode(policy.getPolicyCode())
                .policyVersion(policy.getPolicyVersion())
                .calculationMode(policy.getCalculationMode())
                .approvalRequired(approvalRequired)
                .manualReviewRequired(false)
                .ineligibilityCode(!isEligible ? "ZERO_ELIGIBLE_REFUND" : null)
                .eligibilitySummary("Eligible refund of " + finalEligible + " credits under " + policy.getPolicyCode()
                        + " (mode=" + policy.getCalculationMode() + ", unusedRatio=" + unusedRatio + ")")
                .build();
    }

    // =========================================================================
    // 3. SUBMIT REFUND, CANCELLATION ADJUSTMENT OR AWARD REVERSAL REQUEST
    // =========================================================================

    @Override
    @Transactional
    public CreditRefundRequestResultDto submitRefundOrReversalRequest(
            SubmitCreditRefundOrReversalRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null) {
            throw new ReferralDomainException("SubmitCreditRefundOrReversalRequest cannot be null");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required");
        }
        if (request.getReasonType() == null || request.getReasonNotes() == null || request.getReasonNotes().isBlank()) {
            throw new ReferralDomainException("reasonType and reasonNotes are required");
        }

        String idemKey = request.getIdempotencyKey().trim();
        String fingerprint = buildRequestFingerprint(request);

        Optional<HirrCreditRefundRequestEntity> existingOpt = refundRequestRepository.findByIdempotencyKey(idemKey);
        if (existingOpt.isPresent()) {
            HirrCreditRefundRequestEntity existing = existingOpt.get();
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ReferralDomainException("Idempotency key '" + idemKey + "' was previously used with a different refund/reversal request payload");
            }
            HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(existing.getAccountPositionId()).orElse(null);
            return toResultDto(existing, wallet, true);
        }

        // Evaluate eligibility
        EvaluateCreditRefundEligibilityRequest evalReq = EvaluateCreditRefundEligibilityRequest.builder()
                .adjustmentCategory(request.getAdjustmentCategory())
                .workflowType(request.getWorkflowType())
                .originalOperationReference(request.getOriginalOperationReference())
                .originalAwardReference(request.getOriginalAwardReference())
                .originalReservationReference(request.getOriginalReservationReference())
                .originalLedgerTxReference(request.getOriginalLedgerTxReference())
                .requestedCreditAmount(request.getRequestedCreditAmount())
                .reasonType(request.getReasonType())
                .policyCodeOverride(request.getPolicyCodeOverride())
                .spentCreditReversalModeOverride(request.getSpentCreditReversalModeOverride())
                .build();

        CreditRefundEligibilityDecisionDto decision = evaluateEligibilityInternal(evalReq, principal);
        if (!decision.isEligible()) {
            throw new ReferralDomainException("Credit refund/reversal request is ineligible ("
                    + decision.getIneligibilityCode() + "): " + decision.getEligibilitySummary());
        }

        String reqRef = "CREF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(decision.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found"));

        HirrCreditRefundRequestEntity entity = HirrCreditRefundRequestEntity.builder()
                .requestReference(reqRef)
                .adjustmentCategory(decision.getResolvedAdjustmentCategory())
                .workflowType(decision.getWorkflowType())
                .featureType(decision.getFeatureType())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(wallet.getAccountType())
                .companyId(decision.getCompanyId())
                .ownerUserId(decision.getOwnerUserId())
                .originalOperationReference(decision.getOriginalOperationReference())
                .originalAwardReference(decision.getOriginalAwardReference())
                .originalReservationReference(decision.getOriginalReservationReference())
                .originalLedgerTxReference(decision.getOriginalLedgerTxReference())
                .originalCreditAmount(safeScale(decision.getOriginalCreditAmount()))
                .previouslyRefundedAmount(safeScale(decision.getPreviouslyRefundedAmount()))
                .requestedCreditAmount(safeScale(decision.getRequestedCreditAmount()))
                .eligibleCreditAmount(safeScale(decision.getEligibleCreditAmount()))
                .approvedCreditAmount(safeScale(decision.getEligibleCreditAmount()))
                .unspentReversedAmount(safeScale(decision.getUnspentReversibleAmount()))
                .unrecoveredDeficitAmount(safeScale(decision.getProjectedUnrecoveredDeficitAmount()))
                .unusedBenefitRatio(decision.getUnusedBenefitRatio())
                .benefitStarted(decision.isBenefitStarted())
                .benefitCompleted(decision.isBenefitCompleted())
                .entitlementRevoked(false)
                .policyCode(decision.getPolicyCode())
                .policyVersion(decision.getPolicyVersion())
                .calculationMode(decision.getCalculationMode())
                .spentCreditHandlingMode(decision.getSpentCreditHandlingMode())
                .reversalDisposition(decision.getReversalDisposition())
                .requestStatus(CreditRefundRequestStatus.ELIGIBILITY_CHECKED)
                .reasonType(request.getReasonType())
                .reasonNotes(request.getReasonNotes().trim())
                .eligibilitySummary(decision.getEligibilitySummary())
                .approvalRequired(decision.isApprovalRequired())
                .requestedByUserId(principal.getId())
                .requestedByRole(principal.getRole().name())
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .build();

        if (decision.isManualReviewRequired()) {
            entity.setRequestStatus(CreditRefundRequestStatus.MANUAL_REVIEW_REQUIRED);
            HirrCreditRefundRequestEntity savedManual = refundRequestRepository.save(entity);
            recordAuditLog(
                    savedManual.getId(),
                    savedManual.getCompanyId(),
                    principal.getId(),
                    principal.getRole().name(),
                    "REFUND_REQUEST_MANUAL_REVIEW_REQUIRED",
                    CreditRefundRequestStatus.REQUESTED.name(),
                    CreditRefundRequestStatus.MANUAL_REVIEW_REQUIRED.name(),
                    "Request " + reqRef + " escalated to MANUAL_REVIEW_REQUIRED: " + decision.getEligibilitySummary(),
                    reqRef
            );
            return toResultDto(savedManual, wallet, false);
        }

        if (decision.isApprovalRequired()) {
            entity.setRequestStatus(CreditRefundRequestStatus.PENDING_APPROVAL);
            HirrCreditRefundRequestEntity savedPending = refundRequestRepository.save(entity);
            recordAuditLog(
                    savedPending.getId(),
                    savedPending.getCompanyId(),
                    principal.getId(),
                    principal.getRole().name(),
                    "REFUND_REQUEST_PENDING_APPROVAL",
                    CreditRefundRequestStatus.REQUESTED.name(),
                    CreditRefundRequestStatus.PENDING_APPROVAL.name(),
                    "Request " + reqRef + " for " + savedPending.getEligibleCreditAmount() + " credits queued for approval",
                    reqRef
            );
            return toResultDto(savedPending, wallet, false);
        }

        // Auto-approved below threshold: execute settlement immediately
        entity.setRequestStatus(CreditRefundRequestStatus.APPROVED);
        HirrCreditRefundRequestEntity saved = refundRequestRepository.save(entity);
        return executeApprovedRefundOrReversal(saved, authentication, principal);
    }

    // =========================================================================
    // 4. REVIEW / APPROVE / REJECT PENDING REQUEST (SEPARATION OF DUTIES)
    // =========================================================================

    @Override
    @Transactional
    public CreditRefundRequestResultDto reviewRefundOrReversalRequest(
            String requestReference,
            ApproveOrRejectCreditRefundRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (requestReference == null || requestReference.isBlank()) {
            throw new ReferralDomainException("requestReference is required");
        }
        if (request == null || request.getApproved() == null || request.getReviewNotes() == null || request.getReviewNotes().isBlank()) {
            throw new ReferralDomainException("approved flag and reviewNotes are required");
        }

        HirrCreditRefundRequestEntity refundReq = refundRequestRepository
                .findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Refund/reversal request not found: " + requestReference));

        verifyReviewerAuthorization(refundReq, principal);

        if (refundReq.getRequestStatus() == CreditRefundRequestStatus.COMPLETED
                || refundReq.getRequestStatus() == CreditRefundRequestStatus.PARTIALLY_COMPLETED
                || refundReq.getRequestStatus() == CreditRefundRequestStatus.REJECTED) {
            HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(refundReq.getAccountPositionId()).orElse(null);
            return toResultDto(refundReq, wallet, true);
        }

        if (refundReq.getRequestStatus() != CreditRefundRequestStatus.PENDING_APPROVAL
                && refundReq.getRequestStatus() != CreditRefundRequestStatus.MANUAL_REVIEW_REQUIRED) {
            throw new ReferralDomainException("Refund request " + requestReference + " is in state "
                    + refundReq.getRequestStatus() + " and cannot be reviewed");
        }

        // Separation of duties check: requester cannot self-approve unless SUPER_ADMIN
        HirrCreditRefundPolicyEntity policy = refundPolicyRepository
                .findByPolicyCodeAndPolicyVersion(refundReq.getPolicyCode(), refundReq.getPolicyVersion())
                .orElse(null);
        boolean requireSoD = policy == null || Boolean.TRUE.equals(policy.getRequireSeparationOfDuties());
        if (requireSoD
                && refundReq.getRequestedByUserId() != null
                && refundReq.getRequestedByUserId().equals(principal.getId())
                && principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.SYSTEM_ADMIN) {
            throw new ReferralAccessDeniedException("Separation of duties violation: requester cannot approve or reject their own credit refund/reversal request");
        }

        refundReq.setReviewedByUserId(principal.getId());
        refundReq.setReviewedByRole(principal.getRole().name());
        refundReq.setReviewedAt(LocalDateTime.now());
        refundReq.setReviewNotes(request.getReviewNotes().trim());

        if (!Boolean.TRUE.equals(request.getApproved())) {
            String prev = refundReq.getRequestStatus().name();
            refundReq.setRequestStatus(CreditRefundRequestStatus.REJECTED);
            refundReq.setApprovedCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            HirrCreditRefundRequestEntity savedRejected = refundRequestRepository.save(refundReq);

            recordAuditLog(
                    savedRejected.getId(),
                    savedRejected.getCompanyId(),
                    principal.getId(),
                    principal.getRole().name(),
                    "REJECT_CREDIT_REFUND_REQUEST",
                    prev,
                    CreditRefundRequestStatus.REJECTED.name(),
                    "Rejected credit refund/reversal request " + requestReference + ": " + request.getReviewNotes(),
                    requestReference
            );
            HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(savedRejected.getAccountPositionId()).orElse(null);
            return toResultDto(savedRejected, wallet, false);
        }

        if (request.getApprovedCreditAmountOverride() != null) {
            BigDecimal overrideAmt = safeScale(request.getApprovedCreditAmountOverride());
            if (overrideAmt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ReferralDomainException("approvedCreditAmountOverride must be strictly greater than zero");
            }
            BigDecimal maxAllowed = refundReq.getOriginalCreditAmount()
                    .subtract(refundReq.getPreviouslyRefundedAmount())
                    .max(BigDecimal.ZERO);
            if (overrideAmt.compareTo(maxAllowed) > 0) {
                throw new ReferralDomainException("approvedCreditAmountOverride (" + overrideAmt
                        + ") exceeds remaining refundable amount (" + maxAllowed + ")");
            }
            refundReq.setApprovedCreditAmount(overrideAmt);
        }

        refundReq.setRequestStatus(CreditRefundRequestStatus.APPROVED);
        HirrCreditRefundRequestEntity savedApproved = refundRequestRepository.save(refundReq);
        return executeApprovedRefundOrReversal(savedApproved, authentication, principal);
    }

    // =========================================================================
    // 5. RETRY / RECOVER INTERRUPTED REFUND REQUEST
    // =========================================================================

    @Override
    @Transactional
    public CreditRefundRequestResultDto retryInterruptedRefundRequest(
            String requestReference,
            String idempotencyKey,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRefundRequestEntity refundReq = refundRequestRepository
                .findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Refund request not found: " + requestReference));

        verifyReviewerAuthorization(refundReq, principal);

        if (refundReq.getRequestStatus() == CreditRefundRequestStatus.COMPLETED
                || refundReq.getRequestStatus() == CreditRefundRequestStatus.PARTIALLY_COMPLETED) {
            HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(refundReq.getAccountPositionId()).orElse(null);
            return toResultDto(refundReq, wallet, true);
        }

        if (refundReq.getRequestStatus() != CreditRefundRequestStatus.APPROVED
                && refundReq.getRequestStatus() != CreditRefundRequestStatus.PROCESSING
                && refundReq.getRequestStatus() != CreditRefundRequestStatus.FAILED) {
            throw new ReferralDomainException("Refund request " + requestReference + " in state "
                    + refundReq.getRequestStatus() + " is not eligible for recovery retry");
        }

        refundReq.setRetryCount((refundReq.getRetryCount() != null ? refundReq.getRetryCount() : 0) + 1);
        return executeApprovedRefundOrReversal(refundReq, authentication, principal);
    }

    // =========================================================================
    // 6. CANCELLATION INTEGRATION ACROSS MODULES 66–69
    // =========================================================================

    @Override
    @Transactional
    public CreditRefundRequestResultDto processRedemptionCancellationAdjustment(
            String operationReference,
            BigDecimal requestedRefundAmount,
            CreditReversalReasonType reasonType,
            String reasonNotes,
            String idempotencyKey,
            Authentication authentication
    ) {
        if (operationReference == null || operationReference.isBlank()) {
            throw new ReferralDomainException("operationReference is required");
        }
        String opRef = operationReference.trim();
        CreditAdjustmentCategory category = opRef.startsWith("RCROP-")
                ? CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND
                : CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT;

        CreditReversalReasonType resolvedReason = reasonType != null
                ? reasonType
                : (opRef.startsWith("CSRED-") ? CreditReversalReasonType.SUBSCRIPTION_CANCELLATION_REFUND
                : (opRef.startsWith("RFCRED-") ? CreditReversalReasonType.CAMPAIGN_CANCELLATION
                : CreditReversalReasonType.REFUND_MERCHANDISE_OR_SERVICE));

        SubmitCreditRefundOrReversalRequest submitReq = SubmitCreditRefundOrReversalRequest.builder()
                .adjustmentCategory(category)
                .originalOperationReference(opRef)
                .requestedCreditAmount(requestedRefundAmount)
                .reasonType(resolvedReason)
                .reasonNotes(reasonNotes != null && !reasonNotes.isBlank() ? reasonNotes : "Cancellation adjustment for " + opRef)
                .idempotencyKey(idempotencyKey)
                .build();

        return submitRefundOrReversalRequest(submitReq, authentication);
    }

    // =========================================================================
    // 7. READ QUERIES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CreditRefundRequestResultDto getRefundRequestByReference(
            String requestReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRefundRequestEntity entity = refundRequestRepository
                .findByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Refund request not found: " + requestReference));

        verifyAdjustmentAuthorization(entity.getCompanyId(), entity.getOwnerUserId(), entity.getAdjustmentCategory(), principal);
        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(entity.getAccountPositionId()).orElse(null);
        return toResultDto(entity, wallet, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditRefundRequestResultDto> listRefundRequests(
            Long accountPositionId,
            Long companyId,
            Long ownerUserId,
            CreditRefundRequestStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        verifyAdjustmentAuthorization(companyId, ownerUserId, CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND, principal);

        Page<HirrCreditRefundRequestEntity> page;
        if (accountPositionId != null) {
            page = refundRequestRepository.findByAccountPositionIdOrderByCreatedAtDesc(accountPositionId, pageable);
        } else if (companyId != null) {
            page = refundRequestRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
        } else if (ownerUserId != null) {
            page = refundRequestRepository.findByOwnerUserIdOrderByCreatedAtDesc(ownerUserId, pageable);
        } else if (status != null) {
            page = refundRequestRepository.findByRequestStatusOrderByCreatedAtDesc(status, pageable);
        } else {
            if (!isPlatformAdmin(principal)) {
                page = refundRequestRepository.findByOwnerUserIdOrderByCreatedAtDesc(principal.getId(), pageable);
            } else {
                page = refundRequestRepository.findAll(pageable);
            }
        }
        return page.map(r -> {
            HirrCreditAccountPositionEntity w = accountPositionRepository.findById(r.getAccountPositionId()).orElse(null);
            return toResultDto(r, w, false);
        });
    }

    // =========================================================================
    // 8. INTERNAL EXECUTION ENGINE FOR APPROVED REQUESTS
    // =========================================================================

    private CreditRefundRequestResultDto executeApprovedRefundOrReversal(
            HirrCreditRefundRequestEntity refundReq,
            Authentication authentication,
            UserPrincipal principal
    ) {
        refundReq.setRequestStatus(CreditRefundRequestStatus.PROCESSING);
        LocalDateTime now = LocalDateTime.now();

        try {
            if (refundReq.getAdjustmentCategory() == CreditAdjustmentCategory.RESERVATION_RELEASE) {
                executeReservationReleaseSettlement(refundReq, authentication, now);
            } else if (refundReq.getAdjustmentCategory() == CreditAdjustmentCategory.AWARD_REVERSAL) {
                executeAwardReversalSettlement(refundReq, authentication, principal, now);
            } else {
                executeConsumedCreditRefundSettlement(refundReq, authentication, now);
            }

            refundReq.setCompletedAt(now);
            refundReq.setFailureCode(null);
            refundReq.setFailureReason(null);
            HirrCreditRefundRequestEntity saved = refundRequestRepository.save(refundReq);

            recordAuditLog(
                    saved.getId(),
                    saved.getCompanyId(),
                    principal.getId(),
                    principal.getRole().name(),
                    "COMPLETE_CREDIT_REFUND_OR_REVERSAL",
                    CreditRefundRequestStatus.PROCESSING.name(),
                    saved.getRequestStatus().name(),
                    "Completed " + saved.getAdjustmentCategory() + " request " + saved.getRequestReference()
                            + " (approved=" + saved.getApprovedCreditAmount()
                            + ", compTx=" + saved.getCompensatingLedgerTxReference()
                            + ", relTx=" + saved.getReservationReleaseTxReference() + ")",
                    saved.getRequestReference()
            );

            HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(saved.getAccountPositionId()).orElse(null);
            return toResultDto(saved, wallet, false);
        } catch (Exception ex) {
            log.error("Failed executing credit refund/reversal request ref={}: {}", refundReq.getRequestReference(), ex.getMessage());
            refundReq.setRequestStatus(CreditRefundRequestStatus.FAILED);
            refundReq.setFailureCode("SETTLEMENT_EXECUTION_ERROR");
            refundReq.setFailureReason(ex.getMessage());
            refundRequestRepository.save(refundReq);
            throw ex;
        }
    }

    private void executeReservationReleaseSettlement(
            HirrCreditRefundRequestEntity refundReq,
            Authentication authentication,
            LocalDateTime now
    ) {
        ReleaseCreditReservationRequest relReq = ReleaseCreditReservationRequest.builder()
                .reservationReference(refundReq.getOriginalReservationReference())
                .releaseAmount(refundReq.getApprovedCreditAmount())
                .releaseReason(refundReq.getReasonNotes())
                .idempotencyKey("M71-REL-" + refundReq.getRequestReference())
                .build();

        CreditReservationReleaseResultDto relResult = reservationService.releaseReservation(relReq, authentication);
        refundReq.setReservationReleaseTxReference(relResult.getReleaseLedgerTxReference());
        refundReq.setUnspentReversedAmount(relResult.getReleasedAmount());
        refundReq.setEntitlementRevoked(true);
        refundReq.setRequestStatus(CreditRefundRequestStatus.COMPLETED);

        if (refundReq.getOriginalOperationReference() != null) {
            synchronizeDownstreamCancellationState(refundReq, null, relResult.getReleaseLedgerTxReference(), now);
        }
    }

    private void executeAwardReversalSettlement(
            HirrCreditRefundRequestEntity refundReq,
            Authentication authentication,
            UserPrincipal principal,
            LocalDateTime now
    ) {
        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(refundReq.getOriginalAwardReference())
                .orElseThrow(() -> new ReferralNotFoundException("Award not found: " + refundReq.getOriginalAwardReference()));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findWithLockById(award.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found for award"));

        BigDecimal targetReversalAmount = refundReq.getApprovedCreditAmount();
        boolean isPending = award.getLifecycleState() == CreditRewardLifecycleState.PENDING;
        BigDecimal walletPoolBefore = isPending ? safeScale(wallet.getPendingCredits()) : safeScale(wallet.getAvailableCredits());

        BigDecimal actualLedgerReversalAmount = targetReversalAmount;
        if (!isPending && refundReq.getSpentCreditHandlingMode() == SpentCreditReversalPolicyMode.REVERSE_UNSPENT_ONLY) {
            actualLedgerReversalAmount = targetReversalAmount.min(walletPoolBefore);
        }

        BigDecimal unspentReversed = actualLedgerReversalAmount.min(walletPoolBefore);
        BigDecimal unrecoveredDeficit = actualLedgerReversalAmount.subtract(unspentReversed).max(BigDecimal.ZERO);

        if (actualLedgerReversalAmount.compareTo(BigDecimal.ZERO) > 0) {
            HirrCreditLedgerTransactionEntity origAwardTx = award.getLedgerTransactionReference() != null
                    ? ledgerTransactionRepository.findByTransactionReference(award.getLedgerTransactionReference()).orElse(null)
                    : null;

            RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .accountType(wallet.getAccountType())
                    .ownerUserId(wallet.getOwnerUserId())
                    .companyId(wallet.getCompanyId())
                    .creditAwardId(award.getId())
                    .creditAwardReference(award.getCreditAwardReference())
                    .referralSubmissionId(award.getReferralSubmissionId())
                    .transactionType(HirrCreditTransactionType.REWARD_REVERSAL)
                    .sourceType(award.getSourceType())
                    .rewardUnitType(award.getRewardUnitType())
                    .creditQuantity(actualLedgerReversalAmount)
                    .targetLifecycleState(isPending ? CreditRewardLifecycleState.PENDING : CreditRewardLifecycleState.REVERSED)
                    .policyReference(refundReq.getPolicyCode())
                    .policyVersion(refundReq.getPolicyVersion())
                    .compensatedTransactionId(origAwardTx != null ? origAwardTx.getId() : null)
                    .relatedTransactionReference(award.getLedgerTransactionReference())
                    .sourceEventReference(refundReq.getRequestReference())
                    .reason("Module 71 Award Reversal (" + refundReq.getReasonType() + "): " + refundReq.getReasonNotes())
                    .idempotencyKey("M71-AWD-REV-" + refundReq.getRequestReference())
                    .actorUserId(principal.getId())
                    .actorRole(principal.getRole().name())
                    .build();

            HirrCreditLedgerTransactionDto compTx = ledgerService.recordTransaction(ledgerReq, authentication);
            refundReq.setCompensatingLedgerTxReference(compTx.getTransactionReference());
        }

        // Update ReferralCreditAwardRecordEntity
        BigDecimal newReversed = safeScale(award.getReversedCreditQuantity()).add(actualLedgerReversalAmount);
        award.setReversedCreditQuantity(newReversed);
        award.setUnrecoveredCreditQuantity(safeScale(award.getUnrecoveredCreditQuantity()).add(unrecoveredDeficit));
        award.setAvailableCreditQuantity(safeScale(award.getAvailableCreditQuantity()).subtract(unspentReversed).max(BigDecimal.ZERO));
        if (newReversed.compareTo(safeScale(award.getCreditQuantity())) >= 0) {
            award.setLifecycleState(isPending ? CreditRewardLifecycleState.CANCELLED : CreditRewardLifecycleState.REVERSED);
        }
        award.setCancelledOrReversedAt(now);
        award.setReversalDisposition(refundReq.getReversalDisposition());
        award.setReversalReasonType(refundReq.getReasonType());
        award.setReversalReasonNotes(refundReq.getReasonNotes());
        award.setUpdatedByUserId(principal.getId());
        creditAwardRepository.save(award);

        refundReq.setUnspentReversedAmount(unspentReversed);
        refundReq.setUnrecoveredDeficitAmount(unrecoveredDeficit);
        refundReq.setApprovedCreditAmount(actualLedgerReversalAmount);
        refundReq.setRequestStatus(actualLedgerReversalAmount.compareTo(refundReq.getRequestedCreditAmount()) < 0
                ? CreditRefundRequestStatus.PARTIALLY_COMPLETED
                : CreditRefundRequestStatus.COMPLETED);
    }

    private void executeConsumedCreditRefundSettlement(
            HirrCreditRefundRequestEntity refundReq,
            Authentication authentication,
            LocalDateTime now
    ) {
        ReverseCreditTransactionRequest revReq = ReverseCreditTransactionRequest.builder()
                .originalTransactionReference(refundReq.getOriginalLedgerTxReference())
                .reversalAmount(refundReq.getApprovedCreditAmount())
                .reversalReasonType(refundReq.getReasonType())
                .reversalReasonNotes(refundReq.getReasonNotes())
                .idempotencyKey("M71-REV-" + refundReq.getRequestReference())
                .correlationId(refundReq.getCorrelationId())
                .build();

        CreditTransactionReversalDto revDto = reservationService.reverseTransaction(revReq, authentication);
        refundReq.setCompensatingLedgerTxReference(revDto.getCompensatingTransactionReference());
        refundReq.setUnspentReversedAmount(revDto.getReversalAmount());

        if (refundReq.getOriginalOperationReference() != null) {
            synchronizeDownstreamCancellationState(refundReq, revDto.getCompensatingTransactionReference(), null, now);
        }

        boolean isPartial = refundReq.getApprovedCreditAmount().compareTo(refundReq.getOriginalCreditAmount()) < 0;
        refundReq.setRequestStatus(isPartial
                ? CreditRefundRequestStatus.PARTIALLY_COMPLETED
                : CreditRefundRequestStatus.COMPLETED);
    }

    private void synchronizeDownstreamCancellationState(
            HirrCreditRefundRequestEntity refundReq,
            String compensatingTxRef,
            String releaseTxRef,
            LocalDateTime now
    ) {
        String opRef = refundReq.getOriginalOperationReference();
        if (opRef == null || opRef.isBlank()) {
            return;
        }

        if (opRef.startsWith("CSRED-")) {
            subscriptionRedemptionRepository.findByRedemptionReference(opRef).ifPresent(subRed -> {
                if (compensatingTxRef != null) {
                    subRed.setCompensationTxReference(compensatingTxRef);
                    subRed.setRedemptionStatus(SubscriptionRedemptionStatus.COMPENSATED);
                } else {
                    subRed.setRedemptionStatus(SubscriptionRedemptionStatus.CANCELLED);
                }
                subRed.setFailureReason("Cancelled/Refunded via " + refundReq.getRequestReference() + ": " + refundReq.getReasonNotes());
                subscriptionRedemptionRepository.save(subRed);

                if (subRed.getActivatedSubscriptionId() != null) {
                    subscriptionRepository.findById(subRed.getActivatedSubscriptionId()).ifPresent(sub -> {
                        sub.setStatus(SubscriptionStatus.CANCELED);
                        sub.setAutoRenew(false);
                        subscriptionRepository.save(sub);
                    });
                }
                refundReq.setEntitlementRevoked(true);
            });
        } else if (opRef.startsWith("CARED-")) {
            addonRedemptionRepository.findByRedemptionReference(opRef).ifPresent(addonRed -> {
                if (compensatingTxRef != null) {
                    addonRed.setCompensationTxReference(compensatingTxRef);
                    addonRed.setRedemptionStatus(AddonRedemptionStatus.COMPENSATED);
                } else {
                    addonRed.setRedemptionStatus(AddonRedemptionStatus.CANCELLED);
                }
                addonRed.setFailureReason("Cancelled/Refunded via " + refundReq.getRequestReference() + ": " + refundReq.getReasonNotes());
                addonRedemptionRepository.save(addonRed);

                if (addonRed.getAddonPurchaseId() != null) {
                    addonPurchaseRepository.findById(addonRed.getAddonPurchaseId()).ifPresent(purchase -> {
                        purchase.setRemainingCredits(0);
                        purchase.setPurchaseStatus("CANCELLED_REFUNDED");
                        addonPurchaseRepository.save(purchase);
                    });
                }
                refundReq.setEntitlementRevoked(true);
            });
        } else if (opRef.startsWith("RCROP-")) {
            resumeOperationRepository.findByOperationReference(opRef).ifPresent(resumeOp -> {
                resumeOp.setOperationStatus(ResumeCreditOperationStatus.CANCELLED);
                if (compensatingTxRef != null) {
                    resumeOp.setReversalLedgerTxRef(compensatingTxRef);
                    resumeOp.setBillingStatus(ResumeCreditBillingStatus.CREDITS_REVERSED);
                } else if (releaseTxRef != null) {
                    resumeOp.setBillingStatus(ResumeCreditBillingStatus.RESERVATION_RELEASED);
                }
                resumeOperationRepository.save(resumeOp);
                refundReq.setEntitlementRevoked(true);
            });
        } else if (opRef.startsWith("RFCRED-")) {
            recruitmentRedemptionRepository.findByRedemptionReference(opRef).ifPresent(recRed -> {
                recRed.setRedemptionStatus(RecruitmentFeatureRedemptionStatus.CANCELLED);
                recRed.setActivationStatus(RecruitmentFeatureActivationStatus.CANCELLED);
                recRed.setCancelledAt(now);
                if (compensatingTxRef != null) {
                    recRed.setReversalLedgerTxRef(compensatingTxRef);
                }
                recruitmentRedemptionRepository.save(recRed);

                if (recRed.getPromotionId() != null) {
                    jobPromotionRepository.findById(recRed.getPromotionId()).ifPresent(promo -> {
                        promo.setStatus(JobPromotionStatus.CANCELLED);
                        promo.setCancelledAt(now);
                        promo.setCancelReason(refundReq.getReasonNotes());
                        jobPromotionRepository.save(promo);
                    });
                }
                if (recRed.getTargetJobId() != null) {
                    jobPostingRepository.findById(recRed.getTargetJobId()).ifPresent(job -> {
                        if (opRef.equals(job.getFeaturedCreditRedemptionRef())) {
                            job.setIsFeatured(false);
                            jobPostingRepository.save(job);
                        }
                    });
                }
                refundReq.setEntitlementRevoked(true);
            });
        }
    }

    // =========================================================================
    // 9. HELPER & AUTHORIZATION METHODS
    // =========================================================================

    private ReferralCreditAwardRecordEntity resolveAwardEntity(EvaluateCreditRefundEligibilityRequest request) {
        if (request.getOriginalAwardReference() != null && !request.getOriginalAwardReference().isBlank()) {
            return creditAwardRepository.findByCreditAwardReference(request.getOriginalAwardReference().trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Credit award not found: " + request.getOriginalAwardReference()));
        }
        if (request.getOriginalLedgerTxReference() != null && !request.getOriginalLedgerTxReference().isBlank()) {
            return creditAwardRepository.findByLedgerTransactionReference(request.getOriginalLedgerTxReference().trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Credit award not found for ledger transaction: " + request.getOriginalLedgerTxReference()));
        }
        throw new ReferralDomainException("originalAwardReference is required for AWARD_REVERSAL");
    }

    private HirrCreditRefundPolicyEntity resolveApplicablePolicy(
            CreditAdjustmentCategory category,
            String workflowType,
            String policyCodeOverride
    ) {
        if (policyCodeOverride != null && !policyCodeOverride.isBlank()) {
            Optional<HirrCreditRefundPolicyEntity> overrideOpt = refundPolicyRepository
                    .findFirstByPolicyCodeAndPolicyStatusOrderByPolicyVersionDesc(policyCodeOverride.trim().toUpperCase(), "ACTIVE");
            if (overrideOpt.isPresent()) {
                return overrideOpt.get();
            }
        }

        Optional<HirrCreditRefundPolicyEntity> dbPolicyOpt = refundPolicyRepository
                .findFirstByAdjustmentCategoryAndTargetWorkflowTypeAndPolicyStatusOrderByPolicyVersionDesc(
                        category, workflowType, "ACTIVE"
                );
        if (dbPolicyOpt.isPresent()) {
            return dbPolicyOpt.get();
        }

        // Fallback deterministic policy when running in unit tests without seeded DB rows
        return HirrCreditRefundPolicyEntity.builder()
                .policyCode("POL-DEFAULT-" + workflowType)
                .policyVersion(1)
                .policyName("Default " + workflowType + " Refund Policy")
                .adjustmentCategory(category)
                .targetWorkflowType(workflowType)
                .calculationMode(category == CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT
                        ? CreditRefundCalculationMode.PRORATED_UNUSED
                        : CreditRefundCalculationMode.FULL_REFUND)
                .maxRefundPercentage(new BigDecimal("100.00"))
                .allowPartialRefund(true)
                .allowAfterBenefitStarted(!"RESUME_OPERATION".equals(workflowType))
                .allowAfterBenefitCompleted(false)
                .spentCreditReversalMode(SpentCreditReversalPolicyMode.ALLOW_DEFICIT_WITH_RESTRICTION)
                .approvalRequiredThresholdCredits(new BigDecimal("500.00"))
                .requireSeparationOfDuties(true)
                .policyStatus("ACTIVE")
                .effectiveFrom(LocalDateTime.now())
                .build();
    }

    private BigDecimal calculateAlreadyReversedForTx(String ledgerTxReference) {
        if (ledgerTxReference == null || ledgerTxReference.isBlank()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Optional<HirrCreditLedgerTransactionEntity> origTxOpt = ledgerTransactionRepository.findByTransactionReference(ledgerTxReference.trim());
        if (origTxOpt.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        List<HirrCreditLedgerTransactionEntity> prev = ledgerTransactionRepository
                .findByCompensatedTransactionIdOrderByCreatedAtAsc(origTxOpt.get().getId());
        return prev.stream()
                .map(HirrCreditLedgerTransactionEntity::getCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void verifyAdjustmentAuthorization(
            Long companyId,
            Long ownerUserId,
            CreditAdjustmentCategory category,
            UserPrincipal principal
    ) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (category == CreditAdjustmentCategory.AWARD_REVERSAL
                || category == CreditAdjustmentCategory.ADMINISTRATIVE_CORRECTION) {
            if (companyId != null && hasCompanyAdminRole(principal.getId(), companyId)) {
                return;
            }
            throw new ReferralAccessDeniedException("Only authorized platform or company administrators can initiate " + category);
        }
        if (companyId != null) {
            if (!hasCompanyAdminOrRecruiterRole(principal.getId(), companyId)) {
                throw new ReferralAccessDeniedException("User is not authorized for company " + companyId);
            }
            return;
        }
        if (ownerUserId != null && !ownerUserId.equals(principal.getId())) {
            throw new ReferralAccessDeniedException("User cannot access or refund another user's credit operations");
        }
    }

    private void verifyReviewerAuthorization(HirrCreditRefundRequestEntity refundReq, UserPrincipal principal) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (refundReq.getCompanyId() != null && hasCompanyAdminRole(principal.getId(), refundReq.getCompanyId())) {
            return;
        }
        throw new ReferralAccessDeniedException("Only platform administrators or company owners/admins can approve or reject credit refund requests");
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
    }

    private boolean hasCompanyAdminRole(Long userId, Long companyId) {
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, userId);
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            return false;
        }
        CompanyRole role = memberOpt.get().getRole();
        return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;
    }

    private boolean hasCompanyAdminOrRecruiterRole(Long userId, Long companyId) {
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, userId);
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            return false;
        }
        CompanyRole role = memberOpt.get().getRole();
        return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN || role == CompanyRole.RECRUITER;
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
    }

    private BigDecimal safeScale(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private String buildRequestFingerprint(SubmitCreditRefundOrReversalRequest req) {
        return String.join("|",
                String.valueOf(req.getAdjustmentCategory()),
                String.valueOf(req.getOriginalOperationReference()),
                String.valueOf(req.getOriginalAwardReference()),
                String.valueOf(req.getOriginalReservationReference()),
                String.valueOf(req.getOriginalLedgerTxReference()),
                String.valueOf(req.getRequestedCreditAmount() != null ? safeScale(req.getRequestedCreditAmount()) : "AUTO"),
                String.valueOf(req.getReasonType())
        );
    }

    private void recordAuditLog(
            Long entityId,
            Long companyId,
            Long actorUserId,
            String actorRole,
            String action,
            String previousState,
            String newState,
            String reason,
            String correlationId
    ) {
        HirrCreditDomainAuditLogEntity logEntry = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("AUD-M71-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase())
                .entityType("HIRR_CREDIT_REFUND_OR_REVERSAL")
                .entityId(entityId != null ? entityId : 0L)
                .companyId(companyId)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .action(action)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .correlationId(correlationId)
                .build();
        auditLogRepository.save(logEntry);
    }

    private CreditRefundPolicyDto toPolicyDto(HirrCreditRefundPolicyEntity e) {
        return CreditRefundPolicyDto.builder()
                .id(e.getId())
                .policyCode(e.getPolicyCode())
                .policyVersion(e.getPolicyVersion())
                .policyName(e.getPolicyName())
                .description(e.getDescription())
                .adjustmentCategory(e.getAdjustmentCategory())
                .targetWorkflowType(e.getTargetWorkflowType())
                .targetFeatureType(e.getTargetFeatureType())
                .reasonType(e.getReasonType())
                .calculationMode(e.getCalculationMode())
                .maxRefundPercentage(e.getMaxRefundPercentage())
                .cancellationWindowHours(e.getCancellationWindowHours())
                .allowPartialRefund(e.getAllowPartialRefund())
                .allowAfterBenefitStarted(e.getAllowAfterBenefitStarted())
                .allowAfterBenefitCompleted(e.getAllowAfterBenefitCompleted())
                .spentCreditReversalMode(e.getSpentCreditReversalMode())
                .approvalRequiredThresholdCredits(e.getApprovalRequiredThresholdCredits())
                .requireSeparationOfDuties(e.getRequireSeparationOfDuties())
                .policyStatus(e.getPolicyStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private CreditRefundRequestResultDto toResultDto(
            HirrCreditRefundRequestEntity e,
            HirrCreditAccountPositionEntity wallet,
            boolean idempotentReplay
    ) {
        return CreditRefundRequestResultDto.builder()
                .id(e.getId())
                .requestReference(e.getRequestReference())
                .adjustmentCategory(e.getAdjustmentCategory())
                .workflowType(e.getWorkflowType())
                .featureType(e.getFeatureType())
                .accountPositionId(e.getAccountPositionId())
                .walletReference(e.getWalletReference())
                .accountType(e.getAccountType())
                .companyId(e.getCompanyId())
                .ownerUserId(e.getOwnerUserId())
                .originalOperationReference(e.getOriginalOperationReference())
                .originalAwardReference(e.getOriginalAwardReference())
                .originalReservationReference(e.getOriginalReservationReference())
                .originalLedgerTxReference(e.getOriginalLedgerTxReference())
                .businessResourceType(e.getBusinessResourceType())
                .businessResourceId(e.getBusinessResourceId())
                .originalCreditAmount(e.getOriginalCreditAmount())
                .previouslyRefundedAmount(e.getPreviouslyRefundedAmount())
                .requestedCreditAmount(e.getRequestedCreditAmount())
                .eligibleCreditAmount(e.getEligibleCreditAmount())
                .approvedCreditAmount(e.getApprovedCreditAmount())
                .unspentReversedAmount(e.getUnspentReversedAmount())
                .unrecoveredDeficitAmount(e.getUnrecoveredDeficitAmount())
                .unusedBenefitRatio(e.getUnusedBenefitRatio())
                .benefitStarted(e.getBenefitStarted())
                .benefitCompleted(e.getBenefitCompleted())
                .entitlementRevoked(e.getEntitlementRevoked())
                .policyCode(e.getPolicyCode())
                .policyVersion(e.getPolicyVersion())
                .calculationMode(e.getCalculationMode())
                .spentCreditHandlingMode(e.getSpentCreditHandlingMode())
                .reversalDisposition(e.getReversalDisposition())
                .requestStatus(e.getRequestStatus())
                .reasonType(e.getReasonType())
                .reasonNotes(e.getReasonNotes())
                .eligibilitySummary(e.getEligibilitySummary())
                .failureCode(e.getFailureCode())
                .failureReason(e.getFailureReason())
                .approvalRequired(e.getApprovalRequired())
                .requestedByUserId(e.getRequestedByUserId())
                .requestedByRole(e.getRequestedByRole())
                .reviewedByUserId(e.getReviewedByUserId())
                .reviewedByRole(e.getReviewedByRole())
                .reviewedAt(e.getReviewedAt())
                .reviewNotes(e.getReviewNotes())
                .compensatingLedgerTxReference(e.getCompensatingLedgerTxReference())
                .reservationReleaseTxReference(e.getReservationReleaseTxReference())
                .walletAvailableCreditsAfter(wallet != null ? wallet.getAvailableCredits() : null)
                .walletPendingCreditsAfter(wallet != null ? wallet.getPendingCredits() : null)
                .walletReservedCreditsAfter(wallet != null ? wallet.getReservedCredits() : null)
                .walletUnrecoveredDeficitAfter(wallet != null ? wallet.getUnrecoveredRedeemedCredits() : null)
                .walletRecoveryRestrictionActiveAfter(wallet != null ? wallet.getRecoveryRestrictionActive() : null)
                .idempotentReplay(idempotentReplay)
                .completedAt(e.getCompletedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

