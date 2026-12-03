package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.event.CreditAwardExpiredEvent;
import com.hyrrapp.modules.referral.credits.event.CreditAwardMaturedEvent;
import com.hyrrapp.modules.referral.credits.event.CreditLifecycleFailedEvent;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditLifecycleServiceImpl implements HirrCreditLifecycleService {

    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerService ledgerService;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditRewardPolicyRepository rewardPolicyRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public CreditAwardLifecycleDetailDto matureSingleAward(
            String creditAwardReference,
            CreditMaturationRequest request,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required for credit award maturation");
        }
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit award maturation");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        return processMaturation(award, request, authentication);
    }

    @Override
    @Transactional
    public CreditAwardLifecycleDetailDto expireSingleAward(
            String creditAwardReference,
            CreditExpirationRequest request,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required for credit award expiration");
        }
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit award expiration");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        return processExpiration(award, request, authentication);
    }

    @Override
    @Transactional
    public CreditMaturationSweepResultDto executeMaturationSweep(
            CreditLifecycleSweepRequest request,
            Authentication authentication
    ) {
        if (request != null && request.getCompanyId() != null) {
            verifyCompanyAdminOrPlatformAccess(request.getCompanyId(), authentication);
        } else {
            verifyPlatformAdminAccess(authentication);
        }

        long startTime = System.currentTimeMillis();
        String sweepId = "SWEEP-MATURE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int batchSize = (request != null && request.getBatchSize() != null && request.getBatchSize() > 0)
                ? Math.min(request.getBatchSize(), 500)
                : 100;

        LocalDateTime evalTime = (request != null && request.getEvaluationTimestamp() != null)
                ? request.getEvaluationTimestamp()
                : LocalDateTime.now();

        boolean dryRun = request != null && Boolean.TRUE.equals(request.getDryRun());
        Pageable pageable = PageRequest.of(0, batchSize);

        List<ReferralCreditAwardRecordEntity> candidates = (request != null && request.getCompanyId() != null)
                ? creditAwardRepository.findPendingAwardsEligibleForMaturationByCompany(request.getCompanyId(), evalTime, pageable)
                : creditAwardRepository.findPendingAwardsEligibleForMaturation(evalTime, pageable);

        int processed = 0;
        int matured = 0;
        int skipped = 0;
        int failed = 0;
        BigDecimal totalMaturedCredits = BigDecimal.ZERO;
        List<String> maturedRefs = new ArrayList<>();
        List<String> skippedReasons = new ArrayList<>();
        List<String> failureDetails = new ArrayList<>();

        for (ReferralCreditAwardRecordEntity candidate : candidates) {
            processed++;
            if (dryRun) {
                matured++;
                totalMaturedCredits = totalMaturedCredits.add(candidate.getCreditQuantity());
                maturedRefs.add(candidate.getCreditAwardReference() + " [DRY-RUN]");
                continue;
            }

            try {
                CreditMaturationRequest itemReq = CreditMaturationRequest.builder()
                        .idempotencyKey(sweepId + ":" + candidate.getCreditAwardReference())
                        .evaluationTimestamp(evalTime)
                        .maturationNotes("Automated sweep maturation " + sweepId)
                        .correlationReference(sweepId)
                        .build();

                CreditAwardLifecycleDetailDto detail = processMaturation(candidate, itemReq, authentication);
                matured++;
                totalMaturedCredits = totalMaturedCredits.add(detail.getCreditQuantity());
                maturedRefs.add(detail.getCreditAwardReference());
            } catch (Exception ex) {
                failed++;
                failureDetails.add("Award " + candidate.getCreditAwardReference() + ": " + ex.getMessage());
                log.error("Maturation sweep {} failed for award {}: {}", sweepId, candidate.getCreditAwardReference(), ex.getMessage());

                // Update failure metadata on award record in independent transaction
                recordLifecycleFailure(candidate, "MATURATION", ex.getMessage());
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        log.info("Maturation sweep {} finished: processed={}, matured={}, failed={}, totalCredits={}",
                sweepId, processed, matured, failed, totalMaturedCredits);

        return CreditMaturationSweepResultDto.builder()
                .sweepId(sweepId)
                .executedAt(evalTime)
                .companyId(request != null ? request.getCompanyId() : null)
                .dryRun(dryRun)
                .processedCount(processed)
                .maturedCount(matured)
                .skippedCount(skipped)
                .failedCount(failed)
                .totalCreditsMatured(totalMaturedCredits)
                .maturedAwardReferences(maturedRefs)
                .skippedReasons(skippedReasons)
                .failureDetails(failureDetails)
                .executionDurationMs(duration)
                .build();
    }

    @Override
    @Transactional
    public CreditExpirationSweepResultDto executeExpirationSweep(
            CreditLifecycleSweepRequest request,
            Authentication authentication
    ) {
        if (request != null && request.getCompanyId() != null) {
            verifyCompanyAdminOrPlatformAccess(request.getCompanyId(), authentication);
        } else {
            verifyPlatformAdminAccess(authentication);
        }

        long startTime = System.currentTimeMillis();
        String sweepId = "SWEEP-EXPIRE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int batchSize = (request != null && request.getBatchSize() != null && request.getBatchSize() > 0)
                ? Math.min(request.getBatchSize(), 500)
                : 100;

        LocalDateTime evalTime = (request != null && request.getEvaluationTimestamp() != null)
                ? request.getEvaluationTimestamp()
                : LocalDateTime.now();

        boolean dryRun = request != null && Boolean.TRUE.equals(request.getDryRun());
        Pageable pageable = PageRequest.of(0, batchSize);

        List<ReferralCreditAwardRecordEntity> candidates = (request != null && request.getCompanyId() != null)
                ? creditAwardRepository.findAvailableAwardsEligibleForExpirationByCompany(request.getCompanyId(), evalTime, pageable)
                : creditAwardRepository.findAvailableAwardsEligibleForExpiration(evalTime, pageable);

        int processed = 0;
        int expired = 0;
        int skipped = 0;
        int failed = 0;
        BigDecimal totalExpiredCredits = BigDecimal.ZERO;
        List<String> expiredRefs = new ArrayList<>();
        List<String> skippedReasons = new ArrayList<>();
        List<String> failureDetails = new ArrayList<>();

        for (ReferralCreditAwardRecordEntity candidate : candidates) {
            processed++;
            if (dryRun) {
                expired++;
                totalExpiredCredits = totalExpiredCredits.add(candidate.getAvailableCreditQuantity());
                expiredRefs.add(candidate.getCreditAwardReference() + " [DRY-RUN]");
                continue;
            }

            try {
                CreditExpirationRequest itemReq = CreditExpirationRequest.builder()
                        .idempotencyKey(sweepId + ":" + candidate.getCreditAwardReference())
                        .evaluationTimestamp(evalTime)
                        .expirationNotes("Automated sweep expiration " + sweepId)
                        .build();

                CreditAwardLifecycleDetailDto detail = processExpiration(candidate, itemReq, authentication);
                expired++;
                totalExpiredCredits = totalExpiredCredits.add(candidate.getExpiredCreditQuantity());
                expiredRefs.add(detail.getCreditAwardReference());
            } catch (Exception ex) {
                failed++;
                failureDetails.add("Award " + candidate.getCreditAwardReference() + ": " + ex.getMessage());
                log.error("Expiration sweep {} failed for award {}: {}", sweepId, candidate.getCreditAwardReference(), ex.getMessage());

                recordLifecycleFailure(candidate, "EXPIRATION", ex.getMessage());
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        log.info("Expiration sweep {} finished: processed={}, expired={}, failed={}, totalCredits={}",
                sweepId, processed, expired, failed, totalExpiredCredits);

        return CreditExpirationSweepResultDto.builder()
                .sweepId(sweepId)
                .executedAt(evalTime)
                .companyId(request != null ? request.getCompanyId() : null)
                .dryRun(dryRun)
                .processedCount(processed)
                .expiredCount(expired)
                .skippedCount(skipped)
                .failedCount(failed)
                .totalCreditsExpired(totalExpiredCredits)
                .expiredAwardReferences(expiredRefs)
                .skippedReasons(skippedReasons)
                .failureDetails(failureDetails)
                .executionDurationMs(duration)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditAwardLifecycleDetailDto> getPendingAwards(
            Long companyId,
            Long referrerUserId,
            Pageable pageable,
            Authentication authentication
    ) {
        verifyReadAuthorization(companyId, referrerUserId, authentication);

        Page<ReferralCreditAwardRecordEntity> page;
        if (referrerUserId != null) {
            page = creditAwardRepository.findByReferrerUserIdAndLifecycleStateOrderByRetentionEndsAtAsc(
                    referrerUserId, CreditRewardLifecycleState.PENDING, pageable
            );
        } else if (companyId != null) {
            page = creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByRetentionEndsAtAsc(
                    companyId, CreditRewardLifecycleState.PENDING, pageable
            );
        } else {
            page = creditAwardRepository.findByLifecycleStateOrderByRetentionEndsAtAsc(
                    CreditRewardLifecycleState.PENDING, pageable
            );
        }

        return page.map(this::toLifecycleDetailDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditAwardLifecycleDetailDto> getExpiredAwards(
            Long companyId,
            Long referrerUserId,
            Pageable pageable,
            Authentication authentication
    ) {
        verifyReadAuthorization(companyId, referrerUserId, authentication);

        Page<ReferralCreditAwardRecordEntity> page;
        if (referrerUserId != null) {
            page = creditAwardRepository.findByReferrerUserIdAndLifecycleStateOrderByExpirationAtAsc(
                    referrerUserId, CreditRewardLifecycleState.EXPIRED, pageable
            );
        } else if (companyId != null) {
            page = creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByExpirationAtAsc(
                    companyId, CreditRewardLifecycleState.EXPIRED, pageable
            );
        } else {
            page = creditAwardRepository.findByLifecycleStateOrderByExpirationAtAsc(
                    CreditRewardLifecycleState.EXPIRED, pageable
            );
        }

        return page.map(this::toLifecycleDetailDto);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditLifecycleAuditSummaryDto getLifecycleAuditSummary(
            Long companyId,
            Authentication authentication
    ) {
        if (companyId != null) {
            verifyCompanyAdminOrPlatformAccess(companyId, authentication);
        } else {
            verifyPlatformAdminAccess(authentication);
        }

        LocalDateTime now = LocalDateTime.now();

        List<ReferralCreditAwardRecordEntity> pendingAwards = (companyId != null)
                ? creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(companyId, CreditRewardLifecycleState.PENDING)
                : creditAwardRepository.findAll().stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.PENDING)
                .toList();

        List<ReferralCreditAwardRecordEntity> availableAwards = (companyId != null)
                ? creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(companyId, CreditRewardLifecycleState.AVAILABLE)
                : creditAwardRepository.findAll().stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE)
                .toList();

        List<ReferralCreditAwardRecordEntity> expiredAwards = (companyId != null)
                ? creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(companyId, CreditRewardLifecycleState.EXPIRED)
                : creditAwardRepository.findAll().stream()
                .filter(a -> a.getLifecycleState() == CreditRewardLifecycleState.EXPIRED)
                .toList();

        BigDecimal pendingCredits = pendingAwards.stream()
                .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal availableCredits = availableAwards.stream()
                .map(ReferralCreditAwardRecordEntity::getAvailableCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal expiredCredits = expiredAwards.stream()
                .map(ReferralCreditAwardRecordEntity::getExpiredCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ReferralCreditAwardRecordEntity> overduePending = pendingAwards.stream()
                .filter(a -> a.getRetentionEndsAt() != null && a.getRetentionEndsAt().isBefore(now))
                .toList();

        BigDecimal overduePendingCredits = overduePending.stream()
                .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ReferralCreditAwardRecordEntity> overdueAvailable = availableAwards.stream()
                .filter(a -> a.getExpirationAt() != null && a.getExpirationAt().isBefore(now))
                .toList();

        BigDecimal overdueAvailableCredits = overdueAvailable.stream()
                .map(ReferralCreditAwardRecordEntity::getAvailableCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ReferralCreditAwardRecordEntity> fraudBlocked = pendingAwards.stream()
                .filter(a -> Boolean.TRUE.equals(a.getFraudInvestigationOpen()) || Boolean.TRUE.equals(a.getFraudConfirmed()))
                .toList();

        BigDecimal fraudBlockedCredits = fraudBlocked.stream()
                .map(ReferralCreditAwardRecordEntity::getCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long failedCount = pendingAwards.stream()
                .filter(a -> a.getLifecycleFailureReason() != null && !a.getLifecycleFailureReason().isBlank())
                .count();

        return CreditLifecycleAuditSummaryDto.builder()
                .companyId(companyId)
                .evaluatedAt(now)
                .totalPendingAwards(pendingAwards.size())
                .totalPendingCredits(pendingCredits)
                .totalAvailableAwards(availableAwards.size())
                .totalAvailableCredits(availableCredits)
                .totalExpiredAwards(expiredAwards.size())
                .totalExpiredCredits(expiredCredits)
                .overdueMaturationAwardsCount(overduePending.size())
                .overdueMaturationCredits(overduePendingCredits)
                .overdueExpirationAwardsCount(overdueAvailable.size())
                .overdueExpirationCredits(overdueAvailableCredits)
                .fraudBlockedAwardsCount(fraudBlocked.size())
                .fraudBlockedCredits(fraudBlockedCredits)
                .failedLifecycleAwardsCount(failedCount)
                .build();
    }

    @Override
    @Transactional
    public CreditAwardLifecycleDetailDto reconcileInconsistentLifecycle(
            String creditAwardReference,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required for lifecycle reconciliation");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository
                .findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        // Check if maturation transaction exists in ledger but award state is still PENDING
        if (award.getLifecycleState() == CreditRewardLifecycleState.PENDING && award.getMaturationTxReference() != null) {
            Optional<HirrCreditLedgerTransactionEntity> tx = ledgerTransactionRepository.findByTransactionReference(award.getMaturationTxReference());
            if (tx.isPresent() && "COMMITTED".equalsIgnoreCase(tx.get().getTransactionStatus())) {
                award.setLifecycleState(CreditRewardLifecycleState.AVAILABLE);
                award.setAvailableCreditQuantity(award.getCreditQuantity());
                award.setMaturedAt(tx.get().getCreatedAt());
                award.setLifecycleFailureReason(null);
                creditAwardRepository.save(award);
                log.info("Reconciled award {} from PENDING to AVAILABLE based on committed ledger tx {}",
                        award.getCreditAwardReference(), tx.get().getTransactionReference());
            }
        }

        return toLifecycleDetailDto(award);
    }

    // =========================================================================
    // INTERNAL LIFECYCLE PROCESSING HELPERS
    // =========================================================================

    private CreditAwardLifecycleDetailDto processMaturation(
            ReferralCreditAwardRecordEntity award,
            CreditMaturationRequest request,
            Authentication authentication
    ) {
        LocalDateTime now = request.getEvaluationTimestamp() != null ? request.getEvaluationTimestamp() : LocalDateTime.now();

        // 1. Idempotency Check: if already matured (AVAILABLE), return immediately
        if (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE) {
            log.info("Credit award ref={} is already in AVAILABLE state; idempotent replay", award.getCreditAwardReference());
            return toLifecycleDetailDto(award);
        }

        // 2. Validate current state allows maturation
        if (award.getLifecycleState() != CreditRewardLifecycleState.PENDING) {
            throw new ReferralDomainException("Cannot mature credit award in state " + award.getLifecycleState()
                    + "; award must be in PENDING state");
        }

        // 3. Fraud and disqualification holds
        if (Boolean.TRUE.equals(award.getFraudConfirmed())) {
            throw new ReferralDomainException("Cannot mature credit award with confirmed fraud");
        }
        if (Boolean.TRUE.equals(award.getFraudInvestigationOpen()) && !Boolean.TRUE.equals(request.getFraudClearConfirmed())) {
            throw new ReferralDomainException("Cannot mature credit award while fraud investigation remains open");
        }

        // 4. Retention timestamp check
        if (award.getRetentionEndsAt() != null
                && now.isBefore(award.getRetentionEndsAt())
                && !Boolean.TRUE.equals(request.getForceOverrideRetentionWindow())) {
            throw new ReferralDomainException("Retention period has not elapsed. Retention ends at " + award.getRetentionEndsAt());
        }

        // 5. Post maturation ledger transaction
        HirrCreditAccountPositionEntity position = accountPositionRepository
                .findWithLockById(award.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet account position not found: " + award.getAccountPositionId()));

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String idemKey = "TX:MATURE:" + request.getIdempotencyKey().trim();

        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(position.getId())
                .walletReference(position.getAccountReference())
                .accountType(award.getAccountType())
                .ownerUserId(position.getOwnerUserId())
                .companyId(award.getCompanyId())
                .creditAwardId(award.getId())
                .creditAwardReference(award.getCreditAwardReference())
                .referralSubmissionId(award.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .sourceType(award.getSourceType())
                .rewardUnitType(award.getRewardUnitType())
                .creditQuantity(award.getCreditQuantity())
                .targetLifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .policyReference(award.getPolicyReference())
                .policyVersion(award.getPolicyVersion())
                .monetaryCorrelationRef(request.getCorrelationReference() != null ? request.getCorrelationReference() : award.getMonetaryCorrelationRef())
                .reason(request.getMaturationNotes() != null ? request.getMaturationNotes() : "Retention period satisfied; credits released to AVAILABLE")
                .idempotencyKey(idemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx = ledgerService.recordTransaction(ledgerReq, authentication);

        // 6. Update award record
        award.setLifecycleState(CreditRewardLifecycleState.AVAILABLE);
        award.setAvailableCreditQuantity(award.getCreditQuantity());
        award.setMaturedAt(now);
        award.setMaturationProcessedAt(now);
        award.setMaturationTxReference(ledgerTx.getTransactionReference());
        award.setLedgerTransactionReference(ledgerTx.getTransactionReference());
        award.setFraudInvestigationOpen(false);
        award.setLifecycleFailureReason(null);
        award.setUpdatedByUserId(actorUserId);

        // Calculate expiration date if not yet assigned
        if (award.getExpirationAt() == null) {
            award.setExpirationAt(resolveExpirationTimestamp(award, now));
        }

        ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);

        // 7. Record Domain Audit Log
        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                "MATURE_CREDIT_AWARD",
                CreditRewardLifecycleState.PENDING.name(),
                CreditRewardLifecycleState.AVAILABLE.name(),
                "Award matured to AVAILABLE with txRef=" + ledgerTx.getTransactionReference(),
                saved.getCreditAwardReference()
        );

        // 8. Publish Domain Event
        publishMaturedEvent(saved, position.getAccountReference(), ledgerTx.getTransactionReference(), now);

        return toLifecycleDetailDto(saved);
    }

    private CreditAwardLifecycleDetailDto processExpiration(
            ReferralCreditAwardRecordEntity award,
            CreditExpirationRequest request,
            Authentication authentication
    ) {
        LocalDateTime now = request.getEvaluationTimestamp() != null ? request.getEvaluationTimestamp() : LocalDateTime.now();

        // 1. Idempotency Check: if already EXPIRED, return immediately
        if (award.getLifecycleState() == CreditRewardLifecycleState.EXPIRED) {
            log.info("Credit award ref={} is already EXPIRED; idempotent replay", award.getCreditAwardReference());
            return toLifecycleDetailDto(award);
        }

        // 2. State check: only AVAILABLE awards can expire
        if (award.getLifecycleState() != CreditRewardLifecycleState.AVAILABLE) {
            throw new ReferralDomainException("Cannot expire credit award in state " + award.getLifecycleState()
                    + "; award must be in AVAILABLE state");
        }

        // 3. Non-expiring policy check
        if (isNonExpiringPolicy(award)) {
            throw new ReferralDomainException("Credit award is governed by a NON_EXPIRING policy and cannot be expired");
        }

        // 4. Expiration date check
        if (award.getExpirationAt() != null
                && now.isBefore(award.getExpirationAt())
                && !Boolean.TRUE.equals(request.getForceOverrideExpirationWindow())) {
            throw new ReferralDomainException("Credit award validity has not elapsed. Expiration date is " + award.getExpirationAt());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        BigDecimal availableQty = award.getAvailableCreditQuantity();

        // 5. If available credit quantity is already zero (fully redeemed), mark as expired without ledger deduction
        if (availableQty == null || availableQty.compareTo(BigDecimal.ZERO) <= 0) {
            award.setLifecycleState(CreditRewardLifecycleState.EXPIRED);
            award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
            award.setExpirationProcessedAt(now);
            award.setLifecycleFailureReason(null);
            award.setUpdatedByUserId(actorUserId);
            ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);
            return toLifecycleDetailDto(saved);
        }

        // 6. Post expiration ledger transaction for remaining available credits
        HirrCreditAccountPositionEntity position = accountPositionRepository
                .findWithLockById(award.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet account position not found: " + award.getAccountPositionId()));

        // Safety bound: cannot expire more than the wallet's actual available balance
        BigDecimal qtyToExpire = availableQty.min(position.getAvailableCredits());
        if (qtyToExpire.compareTo(BigDecimal.ZERO) <= 0) {
            award.setLifecycleState(CreditRewardLifecycleState.EXPIRED);
            award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2));
            award.setExpirationProcessedAt(now);
            award.setUpdatedByUserId(actorUserId);
            ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);
            return toLifecycleDetailDto(saved);
        }

        String idemKey = "TX:EXPIRE:" + request.getIdempotencyKey().trim();

        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(position.getId())
                .walletReference(position.getAccountReference())
                .accountType(award.getAccountType())
                .ownerUserId(position.getOwnerUserId())
                .companyId(award.getCompanyId())
                .creditAwardId(award.getId())
                .creditAwardReference(award.getCreditAwardReference())
                .referralSubmissionId(award.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .sourceType(award.getSourceType())
                .rewardUnitType(award.getRewardUnitType())
                .creditQuantity(qtyToExpire)
                .targetLifecycleState(CreditRewardLifecycleState.EXPIRED)
                .policyReference(award.getPolicyReference())
                .policyVersion(award.getPolicyVersion())
                .reason(request.getExpirationNotes() != null ? request.getExpirationNotes() : "Validity period elapsed; unredeemed credits forfeited")
                .idempotencyKey(idemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx = ledgerService.recordTransaction(ledgerReq, authentication);

        // 7. Update award record
        award.setLifecycleState(CreditRewardLifecycleState.EXPIRED);
        award.setExpiredCreditQuantity(award.getExpiredCreditQuantity().add(qtyToExpire));
        award.setAvailableCreditQuantity(availableQty.subtract(qtyToExpire).max(BigDecimal.ZERO).setScale(2));
        award.setExpirationProcessedAt(now);
        award.setExpirationTxReference(ledgerTx.getTransactionReference());
        award.setLifecycleFailureReason(null);
        award.setUpdatedByUserId(actorUserId);

        ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);

        // 8. Record Domain Audit Log
        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                "EXPIRE_CREDIT_AWARD",
                CreditRewardLifecycleState.AVAILABLE.name(),
                CreditRewardLifecycleState.EXPIRED.name(),
                "Expired " + qtyToExpire + " credits with txRef=" + ledgerTx.getTransactionReference(),
                saved.getCreditAwardReference()
        );

        // 9. Publish Domain Event
        publishExpiredEvent(saved, position.getAccountReference(), ledgerTx.getTransactionReference(), qtyToExpire, now);

        return toLifecycleDetailDto(saved);
    }

    private void recordLifecycleFailure(ReferralCreditAwardRecordEntity award, String operation, String reason) {
        try {
            award.setLifecycleFailureReason(reason);
            award.setLifecycleAttemptCount(award.getLifecycleAttemptCount() != null ? award.getLifecycleAttemptCount() + 1 : 1);
            creditAwardRepository.save(award);

            eventPublisher.publishEvent(CreditLifecycleFailedEvent.builder()
                    .creditAwardReference(award.getCreditAwardReference())
                    .companyId(award.getCompanyId())
                    .operationType(operation)
                    .failureReason(reason)
                    .attemptCount(award.getLifecycleAttemptCount())
                    .failedAt(LocalDateTime.now())
                    .build());
        } catch (Exception ex) {
            log.warn("Could not record lifecycle failure on award {}: {}", award.getCreditAwardReference(), ex.getMessage());
        }
    }

    private LocalDateTime resolveExpirationTimestamp(ReferralCreditAwardRecordEntity award, LocalDateTime baseTime) {
        if (award.getPolicyId() != null) {
            Optional<HirrCreditRewardPolicyEntity> policy = rewardPolicyRepository.findById(award.getPolicyId());
            if (policy.isPresent()) {
                HirrCreditRewardPolicyEntity p = policy.get();
                if (p.getExpirationPolicyType() == CreditExpirationPolicyType.NON_EXPIRING_APPROVED) {
                    return null;
                }
                int days = p.getExpirationDays() != null ? p.getExpirationDays() : 365;
                return baseTime.plusDays(days);
            }
        }
        return baseTime.plusDays(365); // standard 1-year default
    }

    private boolean isNonExpiringPolicy(ReferralCreditAwardRecordEntity award) {
        if (award.getExpirationAt() == null) {
            return true;
        }
        if (award.getPolicyId() != null) {
            Optional<HirrCreditRewardPolicyEntity> policy = rewardPolicyRepository.findById(award.getPolicyId());
            if (policy.isPresent() && policy.get().getExpirationPolicyType() == CreditExpirationPolicyType.NON_EXPIRING_APPROVED) {
                return true;
            }
        }
        return false;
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
        try {
            HirrCreditDomainAuditLogEntity logEntity = HirrCreditDomainAuditLogEntity.builder()
                    .auditReference("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .entityType("REFERRAL_CREDIT_AWARD_LIFECYCLE")
                    .entityId(entityId)
                    .companyId(companyId)
                    .actorUserId(actorUserId)
                    .actorRole(actorRole)
                    .action(action)
                    .previousState(previousState)
                    .newState(newState)
                    .reason(reason)
                    .correlationId(correlationId)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception ex) {
            log.warn("Failed to write lifecycle audit log for award id={}: {}", entityId, ex.getMessage());
        }
    }

    private void publishMaturedEvent(ReferralCreditAwardRecordEntity award, String walletRef, String txRef, LocalDateTime now) {
        try {
            eventPublisher.publishEvent(CreditAwardMaturedEvent.builder()
                    .creditAwardReference(award.getCreditAwardReference())
                    .walletReference(walletRef)
                    .companyId(award.getCompanyId())
                    .referrerUserId(award.getReferrerUserId())
                    .referralSubmissionId(award.getReferralSubmissionId())
                    .creditQuantity(award.getCreditQuantity())
                    .ledgerTransactionReference(txRef)
                    .maturedAt(now)
                    .policyReference(award.getPolicyReference())
                    .triggerSource("LIFECYCLE_MATURATION_ENGINE")
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to publish CreditAwardMaturedEvent: {}", ex.getMessage());
        }
    }

    private void publishExpiredEvent(ReferralCreditAwardRecordEntity award, String walletRef, String txRef, BigDecimal expiredQty, LocalDateTime now) {
        try {
            eventPublisher.publishEvent(CreditAwardExpiredEvent.builder()
                    .creditAwardReference(award.getCreditAwardReference())
                    .walletReference(walletRef)
                    .companyId(award.getCompanyId())
                    .referrerUserId(award.getReferrerUserId())
                    .referralSubmissionId(award.getReferralSubmissionId())
                    .expiredCreditQuantity(expiredQty)
                    .remainingUnexpiredCredits(award.getAvailableCreditQuantity())
                    .ledgerTransactionReference(txRef)
                    .expiredAt(now)
                    .policyReference(award.getPolicyReference())
                    .triggerSource("LIFECYCLE_EXPIRATION_ENGINE")
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to publish CreditAwardExpiredEvent: {}", ex.getMessage());
        }
    }

    private CreditAwardLifecycleDetailDto toLifecycleDetailDto(ReferralCreditAwardRecordEntity entity) {
        LocalDateTime now = LocalDateTime.now();
        boolean retentionSatisfied = entity.getRetentionEndsAt() == null || !now.isBefore(entity.getRetentionEndsAt());
        boolean expirationReached = entity.getExpirationAt() != null && !now.isBefore(entity.getExpirationAt());

        return CreditAwardLifecycleDetailDto.builder()
                .creditAwardReference(entity.getCreditAwardReference())
                .companyId(entity.getCompanyId())
                .referrerUserId(entity.getReferrerUserId())
                .candidateUserId(entity.getCandidateUserId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .qualifyingMilestone(entity.getQualifyingMilestone())
                .accountType(entity.getAccountType())
                .creditQuantity(entity.getCreditQuantity())
                .availableCreditQuantity(entity.getAvailableCreditQuantity())
                .redeemedCreditQuantity(entity.getRedeemedCreditQuantity())
                .expiredCreditQuantity(entity.getExpiredCreditQuantity())
                .lifecycleState(entity.getLifecycleState())
                .approvalStatus(entity.getApprovalStatus())
                .retentionDays(entity.getRetentionDays())
                .retentionStartsAt(entity.getRetentionStartsAt())
                .retentionEndsAt(entity.getRetentionEndsAt())
                .retentionPeriodSatisfied(retentionSatisfied)
                .maturedAt(entity.getMaturedAt())
                .maturationProcessedAt(entity.getMaturationProcessedAt())
                .maturationTxReference(entity.getMaturationTxReference())
                .expirationAt(entity.getExpirationAt())
                .expirationProcessedAt(entity.getExpirationProcessedAt())
                .expirationTxReference(entity.getExpirationTxReference())
                .expirationPeriodReached(expirationReached)
                .fraudInvestigationOpen(Boolean.TRUE.equals(entity.getFraudInvestigationOpen()))
                .fraudConfirmed(Boolean.TRUE.equals(entity.getFraudConfirmed()))
                .lifecycleFailureReason(entity.getLifecycleFailureReason())
                .lifecycleAttemptCount(entity.getLifecycleAttemptCount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    // =========================================================================
    // AUTHORIZATION HELPERS
    // =========================================================================

    private void verifyPlatformAdminAccess(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return; // Internal system worker execution
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
        }
        throw new ReferralAccessDeniedException("Platform administrator privileges required");
    }

    private void verifyCompanyAdminOrPlatformAccess(Long companyId, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return; // Internal system execution
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
            if (companyId != null) {
                Optional<CompanyMember> member = companyMemberRepository
                        .findByCompanyIdAndUserId(companyId, principal.getId());
                if (member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE
                        && (member.get().getRole() == CompanyRole.COMPANY_OWNER
                        || member.get().getRole() == CompanyRole.COMPANY_ADMIN)) {
                    return;
                }
            }
        }
        throw new ReferralAccessDeniedException("User is not authorized for company id=" + companyId);
    }

    private void verifyReadAuthorization(Long companyId, Long referrerUserId, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return;
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
            if (referrerUserId != null && principal.getId().equals(referrerUserId)) {
                return; // User querying own awards
            }
            if (companyId != null) {
                Optional<CompanyMember> member = companyMemberRepository
                        .findByCompanyIdAndUserId(companyId, principal.getId());
                if (member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                    return;
                }
            }
        }
        throw new ReferralAccessDeniedException("Access denied to credit lifecycle history");
    }

    private Long extractActorUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p.getId();
        }
        return 1L; // System
    }

    private String extractActorRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p && p.getRole() != null) {
            return p.getRole().name();
        }
        return "SYSTEM";
    }
}

