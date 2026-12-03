package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Production implementation of the immutable Hirr Credits ledger and balance integrity engine (Module 61).
 *
 * Guarantees:
 * 1. Immutability: Database trigger prevents UPDATE and DELETE on committed ledger transactions.
 * 2. Balance Integrity: Atomically updates wallet positions under pessimistic lock; exact BigDecimal arithmetic.
 * 3. Concurrency Protection: Pessimistic write locking on account positions eliminates race conditions.
 * 4. Idempotency: Enforces unique idempotency keys with payload-mismatch rejection.
 * 5. Full Auditability: Logs all ledger mutations to hirr_credit_domain_audit_logs.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HirrCreditLedgerServiceImpl implements HirrCreditLedgerService {

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HirrCreditLedgerTransactionDto recordTransaction(
            RecordLedgerTransactionRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new ReferralDomainException("RecordLedgerTransactionRequest cannot be null");
        }
        if (request.getTransactionType() == null) {
            throw new ReferralDomainException("Transaction type is required");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("Idempotency key is required for ledger mutations");
        }
        if (request.getCreditQuantity() == null || request.getCreditQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Credit transaction magnitude must be strictly greater than zero");
        }

        BigDecimal quantity = request.getCreditQuantity().setScale(2, RoundingMode.HALF_UP);
        String idempotencyKey = request.getIdempotencyKey().trim();

        // 1. Idempotency check: return existing transaction if identical payload, reject if conflict
        Optional<HirrCreditLedgerTransactionEntity> existingTx = ledgerTransactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existingTx.isPresent()) {
            HirrCreditLedgerTransactionEntity tx = existingTx.get();
            if (tx.getTransactionType() == request.getTransactionType()
                    && tx.getCreditQuantity().compareTo(quantity) == 0) {
                log.info("Idempotent replay for ledger transaction ref={} with idempotencyKey={}", tx.getTransactionReference(), idempotencyKey);
                return toTransactionDto(tx);
            }
            throw new ReferralDomainException("Idempotency key '" + idempotencyKey + "' was previously used with a different transaction payload");
        }

        // 2. Resolve actor
        Long actorUserId = request.getActorUserId() != null ? request.getActorUserId() : extractActorUserId(authentication);
        String actorRole = request.getActorRole() != null ? request.getActorRole() : extractActorRole(authentication);

        // 3. Acquire pessimistic lock on the target wallet
        HirrCreditAccountPositionEntity wallet = acquireLockedWallet(request);

        // Re-check idempotency under wallet lock to handle concurrent requests queued behind lock
        Optional<HirrCreditLedgerTransactionEntity> postLockTx = ledgerTransactionRepository.findByIdempotencyKey(idempotencyKey);
        if (postLockTx.isPresent()) {
            HirrCreditLedgerTransactionEntity tx = postLockTx.get();
            if (tx.getTransactionType() == request.getTransactionType()
                    && tx.getCreditQuantity().compareTo(quantity) == 0) {
                log.info("Idempotent replay after lock acquisition for ledger transaction ref={} with idempotencyKey={}",
                        tx.getTransactionReference(), idempotencyKey);
                HirrCreditLedgerTransactionDto dto = toTransactionDto(tx);
                dto.setWalletReference(wallet.getAccountReference());
                return dto;
            }
            throw new ReferralDomainException("Idempotency key '" + idempotencyKey + "' was previously used with a different transaction payload");
        }

        // 4. Verify access and authorization
        verifyTransactionAuthorization(wallet, request.getTransactionType(), authentication);

        // 5. Wallet status & fraud check
        verifyWalletOperationalState(wallet, request.getTransactionType(), authentication);

        // 6. Calculate balance transitions according to accounting rules and invariants
        BigDecimal pendingBefore = wallet.getPendingCredits();
        BigDecimal availableBefore = wallet.getAvailableCredits();
        BigDecimal reservedBefore = wallet.getReservedCredits();

        BigDecimal pendingAfter = pendingBefore;
        BigDecimal availableAfter = availableBefore;
        BigDecimal reservedAfter = reservedBefore;
        BigDecimal signedCreditDelta;

        CreditRewardLifecycleState lifecycleBefore = request.getTargetLifecycleState() != null
                ? resolveLifecycleBefore(request.getTransactionType(), request.getTargetLifecycleState())
                : null;
        CreditRewardLifecycleState lifecycleAfter = request.getTargetLifecycleState() != null
                ? request.getTargetLifecycleState()
                : CreditRewardLifecycleState.AVAILABLE;

        switch (request.getTransactionType()) {
            case REFERRAL_CREDIT_AWARD, PROMOTIONAL_CREDIT_AWARD -> {
                if (request.getTargetLifecycleState() == CreditRewardLifecycleState.PENDING) {
                    pendingAfter = pendingBefore.add(quantity);
                    signedCreditDelta = quantity;
                } else {
                    availableAfter = availableBefore.add(quantity);
                    signedCreditDelta = quantity;
                }
            }
            case CREDIT_MATURATION -> {
                if (pendingBefore.compareTo(quantity) < 0) {
                    throw new ReferralDomainException("Insufficient pending credits (" + pendingBefore + ") for maturation of " + quantity);
                }
                pendingAfter = pendingBefore.subtract(quantity);
                availableAfter = availableBefore.add(quantity);
                signedCreditDelta = quantity;
            }
            case CREDIT_RESERVATION -> {
                if (availableBefore.compareTo(quantity) < 0) {
                    throw new ReferralDomainException("Insufficient available credits (" + availableBefore + ") for reservation of " + quantity);
                }
                availableAfter = availableBefore.subtract(quantity);
                reservedAfter = reservedBefore.add(quantity);
                signedCreditDelta = quantity.negate();
            }
            case CREDIT_CONSUMPTION -> {
                if (reservedBefore.compareTo(quantity) < 0) {
                    throw new ReferralDomainException("Insufficient reserved credits (" + reservedBefore + ") for consumption of " + quantity);
                }
                reservedAfter = reservedBefore.subtract(quantity);
                wallet.setRedeemedCredits(wallet.getRedeemedCredits().add(quantity));
                signedCreditDelta = quantity.negate();
            }
            case RESERVATION_RELEASE -> {
                if (reservedBefore.compareTo(quantity) < 0) {
                    throw new ReferralDomainException("Insufficient reserved credits (" + reservedBefore + ") to release " + quantity);
                }
                reservedAfter = reservedBefore.subtract(quantity);
                availableAfter = availableBefore.add(quantity);
                signedCreditDelta = quantity;
            }
            case REDEMPTION_REFUND -> {
                availableAfter = availableBefore.add(quantity);
                if (wallet.getRedeemedCredits().compareTo(quantity) >= 0) {
                    wallet.setRedeemedCredits(wallet.getRedeemedCredits().subtract(quantity));
                }
                signedCreditDelta = quantity;
            }
            case REWARD_REVERSAL -> {
                if (request.getTargetLifecycleState() == CreditRewardLifecycleState.PENDING) {
                    if (pendingBefore.compareTo(quantity) < 0) {
                        throw new ReferralDomainException("Insufficient pending credits (" + pendingBefore + ") to reverse " + quantity);
                    }
                    pendingAfter = pendingBefore.subtract(quantity);
                    wallet.setReversedCredits(wallet.getReversedCredits().add(quantity));
                } else {
                    if (availableBefore.compareTo(quantity) >= 0) {
                        availableAfter = availableBefore.subtract(quantity);
                        wallet.setReversedCredits(wallet.getReversedCredits().add(quantity));
                    } else {
                        // Credits already spent: reduce available to 0, record unrecovered deficit
                        BigDecimal unrecovered = quantity.subtract(availableBefore);
                        availableAfter = BigDecimal.ZERO;
                        wallet.setUnrecoveredRedeemedCredits(wallet.getUnrecoveredRedeemedCredits().add(unrecovered));
                        wallet.setRecoveryRestrictionActive(true);
                        wallet.setReversedCredits(wallet.getReversedCredits().add(quantity));
                    }
                }
                signedCreditDelta = quantity.negate();
            }
            case CREDIT_EXPIRATION -> {
                if (availableBefore.compareTo(quantity) < 0) {
                    throw new ReferralDomainException("Insufficient available credits (" + availableBefore + ") for expiration of " + quantity);
                }
                availableAfter = availableBefore.subtract(quantity);
                wallet.setExpiredCredits(wallet.getExpiredCredits().add(quantity));
                signedCreditDelta = quantity.negate();
            }
            case ADMINISTRATIVE_CREDIT_ADJUSTMENT, CORRECTION_TRANSACTION -> {
                boolean isCredit = request.getPolicyReference() == null || !"DEBIT".equalsIgnoreCase(request.getPolicyReference());
                if (isCredit) {
                    availableAfter = availableBefore.add(quantity);
                    signedCreditDelta = quantity;
                } else {
                    if (!Boolean.TRUE.equals(wallet.getAllowNegativeBalance()) && availableBefore.compareTo(quantity) < 0) {
                        throw new ReferralDomainException("Insufficient available credits (" + availableBefore + ") for debit of " + quantity);
                    }
                    availableAfter = availableBefore.subtract(quantity);
                    signedCreditDelta = quantity.negate();
                }
            }
            default -> throw new ReferralDomainException("Unsupported transaction type: " + request.getTransactionType());
        }

        // 7. Enforce balance invariants
        if (availableAfter.compareTo(BigDecimal.ZERO) < 0 && !Boolean.TRUE.equals(wallet.getAllowNegativeBalance())) {
            throw new ReferralDomainException("Balance invariant violated: available credits cannot be negative (" + availableAfter + ")");
        }
        if (reservedAfter.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralDomainException("Balance invariant violated: reserved credits cannot be negative (" + reservedAfter + ")");
        }
        if (pendingAfter.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralDomainException("Balance invariant violated: pending credits cannot be negative (" + pendingAfter + ")");
        }

        // 8. Generate immutable transaction reference
        String txRef = "CTX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        // 9. Update wallet position
        wallet.setPendingCredits(pendingAfter);
        wallet.setAvailableCredits(availableAfter);
        wallet.setReservedCredits(reservedAfter);
        wallet.setLastTransactionReference(txRef);
        wallet.setLastActivityAt(LocalDateTime.now());
        accountPositionRepository.save(wallet);

        // 10. Persist immutable transaction record
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .transactionReference(txRef)
                .accountPositionId(wallet.getId())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .creditAwardId(request.getCreditAwardId())
                .creditAwardReference(request.getCreditAwardReference())
                .referralSubmissionId(request.getReferralSubmissionId())
                .transactionType(request.getTransactionType())
                .sourceType(request.getSourceType() != null ? request.getSourceType() : HirrCreditSourceType.GENERAL_LEDGER_TRANSACTION)
                .rewardUnitType(request.getRewardUnitType() != null ? request.getRewardUnitType() : RewardUnitType.HIRR_CREDITS)
                .creditQuantity(quantity)
                .signedCreditDelta(signedCreditDelta)
                .relatedTransactionReference(request.getRelatedTransactionReference())
                .transactionStatus("COMMITTED")
                .pendingBefore(pendingBefore)
                .pendingAfter(pendingAfter)
                .availableBefore(availableBefore)
                .availableAfter(availableAfter)
                .reservedBefore(reservedBefore)
                .reservedAfter(reservedAfter)
                .lifecycleStateBefore(lifecycleBefore)
                .lifecycleStateAfter(lifecycleAfter)
                .policyReference(request.getPolicyReference())
                .policyVersion(request.getPolicyVersion())
                .monetaryCorrelationRef(request.getMonetaryCorrelationRef())
                .compensatedTransactionId(request.getCompensatedTransactionId())
                .sourceEventReference(request.getSourceEventReference())
                .reason(request.getReason())
                .idempotencyKey(idempotencyKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionEntity savedTx;
        try {
            savedTx = ledgerTransactionRepository.save(tx);
        } catch (DataIntegrityViolationException ex) {
            log.info("Concurrent ledger transaction detected for idempotencyKey={}; querying existing", idempotencyKey);
            HirrCreditLedgerTransactionEntity concurrentTx = ledgerTransactionRepository
                    .findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> ex);
            HirrCreditLedgerTransactionDto dto = toTransactionDto(concurrentTx);
            dto.setWalletReference(wallet.getAccountReference());
            return dto;
        }

        // 11. Record domain audit log
        recordAuditLog(
                wallet.getId(),
                wallet.getCompanyId(),
                actorUserId,
                actorRole,
                "RECORD_LEDGER_TRANSACTION",
                "available=" + availableBefore + ", pending=" + pendingBefore + ", reserved=" + reservedBefore,
                "available=" + availableAfter + ", pending=" + pendingAfter + ", reserved=" + reservedAfter,
                "Recorded " + request.getTransactionType() + " txRef=" + txRef + ", delta=" + signedCreditDelta + ", reason=" + request.getReason(),
                txRef
        );

        log.info("Committed immutable credit transaction ref={} type={} quantity={} walletRef={}",
                txRef, request.getTransactionType(), quantity, wallet.getAccountReference());

        HirrCreditLedgerTransactionDto dto = toTransactionDto(savedTx);
        dto.setWalletReference(wallet.getAccountReference());
        return dto;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HirrCreditLedgerTransactionDto recordAdminAdjustment(
            AdminCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        verifyPlatformAdminAccess(authentication, "Administrative credit adjustments require SUPER_ADMIN or ADMIN authority");

        if (request == null) {
            throw new ReferralDomainException("AdminCreditAdjustmentRequest cannot be null");
        }
        if (request.getCreditDelta() == null || request.getCreditDelta().compareTo(BigDecimal.ZERO) == 0) {
            throw new ReferralDomainException("Credit adjustment delta cannot be zero");
        }

        BigDecimal absQuantity = request.getCreditDelta().abs().setScale(2, RoundingMode.HALF_UP);
        boolean isCredit = request.isIncreaseBalance();

        RecordLedgerTransactionRequest txReq = RecordLedgerTransactionRequest.builder()
                .accountType(request.getAccountType())
                .ownerUserId(request.getOwnerUserId())
                .companyId(request.getCompanyId())
                .transactionType(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT)
                .sourceType(HirrCreditSourceType.ADMINISTRATIVE_ADJUSTMENT)
                .creditQuantity(absQuantity)
                .policyReference(isCredit ? "CREDIT" : "DEBIT")
                .reason(request.getReason())
                .idempotencyKey(request.getIdempotencyKey())
                .actorUserId(extractActorUserId(authentication))
                .actorRole(extractActorRole(authentication))
                .build();

        return recordTransaction(txReq, authentication);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HirrCreditLedgerTransactionDto recordReconciliationCorrection(
            ReconciliationCorrectionRequest request,
            Authentication authentication
    ) {
        verifyPlatformAdminAccess(authentication, "Reconciliation corrections require SUPER_ADMIN or ADMIN authority");

        if (request == null) {
            throw new ReferralDomainException("ReconciliationCorrectionRequest cannot be null");
        }
        if (request.getCreditDelta() == null || request.getCreditDelta().compareTo(BigDecimal.ZERO) == 0) {
            throw new ReferralDomainException("Correction delta cannot be zero");
        }

        BigDecimal absQuantity = request.getCreditDelta().abs().setScale(2, RoundingMode.HALF_UP);

        RecordLedgerTransactionRequest txReq = RecordLedgerTransactionRequest.builder()
                .walletReference(request.getWalletReference())
                .accountType(request.getAccountType())
                .ownerUserId(request.getOwnerUserId())
                .companyId(request.getCompanyId())
                .transactionType(HirrCreditTransactionType.CORRECTION_TRANSACTION)
                .sourceType(HirrCreditSourceType.RECONCILIATION_CORRECTION)
                .creditQuantity(absQuantity)
                .policyReference(request.isCreditAccount() ? "CREDIT" : "DEBIT")
                .relatedTransactionReference(request.getReconciliationRunReference())
                .reason(request.getReason() + (request.getDiscrepancyCategory() != null ? " [" + request.getDiscrepancyCategory() + "]" : ""))
                .idempotencyKey(request.getIdempotencyKey())
                .actorUserId(extractActorUserId(authentication))
                .actorRole(extractActorRole(authentication))
                .build();

        return recordTransaction(txReq, authentication);
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditLedgerTransactionDto getTransactionByReference(
            String transactionReference,
            Authentication authentication
    ) {
        if (transactionReference == null || transactionReference.isBlank()) {
            throw new ReferralDomainException("Transaction reference is required");
        }

        HirrCreditLedgerTransactionEntity tx = ledgerTransactionRepository.findByTransactionReference(transactionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Ledger transaction not found with reference: " + transactionReference));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(tx.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found for transaction: " + transactionReference));

        verifyWalletReadAccess(wallet, authentication);

        return toTransactionDto(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HirrCreditLedgerTransactionDto> getWalletTransactions(
            String walletReference,
            LedgerTransactionFilterRequest filter,
            Pageable pageable,
            Authentication authentication
    ) {
        if (walletReference == null || walletReference.isBlank()) {
            throw new ReferralDomainException("Wallet reference is required");
        }

        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findByAccountReference(walletReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found with reference: " + walletReference));

        verifyWalletReadAccess(wallet, authentication);

        Specification<HirrCreditLedgerTransactionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("accountPositionId"), wallet.getId()));

            if (filter != null) {
                if (filter.getTransactionType() != null) {
                    predicates.add(cb.equal(root.get("transactionType"), filter.getTransactionType()));
                }
                if (filter.getSourceType() != null) {
                    predicates.add(cb.equal(root.get("sourceType"), filter.getSourceType()));
                }
                if (filter.getFromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getFromDate()));
                }
                if (filter.getToDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getToDate()));
                }
                if (filter.getRelatedTransactionReference() != null && !filter.getRelatedTransactionReference().isBlank()) {
                    predicates.add(cb.equal(root.get("relatedTransactionReference"), filter.getRelatedTransactionReference().trim()));
                }
                if (filter.getSourceEventReference() != null && !filter.getSourceEventReference().isBlank()) {
                    predicates.add(cb.equal(root.get("sourceEventReference"), filter.getSourceEventReference().trim()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<HirrCreditLedgerTransactionEntity> page = ledgerTransactionRepository.findAll(spec, pageable);
        return page.map(this::toTransactionDto);
    }

    @Override
    @Transactional(readOnly = true)
    public HirrCreditLedgerSummaryDto getWalletSummary(
            String walletReference,
            Authentication authentication
    ) {
        if (walletReference == null || walletReference.isBlank()) {
            throw new ReferralDomainException("Wallet reference is required");
        }

        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findByAccountReference(walletReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet not found with reference: " + walletReference));

        verifyWalletReadAccess(wallet, authentication);

        long txCount = ledgerTransactionRepository.countByAccountPositionId(wallet.getId());
        BigDecimal totalPosted = wallet.getAvailableCredits().add(wallet.getReservedCredits());
        BigDecimal totalActive = totalPosted.add(wallet.getPendingCredits());

        return HirrCreditLedgerSummaryDto.builder()
                .walletReference(wallet.getAccountReference())
                .accountPositionId(wallet.getId())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .walletStatus(wallet.getWalletStatus())
                .availableCredits(wallet.getAvailableCredits())
                .pendingCredits(wallet.getPendingCredits())
                .reservedCredits(wallet.getReservedCredits())
                .redeemedCredits(wallet.getRedeemedCredits())
                .expiredCredits(wallet.getExpiredCredits())
                .reversedCredits(wallet.getReversedCredits())
                .unrecoveredRedeemedCredits(wallet.getUnrecoveredRedeemedCredits())
                .totalPostedBalance(totalPosted)
                .totalActiveBalance(totalActive)
                .totalTransactionsCount(txCount)
                .lastTransactionReference(wallet.getLastTransactionReference())
                .lastActivityAt(wallet.getLastActivityAt())
                .build();
    }

    // =========================================================================
    // Internal Helper Methods
    // =========================================================================

    private HirrCreditAccountPositionEntity acquireLockedWallet(RecordLedgerTransactionRequest request) {
        if (request.getAccountPositionId() != null) {
            return accountPositionRepository.findWithLockById(request.getAccountPositionId())
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet not found with id: " + request.getAccountPositionId()));
        }
        if (request.getWalletReference() != null && !request.getWalletReference().isBlank()) {
            return accountPositionRepository.findWithLockByAccountReference(request.getWalletReference().trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet not found with reference: " + request.getWalletReference()));
        }
        if (request.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT && request.getOwnerUserId() != null) {
            return accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(request.getAccountType(), request.getOwnerUserId())
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet not found for userId: " + request.getOwnerUserId()));
        }
        if (request.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && request.getCompanyId() != null) {
            return accountPositionRepository.findWithLockByAccountTypeAndCompanyId(request.getAccountType(), request.getCompanyId())
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet not found for companyId: " + request.getCompanyId()));
        }
        throw new ReferralDomainException("Unable to resolve target wallet from request parameters");
    }

    private void verifyTransactionAuthorization(
            HirrCreditAccountPositionEntity wallet,
            HirrCreditTransactionType txType,
            Authentication authentication
    ) {
        if (txType.isRequiresAdminAuthorization()) {
            verifyPlatformAdminAccess(authentication, "Transaction type " + txType + " requires SUPER_ADMIN or ADMIN authority");
            return;
        }

        if (authentication == null) {
            return; // System-internal invocation without security context
        }

        if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return;
        }

        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return; // Platform admin can operate
        }

        if (wallet.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(wallet.getOwnerUserId())) {
                throw new ReferralAccessDeniedException("Access denied: cannot operate on another user's credit wallet");
            }
        } else if (wallet.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(wallet.getCompanyId(), principal.getId())
                    .orElseThrow(() -> new ReferralAccessDeniedException("Access denied: user does not belong to companyId " + wallet.getCompanyId()));
            if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new ReferralAccessDeniedException("Access denied: company membership is not active");
            }
        } else if (wallet.getAccountType() == HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE) {
            throw new ReferralAccessDeniedException("Platform promotional wallet operations require administrative authority");
        }
    }

    private void verifyWalletOperationalState(
            HirrCreditAccountPositionEntity wallet,
            HirrCreditTransactionType txType,
            Authentication authentication
    ) {
        if (wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            boolean isAdmin = isPlatformAdmin(authentication);
            boolean isCompensationOrReversal = txType == HirrCreditTransactionType.REWARD_REVERSAL
                    || txType == HirrCreditTransactionType.CORRECTION_TRANSACTION
                    || txType == HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT;

            if (!(isAdmin && isCompensationOrReversal)) {
                throw new ReferralDomainException("Wallet " + wallet.getAccountReference() + " is currently "
                        + wallet.getWalletStatus() + " and cannot accept mutations");
            }
        }

        if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) && !isPlatformAdmin(authentication)) {
            throw new ReferralDomainException("Wallet " + wallet.getAccountReference() + " is frozen for fraud investigation");
        }
    }

    private void verifyWalletReadAccess(HirrCreditAccountPositionEntity wallet, Authentication authentication) {
        if (authentication == null) {
            return; // Internal system call
        }
        if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required to access wallet transactions");
        }
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        if (wallet.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(wallet.getOwnerUserId())) {
                throw new ReferralAccessDeniedException("Access denied: cannot access another user's credit transactions");
            }
        } else if (wallet.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(wallet.getCompanyId(), principal.getId())
                    .orElseThrow(() -> new ReferralAccessDeniedException("Access denied: user does not belong to companyId " + wallet.getCompanyId()));
            if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new ReferralAccessDeniedException("Access denied: company membership is not active");
            }
        } else if (wallet.getAccountType() == HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE) {
            throw new ReferralAccessDeniedException("Access denied: platform promotional wallet history requires administrative authority");
        }
    }

    private void verifyPlatformAdminAccess(Authentication authentication, String message) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        if (principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.SYSTEM_ADMIN && principal.getRole() != Role.ADMIN) {
            throw new ReferralAccessDeniedException(message);
        }
    }

    private boolean isPlatformAdmin(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        }
        return false;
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

    private CreditRewardLifecycleState resolveLifecycleBefore(HirrCreditTransactionType txType, CreditRewardLifecycleState targetState) {
        return switch (txType) {
            case CREDIT_MATURATION -> CreditRewardLifecycleState.PENDING;
            case REWARD_REVERSAL -> targetState == CreditRewardLifecycleState.PENDING
                    ? CreditRewardLifecycleState.PENDING
                    : CreditRewardLifecycleState.AVAILABLE;
            case CREDIT_EXPIRATION -> CreditRewardLifecycleState.AVAILABLE;
            default -> null;
        };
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
                    .entityType("HIRR_CREDIT_LEDGER_TRANSACTION")
                    .entityId(entityId)
                    .companyId(companyId)
                    .actorUserId(actorUserId)
                    .actorRole(actorRole != null ? actorRole : "SYSTEM")
                    .action(action)
                    .previousState(previousState)
                    .newState(newState)
                    .reason(reason)
                    .correlationId(correlationId)
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception e) {
            log.error("Failed to write credit domain audit log for entityId={}: {}", entityId, e.getMessage());
        }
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
                .signedCreditDelta(entity.getSignedCreditDelta())
                .relatedTransactionReference(entity.getRelatedTransactionReference())
                .transactionStatus(entity.getTransactionStatus())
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
                .sourceEventReference(entity.getSourceEventReference())
                .reason(entity.getReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .actorUserId(entity.getActorUserId())
                .actorRole(entity.getActorRole())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

