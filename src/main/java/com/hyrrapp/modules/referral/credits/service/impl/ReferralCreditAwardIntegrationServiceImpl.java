package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.model.CreditAccountOwnerRef;
import com.hyrrapp.modules.referral.credits.model.HirrCreditsQuantity;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralCreditAwardIntegrationServiceImpl implements ReferralCreditAwardIntegrationService {

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditLedgerTransactionRepository creditTransactionRepository;
    private final HirrCreditRewardPolicyRepository rewardPolicyRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService> emergencyControlServiceProvider;

    @Override
    @Transactional
    public ReferralCreditAwardDto issueCreditAward(
            IssueReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new ReferralDomainException("Credit award issuance request is required");
        }
        if (request.getCompanyId() == null || request.getCampaignId() == null
                || request.getReferralSubmissionId() == null || request.getReferrerUserId() == null) {
            throw new ReferralDomainException("companyId, campaignId, referralSubmissionId, and referrerUserId are required");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit award issuance");
        }

        if (authentication != null) {
            verifyCompanyAdminOrPlatformAccess(request.getCompanyId(), authentication);
        }

        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        if (emergencyService != null) {
            emergencyService.assertOperationAllowed(
                    com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.CREDIT_ISSUANCE,
                    request.getCampaignId()
            );
        }

        // Enforce non-monetary unit rule
        if (request.getUnitLabel() != null && !request.getUnitLabel().isBlank()) {
            HirrCreditsQuantity.assertUnitIsNotCurrencyCode(request.getUnitLabel());
        }

        // 1. Idempotency check by idempotencyKey
        Optional<ReferralCreditAwardRecordEntity> existingByIdem =
                creditAwardRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
        if (existingByIdem.isPresent()) {
            return toAwardDto(existingByIdem.get(), null, true);
        }

        // 2. Duplicate milestone safeguard for (referralSubmissionId, qualifyingMilestone, sourceEligibilityType)
        RewardMilestone milestone = request.getQualifyingMilestone() != null
                ? request.getQualifyingMilestone()
                : RewardMilestone.CANDIDATE_HIRED;
        String eligibilityType = (request.getSourceEligibilityType() != null && !request.getSourceEligibilityType().isBlank())
                ? request.getSourceEligibilityType().trim()
                : "HIRING_REWARD";

        Optional<ReferralCreditAwardRecordEntity> existingByMilestone =
                creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                        request.getReferralSubmissionId(),
                        milestone,
                        eligibilityType
                );
        if (existingByMilestone.isPresent()) {
            return toAwardDto(existingByMilestone.get(), null, true);
        }

        // 3. Domain eligibility checks
        if (request.getCandidateUserId() != null && request.getReferrerUserId().equals(request.getCandidateUserId())) {
            throw new ReferralDomainException("Self-referral is not eligible for Hirr Credits reward issuance");
        }
        if (Boolean.TRUE.equals(request.getFraudConfirmed())) {
            throw new ReferralDomainException("Confirmed fraud referral is disqualified from Hirr Credits reward issuance");
        }

        // 4. Resolve reward policy & credit quantity
        HirrCreditRewardPolicyEntity matchedPolicy = resolveApplicablePolicy(request);
        BigDecimal resolvedCreditQty = resolveCreditQuantity(request, matchedPolicy, milestone);
        HirrCreditsQuantity validatedCredits = HirrCreditsQuantity.of(resolvedCreditQty);
        if (!validatedCredits.isPositive()) {
            throw new ReferralDomainException("Resolved Hirr Credits reward quantity must be strictly positive (> 0.00)");
        }

        int retentionDays = resolveRetentionDays(request, matchedPolicy, milestone);
        int expirationDays = matchedPolicy != null && matchedPolicy.getExpirationDays() != null
                ? matchedPolicy.getExpirationDays()
                : 365;

        HirrCreditAccountType accountType = request.getAccountType() != null
                ? request.getAccountType()
                : (matchedPolicy != null && matchedPolicy.getTargetAccountType() != null
                        ? matchedPolicy.getTargetAccountType()
                        : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT);

        Long ownerUserId = accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT ? request.getReferrerUserId() : null;
        Long accountCompanyId = accountType == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT ? request.getCompanyId() : null;
        CreditAccountOwnerRef.of(accountType, ownerUserId, accountCompanyId);

        // 5. Lock or create account position
        HirrCreditAccountPositionEntity position = getOrCreateLockedAccountPosition(accountType, ownerUserId, accountCompanyId);
        if (Boolean.TRUE.equals(position.getFrozenForFraud())) {
            throw new ReferralDomainException("Target credit account is frozen for fraud review and cannot receive new credit awards");
        }
        if (position.getWalletStatus() != null && !position.getWalletStatus().canParticipateInCreditOperations()) {
            throw new ReferralDomainException(
                    "Target credit wallet is in status " + position.getWalletStatus() + " and cannot receive new credit awards");
        }

        // 6. Determine initial credit lifecycle state
        LocalDateTime now = LocalDateTime.now();
        boolean fraudOpen = Boolean.TRUE.equals(request.getFraudInvestigationOpen());
        boolean immediateAvailability = !fraudOpen
                && (Boolean.TRUE.equals(request.getRetentionAlreadySatisfied()) || retentionDays <= 0);

        CreditRewardLifecycleState initialState;
        if (fraudOpen) {
            initialState = CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW;
        } else if (immediateAvailability) {
            initialState = CreditRewardLifecycleState.AVAILABLE;
        } else {
            initialState = CreditRewardLifecycleState.PENDING;
        }

        BigDecimal pendingBefore = position.getPendingCredits();
        BigDecimal availableBefore = position.getAvailableCredits();
        BigDecimal qty = validatedCredits.getCredits();

        if (initialState == CreditRewardLifecycleState.AVAILABLE) {
            position.setAvailableCredits(availableBefore.add(qty));
        } else {
            position.setPendingCredits(pendingBefore.add(qty));
        }

        LocalDateTime retentionStart = request.getRetentionStartAt() != null ? request.getRetentionStartAt() : now;
        LocalDateTime retentionEnd = retentionDays > 0 ? retentionStart.plusDays(retentionDays) : retentionStart;
        LocalDateTime maturedAt = initialState == CreditRewardLifecycleState.AVAILABLE ? now : null;
        LocalDateTime expirationAt = initialState == CreditRewardLifecycleState.AVAILABLE ? now.plusDays(expirationDays) : null;

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        String awardRef = "RCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .creditAwardReference(awardRef)
                .companyId(request.getCompanyId())
                .campaignId(request.getCampaignId())
                .jobId(request.getJobId())
                .referralSubmissionId(request.getReferralSubmissionId())
                .referrerUserId(request.getReferrerUserId())
                .candidateUserId(request.getCandidateUserId())
                .accountPositionId(position.getId())
                .accountType(accountType)
                .sourceType(request.getSourceType() != null ? request.getSourceType() : HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .sourceEligibilityType(eligibilityType)
                .sourceEligibilityId(request.getSourceEligibilityId())
                .qualifyingMilestone(milestone)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(qty)
                .availableCreditQuantity(initialState == CreditRewardLifecycleState.AVAILABLE ? qty : BigDecimal.ZERO.setScale(2))
                .redeemedCreditQuantity(BigDecimal.ZERO.setScale(2))
                .reversedCreditQuantity(BigDecimal.ZERO.setScale(2))
                .expiredCreditQuantity(BigDecimal.ZERO.setScale(2))
                .unrecoveredCreditQuantity(BigDecimal.ZERO.setScale(2))
                .lifecycleState(initialState)
                .retentionDays(Math.max(retentionDays, 0))
                .retentionStartsAt(retentionStart)
                .retentionEndsAt(retentionEnd)
                .maturedAt(maturedAt)
                .expirationAt(expirationAt)
                .fraudInvestigationOpen(fraudOpen)
                .fraudConfirmed(false)
                .policyId(matchedPolicy != null ? matchedPolicy.getId() : null)
                .policyReference(matchedPolicy != null ? matchedPolicy.getPolicyReference() : request.getPolicyReference())
                .policyVersion(matchedPolicy != null ? matchedPolicy.getPolicyVersion() : 1)
                .monetaryAllocationId(request.getMonetaryAllocationId())
                .monetaryPayableId(request.getMonetaryPayableId())
                .monetaryCorrelationRef(request.getMonetaryCorrelationRef())
                .sourceEventId(request.getSourceEventId())
                .idempotencyKey(request.getIdempotencyKey().trim())
                .createdByUserId(actorUserId)
                .updatedByUserId(actorUserId)
                .build();

        ReferralCreditAwardRecordEntity savedAward = creditAwardRepository.save(award);

        String txRef = "CTX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference(txRef)
                .accountPositionId(position.getId())
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(request.getCompanyId())
                .creditAwardId(savedAward.getId())
                .creditAwardReference(savedAward.getCreditAwardReference())
                .referralSubmissionId(savedAward.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(savedAward.getSourceType())
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(qty)
                .signedCreditDelta(qty)
                .transactionStatus("COMMITTED")
                .pendingBefore(pendingBefore)
                .pendingAfter(position.getPendingCredits())
                .availableBefore(availableBefore)
                .availableAfter(position.getAvailableCredits())
                .reservedBefore(position.getReservedCredits())
                .reservedAfter(position.getReservedCredits())
                .lifecycleStateBefore(CreditRewardLifecycleState.ELIGIBLE)
                .lifecycleStateAfter(initialState)
                .policyReference(savedAward.getPolicyReference())
                .policyVersion(savedAward.getPolicyVersion())
                .monetaryCorrelationRef(savedAward.getMonetaryCorrelationRef())
                .sourceEventReference(savedAward.getSourceEventId())
                .reason("Referral credit award issued for milestone " + milestone.name() + " in state " + initialState.name())
                .idempotencyKey("TX:ISSUE:" + request.getIdempotencyKey().trim())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        creditTransactionRepository.save(tx);

        savedAward.setLedgerTransactionReference(txRef);
        savedAward.setIssuedAt(now);
        savedAward.setIssuanceStatus(CreditAwardIssuanceStatus.ISSUED);
        creditAwardRepository.save(savedAward);

        position.setLastTransactionReference(txRef);
        position.setLastActivityAt(now);
        accountPositionRepository.save(position);

        recordAuditLog(
                "REFERRAL_CREDIT_AWARD",
                savedAward.getId(),
                savedAward.getCompanyId(),
                actorUserId,
                actorRole,
                "ISSUE_CREDIT_AWARD",
                "NONE",
                initialState.name() + ":" + qty + " HIRR_CREDITS",
                tx.getReason(),
                savedAward.getCreditAwardReference()
        );

        return toAwardDto(savedAward, txRef, false);
    }

    @Override
    @Transactional
    public ReferralCreditAwardDto maturePendingCreditAward(
            MatureReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getCreditAwardReference() == null || request.getCreditAwardReference().isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required for credit reward maturation");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit reward maturation");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(request.getCreditAwardReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral credit award not found: " + request.getCreditAwardReference()));

        if (authentication != null) {
            verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);
        }

        // Idempotent replay if already AVAILABLE or transaction idempotency key already exists
        Optional<HirrCreditLedgerTransactionEntity> existingTx =
                creditTransactionRepository.findByIdempotencyKey("TX:MATURE:" + request.getIdempotencyKey().trim());
        if (existingTx.isPresent() || award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE) {
            String txRef = existingTx.map(HirrCreditLedgerTransactionEntity::getTransactionReference).orElse(null);
            return toAwardDto(award, txRef, true);
        }

        if (!award.getLifecycleState().canTransitionTo(CreditRewardLifecycleState.AVAILABLE)) {
            throw new ReferralDomainException(
                    "Invalid credit lifecycle transition: cannot mature credit award in state " + award.getLifecycleState());
        }

        if (Boolean.FALSE.equals(request.getEmploymentStillActive())) {
            throw new ReferralDomainException("Cannot mature pending referral credit award when candidate employment is no longer active");
        }
        if (Boolean.FALSE.equals(request.getRetentionSatisfied())) {
            throw new ReferralDomainException("Cannot mature pending referral credit award before retention period is satisfied");
        }
        if (Boolean.TRUE.equals(award.getFraudInvestigationOpen()) && !Boolean.TRUE.equals(request.getFraudClear())) {
            throw new ReferralDomainException("Cannot mature referral credit award while fraud investigation remains open");
        }

        LocalDateTime evalTime = request.getEvaluationTimestamp() != null
                ? request.getEvaluationTimestamp()
                : LocalDateTime.now();

        if (award.getRetentionEndsAt() != null
                && evalTime.isBefore(award.getRetentionEndsAt())
                && !Boolean.TRUE.equals(request.getRetentionSatisfied())) {
            throw new ReferralDomainException(
                    "Retention window not yet completed; retention ends at " + award.getRetentionEndsAt());
        }

        HirrCreditAccountPositionEntity position = getLockedPositionById(award.getAccountPositionId(), award);
        BigDecimal qty = award.getCreditQuantity();
        BigDecimal pendingBefore = position.getPendingCredits();
        BigDecimal availableBefore = position.getAvailableCredits();

        BigDecimal newPending = pendingBefore.subtract(qty);
        if (newPending.compareTo(BigDecimal.ZERO) < 0) {
            newPending = BigDecimal.ZERO.setScale(2);
        }
        BigDecimal newAvailable = availableBefore.add(qty);

        CreditRewardLifecycleState previousState = award.getLifecycleState();
        position.setPendingCredits(newPending);
        position.setAvailableCredits(newAvailable);

        award.setLifecycleState(CreditRewardLifecycleState.AVAILABLE);
        award.setAvailableCreditQuantity(qty);
        award.setFraudInvestigationOpen(false);
        award.setMaturedAt(evalTime);
        award.setExpirationAt(evalTime.plusDays(365));
        if (request.getMaturationCorrelationRef() != null && !request.getMaturationCorrelationRef().isBlank()) {
            award.setMonetaryCorrelationRef(request.getMaturationCorrelationRef().trim());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        award.setUpdatedByUserId(actorUserId);

        ReferralCreditAwardRecordEntity savedAward = creditAwardRepository.save(award);

        String txRef = "CTX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference(txRef)
                .accountPositionId(position.getId())
                .accountType(award.getAccountType())
                .ownerUserId(position.getOwnerUserId())
                .companyId(award.getCompanyId())
                .creditAwardId(savedAward.getId())
                .creditAwardReference(savedAward.getCreditAwardReference())
                .referralSubmissionId(savedAward.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(savedAward.getSourceType())
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(qty)
                .signedCreditDelta(qty)
                .transactionStatus("COMMITTED")
                .pendingBefore(pendingBefore)
                .pendingAfter(newPending)
                .availableBefore(availableBefore)
                .availableAfter(newAvailable)
                .reservedBefore(position.getReservedCredits())
                .reservedAfter(position.getReservedCredits())
                .lifecycleStateBefore(previousState)
                .lifecycleStateAfter(CreditRewardLifecycleState.AVAILABLE)
                .policyReference(savedAward.getPolicyReference())
                .policyVersion(savedAward.getPolicyVersion())
                .monetaryCorrelationRef(savedAward.getMonetaryCorrelationRef())
                .reason("Pending referral credit award matured to AVAILABLE after retention verification")
                .idempotencyKey("TX:MATURE:" + request.getIdempotencyKey().trim())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        creditTransactionRepository.save(tx);

        savedAward.setLedgerTransactionReference(txRef);
        savedAward.setIssuedAt(evalTime);
        savedAward.setIssuanceStatus(CreditAwardIssuanceStatus.ISSUED);
        creditAwardRepository.save(savedAward);

        position.setLastTransactionReference(txRef);
        position.setLastActivityAt(evalTime);
        accountPositionRepository.save(position);

        recordAuditLog(
                "REFERRAL_CREDIT_AWARD",
                savedAward.getId(),
                savedAward.getCompanyId(),
                actorUserId,
                actorRole,
                "MATURE_CREDIT_AWARD",
                previousState.name(),
                CreditRewardLifecycleState.AVAILABLE.name(),
                tx.getReason(),
                savedAward.getCreditAwardReference()
        );

        return toAwardDto(savedAward, txRef, false);
    }

    @Override
    @Transactional
    public ReferralCreditAwardDto reverseOrCancelCreditAward(
            ReverseReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getCreditAwardReference() == null || request.getCreditAwardReference().isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required for credit award reversal");
        }
        if (request.getReversalReasonType() == null) {
            throw new ReferralDomainException("reversalReasonType is required for credit award reversal");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit award reversal");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(request.getCreditAwardReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral credit award not found: " + request.getCreditAwardReference()));

        if (authentication != null) {
            verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);
        }

        // Idempotent replay if already CANCELLED or REVERSED or idempotencyKey matches
        Optional<HirrCreditLedgerTransactionEntity> existingTx =
                creditTransactionRepository.findByIdempotencyKey("TX:REVERSE:" + request.getIdempotencyKey().trim());
        if (existingTx.isPresent()
                || award.getLifecycleState() == CreditRewardLifecycleState.CANCELLED
                || award.getLifecycleState() == CreditRewardLifecycleState.REVERSED) {
            if (award.getReversalDisposition() == null) {
                award.setReversalDisposition(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED);
            }
            ReferralCreditAwardDto dto = toAwardDto(
                    award,
                    existingTx.map(HirrCreditLedgerTransactionEntity::getTransactionReference).orElse(null),
                    true
            );
            dto.setReversalDisposition(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED);
            return dto;
        }

        HirrCreditAccountPositionEntity position = getLockedPositionById(award.getAccountPositionId(), award);
        CreditRewardLifecycleState stateBefore = award.getLifecycleState();
        BigDecimal pendingBefore = position.getPendingCredits();
        BigDecimal availableBefore = position.getAvailableCredits();
        BigDecimal awardQty = award.getCreditQuantity();

        CreditReversalDisposition disposition;
        CreditRewardLifecycleState stateAfter;
        BigDecimal reversedQtyNow = BigDecimal.ZERO.setScale(2);
        BigDecimal unrecoveredQty = BigDecimal.ZERO.setScale(2);

        if (stateBefore == CreditRewardLifecycleState.ELIGIBLE
                || stateBefore == CreditRewardLifecycleState.PENDING
                || stateBefore == CreditRewardLifecycleState.APPROVED
                || stateBefore == CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW) {
            // Cancel pending reward before availability without touching available credits
            disposition = CreditReversalDisposition.CANCEL_PENDING_REWARD;
            stateAfter = CreditRewardLifecycleState.CANCELLED;
            BigDecimal newPending = pendingBefore.subtract(awardQty);
            if (newPending.compareTo(BigDecimal.ZERO) < 0) {
                newPending = BigDecimal.ZERO.setScale(2);
            }
            position.setPendingCredits(newPending);
            reversedQtyNow = awardQty;
            award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
            award.setReversedCreditQuantity(awardQty);
        } else if (stateBefore == CreditRewardLifecycleState.EXPIRED) {
            disposition = CreditReversalDisposition.EXPIRED_CREDITS_AUDIT_RECORD_ONLY;
            stateAfter = CreditRewardLifecycleState.EXPIRED;
        } else {
            // Award was AVAILABLE, RESERVED, or REDEEMED
            boolean allowNegative = Boolean.TRUE.equals(request.getAllowNegativeBalanceOverride())
                    || Boolean.TRUE.equals(position.getAllowNegativeBalance());

            if (availableBefore.compareTo(awardQty) >= 0 && award.getRedeemedCreditQuantity().compareTo(BigDecimal.ZERO) == 0) {
                disposition = CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS;
                stateAfter = CreditRewardLifecycleState.REVERSED;
                reversedQtyNow = awardQty;
                position.setAvailableCredits(availableBefore.subtract(awardQty));
                position.setReversedCredits(position.getReversedCredits().add(awardQty));
                award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
                award.setReversedCreditQuantity(awardQty);
            } else if (allowNegative) {
                disposition = CreditReversalDisposition.AUTHORIZE_NEGATIVE_BALANCE_WITH_POLICY;
                stateAfter = CreditRewardLifecycleState.REVERSED;
                reversedQtyNow = awardQty;
                position.setAvailableCredits(availableBefore.subtract(awardQty));
                position.setReversedCredits(position.getReversedCredits().add(awardQty));
                award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
                award.setReversedCreditQuantity(awardQty);
            } else {
                // Spent/redeemed credits: reverse only available portion (never creating negative balance) and flag recovery restriction
                BigDecimal reversibleFromAvailable = availableBefore.max(BigDecimal.ZERO.setScale(2)).min(awardQty);
                unrecoveredQty = awardQty.subtract(reversibleFromAvailable);
                reversedQtyNow = reversibleFromAvailable;

                disposition = reversibleFromAvailable.compareTo(BigDecimal.ZERO) > 0
                        ? CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION
                        : CreditReversalDisposition.FLAG_RECOVERY_RESTRICTION_NO_NEGATIVE_BALANCE;
                stateAfter = CreditRewardLifecycleState.REVERSED;

                position.setAvailableCredits(availableBefore.subtract(reversibleFromAvailable));
                position.setReversedCredits(position.getReversedCredits().add(reversibleFromAvailable));
                position.setUnrecoveredRedeemedCredits(position.getUnrecoveredRedeemedCredits().add(unrecoveredQty));
                position.setRecoveryRestrictionActive(true);

                award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
                award.setReversedCreditQuantity(reversibleFromAvailable);
                award.setUnrecoveredCreditQuantity(unrecoveredQty);
            }
        }

        if (request.getReversalReasonType() == CreditReversalReasonType.CONFIRMED_FRAUD) {
            position.setFrozenForFraud(true);
            award.setFraudConfirmed(true);
        }

        LocalDateTime now = LocalDateTime.now();
        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        award.setLifecycleState(stateAfter);
        award.setReversalDisposition(disposition);
        award.setReversalReasonType(request.getReversalReasonType());
        award.setReversalReasonNotes(request.getReversalNotes());
        award.setCancelledOrReversedAt(now);
        award.setUpdatedByUserId(actorUserId);
        if (request.getCompensationCorrelationRef() != null && !request.getCompensationCorrelationRef().isBlank()) {
            award.setMonetaryCorrelationRef(request.getCompensationCorrelationRef().trim());
        }

        ReferralCreditAwardRecordEntity savedAward = creditAwardRepository.save(award);

        List<HirrCreditLedgerTransactionEntity> priorTxs =
                creditTransactionRepository.findByCreditAwardIdOrderByCreatedAtAsc(savedAward.getId());
        Long originalTxId = priorTxs.isEmpty() ? null : priorTxs.get(0).getId();

        String txRef = "CTX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        HirrCreditLedgerTransactionEntity reversalTx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference(txRef)
                .accountPositionId(position.getId())
                .accountType(savedAward.getAccountType())
                .ownerUserId(position.getOwnerUserId())
                .companyId(savedAward.getCompanyId())
                .creditAwardId(savedAward.getId())
                .creditAwardReference(savedAward.getCreditAwardReference())
                .referralSubmissionId(savedAward.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.REWARD_REVERSAL)
                .sourceType(savedAward.getSourceType())
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(reversedQtyNow)
                .pendingBefore(pendingBefore)
                .pendingAfter(position.getPendingCredits())
                .availableBefore(availableBefore)
                .availableAfter(position.getAvailableCredits())
                .reservedBefore(position.getReservedCredits())
                .reservedAfter(position.getReservedCredits())
                .lifecycleStateBefore(stateBefore)
                .lifecycleStateAfter(stateAfter)
                .policyReference(savedAward.getPolicyReference())
                .policyVersion(savedAward.getPolicyVersion())
                .monetaryCorrelationRef(savedAward.getMonetaryCorrelationRef())
                .compensatedTransactionId(originalTxId)
                .sourceEventReference(request.getSourceEventId())
                .reason("Compensating credit reversal [" + disposition.name() + "] for reason "
                        + request.getReversalReasonType().name()
                        + (request.getReversalNotes() != null ? ": " + request.getReversalNotes() : ""))
                .idempotencyKey("TX:REVERSE:" + request.getIdempotencyKey().trim())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        creditTransactionRepository.save(reversalTx);

        position.setLastTransactionReference(txRef);
        position.setLastActivityAt(now);
        accountPositionRepository.save(position);

        recordAuditLog(
                "REFERRAL_CREDIT_AWARD",
                savedAward.getId(),
                savedAward.getCompanyId(),
                actorUserId,
                actorRole,
                "REVERSE_CREDIT_AWARD",
                stateBefore.name(),
                stateAfter.name() + " (" + disposition.name() + ")",
                reversalTx.getReason(),
                savedAward.getCreditAwardReference()
        );

        return toAwardDto(savedAward, txRef, false);
    }

    @Override
    @Transactional
    public HirrCreditLedgerTransactionDto recordAdminCreditAdjustment(
            AdminCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        verifyPlatformAdmin(authentication);
        if (request == null || request.getAccountType() == null || request.getCreditDelta() == null) {
            throw new ReferralDomainException("accountType and creditDelta are required for administrative credit adjustment");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new ReferralDomainException("Explicit audit reason is required for administrative credit adjustment");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for administrative credit adjustment");
        }
        if (request.getUnitLabel() != null && !request.getUnitLabel().isBlank()) {
            HirrCreditsQuantity.assertUnitIsNotCurrencyCode(request.getUnitLabel());
        }

        Optional<HirrCreditLedgerTransactionEntity> existing =
                creditTransactionRepository.findByIdempotencyKey("TX:ADMIN:" + request.getIdempotencyKey().trim());
        if (existing.isPresent()) {
            return toTransactionDto(existing.get());
        }

        HirrCreditsQuantity qty = HirrCreditsQuantity.of(request.getCreditDelta());
        if (!qty.isPositive()) {
            throw new ReferralDomainException("Administrative credit adjustment quantity must be strictly positive (> 0.00)");
        }

        CreditAccountOwnerRef.of(request.getAccountType(), request.getOwnerUserId(), request.getCompanyId());
        HirrCreditAccountPositionEntity position = getOrCreateLockedAccountPosition(
                request.getAccountType(),
                request.getOwnerUserId(),
                request.getCompanyId()
        );

        BigDecimal availableBefore = position.getAvailableCredits();
        BigDecimal delta = qty.getCredits();
        BigDecimal availableAfter;
        if (request.isIncreaseBalance()) {
            availableAfter = availableBefore.add(delta);
        } else {
            if (availableBefore.compareTo(delta) < 0 && !Boolean.TRUE.equals(position.getAllowNegativeBalance())) {
                throw new ReferralDomainException("Administrative debit exceeds available credits on account");
            }
            availableAfter = availableBefore.subtract(delta);
        }

        position.setAvailableCredits(availableAfter);
        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        String txRef = "CTX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference(txRef)
                .accountPositionId(position.getId())
                .accountType(request.getAccountType())
                .ownerUserId(request.getOwnerUserId())
                .companyId(request.getCompanyId())
                .transactionType(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT)
                .sourceType(HirrCreditSourceType.ADMINISTRATIVE_ADJUSTMENT)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(delta)
                .pendingBefore(position.getPendingCredits())
                .pendingAfter(position.getPendingCredits())
                .availableBefore(availableBefore)
                .availableAfter(availableAfter)
                .reservedBefore(position.getReservedCredits())
                .reservedAfter(position.getReservedCredits())
                .lifecycleStateBefore(CreditRewardLifecycleState.AVAILABLE)
                .lifecycleStateAfter(CreditRewardLifecycleState.AVAILABLE)
                .reason(request.getReason().trim())
                .idempotencyKey("TX:ADMIN:" + request.getIdempotencyKey().trim())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionEntity savedTx = creditTransactionRepository.save(tx);
        position.setLastTransactionReference(txRef);
        position.setLastActivityAt(LocalDateTime.now());
        accountPositionRepository.save(position);

        recordAuditLog(
                "HIRR_CREDIT_ACCOUNT_POSITION",
                position.getId(),
                request.getCompanyId(),
                actorUserId,
                actorRole,
                "ADMIN_CREDIT_ADJUSTMENT",
                availableBefore.toPlainString(),
                availableAfter.toPlainString(),
                request.getReason().trim(),
                txRef
        );

        return toTransactionDto(savedTx);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCreditAwardDto getCreditAwardByReference(
            String creditAwardReference,
            Authentication authentication
    ) {
        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findByCreditAwardReference(creditAwardReference)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral credit award not found: " + creditAwardReference));
        verifyAwardReadAccess(award, authentication);
        return toAwardDto(award, null, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReferralCreditAwardDto> findCreditAwardByMonetaryPayableId(Long monetaryPayableId) {
        if (monetaryPayableId == null) {
            return Optional.empty();
        }
        return creditAwardRepository.findByMonetaryPayableId(monetaryPayableId)
                .map(a -> toAwardDto(a, null, false));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCreditAwardDto> listCreditAwardsBySubmission(
            Long referralSubmissionId,
            Authentication authentication
    ) {
        List<ReferralCreditAwardRecordEntity> awards =
                creditAwardRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(referralSubmissionId);
        if (!awards.isEmpty() && authentication != null) {
            verifyAwardReadAccess(awards.get(0), authentication);
        }
        return awards.stream().map(a -> toAwardDto(a, null, false)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCreditAwardDto> listCompanyCreditAwards(
            Long companyId,
            Authentication authentication
    ) {
        verifyCompanyAdminOrPlatformAccess(companyId, authentication);
        return creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream()
                .map(a -> toAwardDto(a, null, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCreditAwardDto> listUserCreditAwards(
            Long userId,
            Authentication authentication
    ) {
        verifyIndividualUserOrPlatformAccess(userId, authentication);
        return creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(a -> toAwardDto(a, null, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditAccountPositionDto getAccountPosition(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            Authentication authentication
    ) {
        verifyAccountReadAccess(accountType, ownerUserId, companyId, authentication);
        Optional<HirrCreditAccountPositionEntity> opt = accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT
                ? accountPositionRepository.findByAccountTypeAndOwnerUserId(accountType, ownerUserId)
                : accountPositionRepository.findByAccountTypeAndCompanyId(accountType, companyId);

        return opt.map(this::toPositionDto).orElseGet(() -> HirrCreditAccountPositionDto.builder()
                .accountReference("UNINITIALIZED")
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .availableCredits(BigDecimal.ZERO.setScale(2))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .recoveryRestrictionActive(false)
                .frozenForFraud(false)
                .allowNegativeBalance(false)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<HirrCreditLedgerTransactionDto> listAccountTransactions(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            Authentication authentication
    ) {
        verifyAccountReadAccess(accountType, ownerUserId, companyId, authentication);
        List<HirrCreditLedgerTransactionEntity> txs = accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT
                ? creditTransactionRepository.findByOwnerUserIdOrderByCreatedAtDesc(ownerUserId)
                : creditTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        return txs.stream().map(this::toTransactionDto).toList();
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private HirrCreditRewardPolicyEntity resolveApplicablePolicy(IssueReferralCreditAwardRequest request) {
        LocalDateTime now = LocalDateTime.now();
        if (request.getPolicyReference() != null && !request.getPolicyReference().isBlank()) {
            HirrCreditRewardPolicyEntity explicit = rewardPolicyRepository
                    .findByPolicyReference(request.getPolicyReference().trim())
                    .orElseThrow(() -> new ReferralDomainException(
                            "Specified Hirr Credit reward policy not found: " + request.getPolicyReference()));
            validatePolicyActiveAndTenantMatched(explicit, request.getCompanyId(), now);
            return explicit;
        }

        List<HirrCreditRewardPolicyEntity> campaignPolicies =
                rewardPolicyRepository.findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(
                        request.getCompanyId(),
                        request.getCampaignId(),
                        CreditPolicyStatus.ACTIVE
                );
        for (HirrCreditRewardPolicyEntity policy : campaignPolicies) {
            if (isEffectiveAt(policy, now)) {
                return policy;
            }
        }
        return null;
    }

    private void validatePolicyActiveAndTenantMatched(
            HirrCreditRewardPolicyEntity policy,
            Long companyId,
            LocalDateTime evaluationTime
    ) {
        if (!policy.getCompanyId().equals(companyId)) {
            throw new ReferralDomainException("Reward policy tenant mismatch for companyId " + companyId);
        }
        if (policy.getStatus() != CreditPolicyStatus.ACTIVE) {
            throw new ReferralDomainException("Reward policy " + policy.getPolicyReference() + " is not ACTIVE");
        }
        if (!isEffectiveAt(policy, evaluationTime)) {
            throw new ReferralDomainException("Reward policy " + policy.getPolicyReference() + " is expired or not yet effective");
        }
    }

    private boolean isEffectiveAt(HirrCreditRewardPolicyEntity policy, LocalDateTime evalTime) {
        if (policy.getEffectiveFrom() != null && evalTime.isBefore(policy.getEffectiveFrom())) {
            return false;
        }
        if (policy.getEffectiveTo() != null && evalTime.isAfter(policy.getEffectiveTo())) {
            return false;
        }
        return true;
    }

    private BigDecimal resolveCreditQuantity(
            IssueReferralCreditAwardRequest request,
            HirrCreditRewardPolicyEntity policy,
            RewardMilestone milestone
    ) {
        BigDecimal qty = null;
        if (policy != null) {
            if (milestone == RewardMilestone.INTERVIEW_COMPLETED || milestone == RewardMilestone.FIRST_INTERVIEW_COMPLETED) {
                qty = policy.getInterviewMicroCreditQuantity() != null
                        && policy.getInterviewMicroCreditQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? policy.getInterviewMicroCreditQuantity()
                        : policy.getBaseCreditQuantity();
            } else {
                qty = policy.getHiringCreditQuantity() != null
                        && policy.getHiringCreditQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? policy.getHiringCreditQuantity()
                        : policy.getBaseCreditQuantity();
            }
            if (policy.getMaxCreditCap() != null && qty != null && qty.compareTo(policy.getMaxCreditCap()) > 0) {
                qty = policy.getMaxCreditCap();
            }
        }
        if ((qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) && request.getExplicitCreditQuantity() != null) {
            qty = request.getExplicitCreditQuantity();
            if (policy != null && policy.getMaxCreditCap() != null && qty.compareTo(policy.getMaxCreditCap()) > 0) {
                qty = policy.getMaxCreditCap();
            }
        }
        if (qty == null) {
            throw new ReferralDomainException(
                    "Unable to determine Hirr Credits quantity: provide an active HirrCreditRewardPolicy or explicitCreditQuantity");
        }
        return qty;
    }

    private int resolveRetentionDays(
            IssueReferralCreditAwardRequest request,
            HirrCreditRewardPolicyEntity policy,
            RewardMilestone milestone
    ) {
        if (request.getRetentionDaysOverride() != null) {
            return Math.max(request.getRetentionDaysOverride(), 0);
        }
        if (milestone == RewardMilestone.INTERVIEW_COMPLETED || milestone == RewardMilestone.FIRST_INTERVIEW_COMPLETED) {
            return 0;
        }
        if (policy != null && policy.getRetentionDays() != null) {
            return Math.max(policy.getRetentionDays(), 0);
        }
        return 90;
    }

    private HirrCreditAccountPositionEntity getOrCreateLockedAccountPosition(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId
    ) {
        Optional<HirrCreditAccountPositionEntity> locked = accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT
                ? accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(accountType, ownerUserId)
                : accountPositionRepository.findWithLockByAccountTypeAndCompanyId(accountType, companyId);

        if (locked.isPresent()) {
            return locked.get();
        }

        String acctRef = (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT ? "HCA-USR-" : "HCA-CMP-")
                + (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT ? ownerUserId : companyId)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        HirrCreditAccountPositionEntity created = HirrCreditAccountPositionEntity.builder()
                .accountReference(acctRef)
                .accountType(accountType)
                .ownerUserId(ownerUserId)
                .companyId(companyId)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .availableCredits(BigDecimal.ZERO.setScale(2))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .redeemedCredits(BigDecimal.ZERO.setScale(2))
                .expiredCredits(BigDecimal.ZERO.setScale(2))
                .reversedCredits(BigDecimal.ZERO.setScale(2))
                .unrecoveredRedeemedCredits(BigDecimal.ZERO.setScale(2))
                .recoveryRestrictionActive(false)
                .frozenForFraud(false)
                .allowNegativeBalance(false)
                .build();

        return accountPositionRepository.save(created);
    }

    private HirrCreditAccountPositionEntity getLockedPositionById(
            Long positionId,
            ReferralCreditAwardRecordEntity award
    ) {
        if (award.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            Optional<HirrCreditAccountPositionEntity> byOwner = accountPositionRepository
                    .findWithLockByAccountTypeAndOwnerUserId(award.getAccountType(), award.getReferrerUserId());
            if (byOwner.isPresent()) {
                return byOwner.get();
            }
        } else {
            Optional<HirrCreditAccountPositionEntity> byComp = accountPositionRepository
                    .findWithLockByAccountTypeAndCompanyId(award.getAccountType(), award.getCompanyId());
            if (byComp.isPresent()) {
                return byComp.get();
            }
        }
        return accountPositionRepository.findById(positionId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit account position not found: " + positionId));
    }

    private void verifyPlatformAdmin(Authentication authentication) {
        UserPrincipal principal = extractPrincipal(authentication);
        if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
            throw new UnauthorizedException("Only platform administrators may perform administrative credit adjustments");
        }
    }

    private void verifyCompanyAdminOrPlatformAccess(Long companyId, Authentication authentication) {
        UserPrincipal principal = extractPrincipal(authentication);
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException(
                        "User does not have active tenant authorization for companyId " + companyId));
    }

    private void verifyIndividualUserOrPlatformAccess(Long userId, Authentication authentication) {
        UserPrincipal principal = extractPrincipal(authentication);
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (!principal.getId().equals(userId)) {
            throw new UnauthorizedException("Cannot access another user's individual Hirr Credits records");
        }
    }

    private void verifyAwardReadAccess(ReferralCreditAwardRecordEntity award, Authentication authentication) {
        UserPrincipal principal = extractPrincipal(authentication);
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (principal.getId().equals(award.getReferrerUserId())) {
            return;
        }
        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);
    }

    private void verifyAccountReadAccess(
            HirrCreditAccountType accountType,
            Long ownerUserId,
            Long companyId,
            Authentication authentication
    ) {
        if (accountType == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            verifyIndividualUserOrPlatformAccess(ownerUserId, authentication);
        } else {
            verifyCompanyAdminOrPlatformAccess(companyId, authentication);
        }
    }

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
    }

    private Long extractActorUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String extractActorRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal && principal.getRole() != null) {
            return principal.getRole().name();
        }
        return "SYSTEM";
    }

    private void recordAuditLog(
            String entityType,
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
        HirrCreditDomainAuditLogEntity logEntity = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("CAD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .companyId(companyId)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .action(action)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .correlationId(correlationId)
                .build();
        auditLogRepository.save(logEntity);
    }

    private ReferralCreditAwardDto toAwardDto(
            ReferralCreditAwardRecordEntity entity,
            String latestTxRef,
            boolean idempotentReplay
    ) {
        return ReferralCreditAwardDto.builder()
                .id(entity.getId())
                .creditAwardReference(entity.getCreditAwardReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .referrerUserId(entity.getReferrerUserId())
                .candidateUserId(entity.getCandidateUserId())
                .accountPositionId(entity.getAccountPositionId())
                .accountType(entity.getAccountType())
                .sourceType(entity.getSourceType())
                .sourceEligibilityType(entity.getSourceEligibilityType())
                .sourceEligibilityId(entity.getSourceEligibilityId())
                .qualifyingMilestone(entity.getQualifyingMilestone())
                .rewardUnitType(entity.getRewardUnitType())
                .creditQuantity(entity.getCreditQuantity())
                .availableCreditQuantity(entity.getAvailableCreditQuantity())
                .redeemedCreditQuantity(entity.getRedeemedCreditQuantity())
                .reversedCreditQuantity(entity.getReversedCreditQuantity())
                .expiredCreditQuantity(entity.getExpiredCreditQuantity())
                .unrecoveredCreditQuantity(entity.getUnrecoveredCreditQuantity())
                .lifecycleState(entity.getLifecycleState())
                .retentionDays(entity.getRetentionDays())
                .retentionStartsAt(entity.getRetentionStartsAt())
                .retentionEndsAt(entity.getRetentionEndsAt())
                .maturedAt(entity.getMaturedAt())
                .expirationAt(entity.getExpirationAt())
                .cancelledOrReversedAt(entity.getCancelledOrReversedAt())
                .reversalDisposition(entity.getReversalDisposition())
                .reversalReasonType(entity.getReversalReasonType())
                .reversalReasonNotes(entity.getReversalReasonNotes())
                .fraudInvestigationOpen(Boolean.TRUE.equals(entity.getFraudInvestigationOpen()))
                .fraudConfirmed(Boolean.TRUE.equals(entity.getFraudConfirmed()))
                .policyId(entity.getPolicyId())
                .policyReference(entity.getPolicyReference())
                .policyVersion(entity.getPolicyVersion())
                .monetaryAllocationId(entity.getMonetaryAllocationId())
                .monetaryPayableId(entity.getMonetaryPayableId())
                .monetaryCorrelationRef(entity.getMonetaryCorrelationRef())
                .sourceEventId(entity.getSourceEventId())
                .idempotencyKey(entity.getIdempotencyKey())
                .latestTransactionReference(latestTxRef != null ? latestTxRef : entity.getLedgerTransactionReference())
                .ledgerTransactionReference(entity.getLedgerTransactionReference() != null ? entity.getLedgerTransactionReference() : latestTxRef)
                .eligibilityStatus(entity.getEligibilityStatus())
                .approvalStatus(entity.getApprovalStatus())
                .approvedByUserId(entity.getApprovedByUserId())
                .approvedAt(entity.getApprovedAt())
                .rejectionReason(entity.getRejectionReason())
                .eligibilityEvaluatedAt(entity.getEligibilityEvaluatedAt())
                .issuanceStatus(entity.getIssuanceStatus())
                .issuedAt(entity.getIssuedAt())
                .idempotentReplay(idempotentReplay)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private HirrCreditAccountPositionDto toPositionDto(HirrCreditAccountPositionEntity entity) {
        return HirrCreditAccountPositionDto.builder()
                .id(entity.getId())
                .accountReference(entity.getAccountReference())
                .accountType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .platformWalletCode(entity.getPlatformWalletCode())
                .walletStatus(entity.getWalletStatus() != null ? entity.getWalletStatus() : HirrCreditWalletStatus.ACTIVE)
                .walletPurpose(entity.getWalletPurpose() != null ? entity.getWalletPurpose() : "GENERAL_CREDITS")
                .provisioningSource(entity.getProvisioningSource() != null ? entity.getProvisioningSource() : WalletProvisioningSource.ON_DEMAND)
                .provisionedByUserId(entity.getProvisionedByUserId())
                .policyReference(entity.getPolicyReference())
                .statusReason(entity.getStatusReason())
                .statusChangedAt(entity.getStatusChangedAt())
                .statusChangedByUserId(entity.getStatusChangedByUserId())
                .closedAt(entity.getClosedAt())
                .rewardUnitType(entity.getRewardUnitType())
                .pendingCredits(entity.getPendingCredits())
                .availableCredits(entity.getAvailableCredits())
                .reservedCredits(entity.getReservedCredits())
                .redeemedCredits(entity.getRedeemedCredits())
                .expiredCredits(entity.getExpiredCredits())
                .reversedCredits(entity.getReversedCredits())
                .unrecoveredRedeemedCredits(entity.getUnrecoveredRedeemedCredits())
                .recoveryRestrictionActive(Boolean.TRUE.equals(entity.getRecoveryRestrictionActive()))
                .frozenForFraud(Boolean.TRUE.equals(entity.getFrozenForFraud()))
                .allowNegativeBalance(Boolean.TRUE.equals(entity.getAllowNegativeBalance()))
                .lastTransactionReference(entity.getLastTransactionReference())
                .lastActivityAt(entity.getLastActivityAt())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private HirrCreditLedgerTransactionDto toTransactionDto(HirrCreditLedgerTransactionEntity entity) {
        return HirrCreditLedgerTransactionDto.builder()
                .id(entity.getId())
                .transactionReference(entity.getTransactionReference())
                .accountPositionId(entity.getAccountPositionId())
                .accountType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .creditAwardId(entity.getCreditAwardId())
                .creditAwardReference(entity.getCreditAwardReference())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .transactionType(entity.getTransactionType())
                .sourceType(entity.getSourceType())
                .rewardUnitType(entity.getRewardUnitType())
                .creditQuantity(entity.getCreditQuantity())
                .pendingBefore(entity.getPendingBefore())
                .pendingAfter(entity.getPendingAfter())
                .availableBefore(entity.getAvailableBefore())
                .availableAfter(entity.getAvailableAfter())
                .reservedBefore(entity.getReservedBefore())
                .reservedAfter(entity.getReservedAfter())
                .lifecycleStateBefore(entity.getLifecycleStateBefore())
                .lifecycleStateAfter(entity.getLifecycleStateAfter())
                .policyReference(entity.getPolicyReference())
                .policyVersion(entity.getPolicyVersion())
                .monetaryCorrelationRef(entity.getMonetaryCorrelationRef())
                .compensatedTransactionId(entity.getCompensatedTransactionId())
                .signedCreditDelta(entity.getSignedCreditDelta())
                .relatedTransactionReference(entity.getRelatedTransactionReference())
                .transactionStatus(entity.getTransactionStatus())
                .sourceEventReference(entity.getSourceEventReference())
                .reason(entity.getReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .actorUserId(entity.getActorUserId())
                .actorRole(entity.getActorRole())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

