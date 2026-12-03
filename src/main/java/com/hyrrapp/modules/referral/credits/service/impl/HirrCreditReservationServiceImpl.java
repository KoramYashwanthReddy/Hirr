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
import com.hyrrapp.modules.referral.credits.event.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditReservationServiceImpl implements HirrCreditReservationService {

    private final HirrCreditReservationRepository reservationRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerService ledgerService;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Override
    @Transactional
    public CreditReservationDto createReservation(
            CreateCreditReservationRequest request,
            Authentication authentication
    ) {
        validateReservationRequest(request);
        BigDecimal requestedAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        String idemKeyTrimmed = request.getIdempotencyKey().trim();

        // 1. Idempotency check: if reservation already exists with this key
        Optional<HirrCreditReservationEntity> existing = reservationRepository
                .findByIdempotencyKey(idemKeyTrimmed);
        if (existing.isPresent()) {
            HirrCreditReservationEntity res = existing.get();
            validateReservationIdempotencyMatch(res, request, requestedAmount);
            if (res.getAccountPositionId() != null) {
                accountPositionRepository.findById(res.getAccountPositionId())
                        .ifPresent(w -> verifyWalletAccess(w, authentication));
            }
            log.info("Idempotent replay for reservation ref={} idempotencyKey={}",
                    res.getReservationReference(), request.getIdempotencyKey());
            return toReservationDto(res, true, null);
        }

        // 2. Resolve and lock wallet account position
        HirrCreditAccountPositionEntity wallet = resolveAndLockWallet(
                request.getAccountPositionId(), request.getWalletReference()
        );

        // Re-check idempotency under wallet lock to handle concurrent requests queued behind lock
        Optional<HirrCreditReservationEntity> postLockExisting = reservationRepository
                .findByIdempotencyKey(idemKeyTrimmed);
        if (postLockExisting.isPresent()) {
            HirrCreditReservationEntity res = postLockExisting.get();
            validateReservationIdempotencyMatch(res, request, requestedAmount);
            verifyWalletAccess(wallet, authentication);
            log.info("Idempotent replay after lock acquisition for reservation ref={} idempotencyKey={}",
                    res.getReservationReference(), request.getIdempotencyKey());
            return toReservationDto(res, true, null);
        }

        // 3. Security authorization check
        verifyWalletAccess(wallet, authentication);

        // 4. Validate wallet status
        if (wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("Cannot reserve credits on wallet in status " + wallet.getWalletStatus());
        }
        if (Boolean.TRUE.equals(wallet.getFrozenForFraud())) {
            throw new ReferralDomainException("Cannot reserve credits on wallet frozen for fraud review");
        }

        LocalDateTime now = LocalDateTime.now();

        // 5. Prevent duplicate active reservation for the same business operation reference
        if (request.getBusinessOperationReference() != null && !request.getBusinessOperationReference().isBlank()) {
            Optional<HirrCreditReservationEntity> activeOpRes = reservationRepository
                    .findFirstByAccountPositionIdAndBusinessOperationTypeAndBusinessOperationReferenceAndReservationStateOrderByCreatedAtDesc(
                            wallet.getId(),
                            request.getBusinessOperationType().trim(),
                            request.getBusinessOperationReference().trim(),
                            CreditReservationState.RESERVED
                    );
            if (activeOpRes.isPresent()) {
                HirrCreditReservationEntity active = activeOpRes.get();
                if (active.getExpiresAt() == null || !now.isAfter(active.getExpiresAt())) {
                    throw new ReferralDomainException("Duplicate active reservation (" + active.getReservationReference()
                            + ") already exists for businessOperationType=" + request.getBusinessOperationType()
                            + " and businessOperationReference=" + request.getBusinessOperationReference());
                }
            }
        }

        // 6. Module 63 expiration check & available balance check
        BigDecimal expiredUnsweptCredits = calculateExpiredUnsweptAwardCredits(wallet.getId(), now);
        BigDecimal effectiveAvailableCredits = wallet.getAvailableCredits()
                .subtract(expiredUnsweptCredits)
                .max(BigDecimal.ZERO);

        if (effectiveAvailableCredits.compareTo(requestedAmount) < 0) {
            throw new ReferralDomainException("Insufficient available credits (" + effectiveAvailableCredits
                    + ") for reservation of " + requestedAmount);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        // 7. Record CREDIT_RESERVATION ledger transaction
        String idemKey = "TX:RES:" + idemKeyTrimmed;
        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .transactionType(HirrCreditTransactionType.CREDIT_RESERVATION)
                .sourceType(HirrCreditSourceType.GENERAL_LEDGER_TRANSACTION)
                .creditQuantity(requestedAmount)
                .reason(request.getReservationNotes() != null ? request.getReservationNotes()
                        : "Credit reservation for " + request.getBusinessOperationType())
                .idempotencyKey(idemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx = ledgerService.recordTransaction(ledgerReq, authentication);

        // 8. Calculate expiration timestamp (never silently extending underlying allocation validity)
        LocalDateTime expiresAt = request.getExplicitExpirationTimestamp();
        if (expiresAt == null) {
            int ttl = request.getTtlMinutes() != null && request.getTtlMinutes() > 0
                    ? request.getTtlMinutes() : 15; // default 15 minutes hold
            expiresAt = now.plusMinutes(ttl);
        }
        LocalDateTime allocationExpiryBound = findEarliestActiveAwardExpiry(wallet.getId(), now);
        if (allocationExpiryBound != null && expiresAt.isAfter(allocationExpiryBound)) {
            expiresAt = allocationExpiryBound;
        }

        // 9. Persist reservation entity
        String resRef = "CRES-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        HirrCreditReservationEntity reservation = HirrCreditReservationEntity.builder()
                .reservationReference(resRef)
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .reservedCreditAmount(requestedAmount)
                .consumedCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .releasedCreditAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .reservationState(CreditReservationState.RESERVED)
                .featureType(request.getFeatureType())
                .businessOperationType(request.getBusinessOperationType().trim())
                .businessOperationReference(request.getBusinessOperationReference() != null
                        ? request.getBusinessOperationReference().trim() : null)
                .reservationNotes(request.getReservationNotes())
                .expiresAt(expiresAt)
                .reservationTxReference(ledgerTx.getTransactionReference())
                .pricingDecisionReference(request.getPricingDecisionReference())
                .pricingPolicyCode(request.getPricingPolicyCode())
                .pricingPolicyVersion(request.getPricingPolicyVersion())
                .idempotencyKey(idemKeyTrimmed)
                .correlationId(request.getCorrelationId())
                .createdByUserId(actorUserId)
                .updatedByUserId(actorUserId)
                .build();

        HirrCreditReservationEntity saved;
        try {
            saved = reservationRepository.save(reservation);
        } catch (DataIntegrityViolationException ex) {
            log.info("Concurrent reservation creation detected for idempotencyKey={}; querying existing", idemKeyTrimmed);
            return reservationRepository.findByIdempotencyKey(idemKeyTrimmed)
                    .map(existingRes -> toReservationDto(existingRes, true, null))
                    .orElseThrow(() -> ex);
        }

        // 10. Record Domain Audit Log
        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                "CREATE_RESERVATION",
                null,
                CreditReservationState.RESERVED.name(),
                "Reserved " + requestedAmount + " credits for " + request.getBusinessOperationType(),
                resRef
        );

        // 11. Publish Domain Event
        eventPublisher.publishEvent(CreditReservedEvent.builder()
                .reservationReference(saved.getReservationReference())
                .walletReference(wallet.getAccountReference())
                .ownerUserId(saved.getOwnerUserId())
                .companyId(saved.getCompanyId())
                .amount(requestedAmount)
                .featureType(saved.getFeatureType())
                .businessOperationType(saved.getBusinessOperationType())
                .businessOperationReference(saved.getBusinessOperationReference())
                .ledgerTransactionReference(ledgerTx.getTransactionReference())
                .expiresAt(expiresAt)
                .reservedAt(now)
                .build());

        return toReservationDto(saved, false, ledgerTx);
    }

    @Override
    @Transactional
    public CreditConsumptionResultDto consumeReservation(
            ConsumeCreditReservationRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getReservationReference() == null || request.getReservationReference().isBlank()) {
            throw new ReferralDomainException("reservationReference is required for credit consumption");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit consumption");
        }

        String consIdemKey = "TX:CONS:" + request.getIdempotencyKey().trim();

        HirrCreditReservationEntity reservation = reservationRepository
                .findWithLockByReservationReference(request.getReservationReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reservation not found: " + request.getReservationReference()));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findWithLockById(reservation.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found for reservation"));

        verifyWalletAccess(wallet, authentication);

        // Validate business operation reference if reservation was bound to a specific operation reference
        if (reservation.getBusinessOperationReference() != null
                && !reservation.getBusinessOperationReference().isBlank()
                && request.getBusinessOperationReference() != null
                && !request.getBusinessOperationReference().isBlank()
                && !reservation.getBusinessOperationReference().equals(request.getBusinessOperationReference().trim())) {
            throw new ReferralDomainException("Cannot consume reservation " + reservation.getReservationReference()
                    + " for unrelated businessOperationReference '" + request.getBusinessOperationReference()
                    + "' (expected '" + reservation.getBusinessOperationReference() + "')");
        }

        // Check if idempotency key was already used in ledger
        Optional<HirrCreditLedgerTransactionEntity> existingConsTx = ledgerTransactionRepository.findByIdempotencyKey(consIdemKey);
        if (existingConsTx.isPresent()) {
            HirrCreditLedgerTransactionEntity tx = existingConsTx.get();
            if (reservation.getConsumptionTxReference() != null
                    && !reservation.getConsumptionTxReference().equals(tx.getTransactionReference())) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used for a different consumption transaction");
            }
            if (request.getConsumptionAmount() != null
                    && tx.getCreditQuantity().compareTo(request.getConsumptionAmount().setScale(2, RoundingMode.HALF_UP)) != 0) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used with a different consumption amount");
            }
        }

        // 1. Idempotency / duplicate check when already CONSUMED
        if (reservation.getReservationState() == CreditReservationState.CONSUMED) {
            if (request.getConsumptionAmount() != null
                    && reservation.getConsumedCreditAmount() != null
                    && request.getConsumptionAmount().setScale(2, RoundingMode.HALF_UP)
                    .compareTo(reservation.getConsumedCreditAmount()) != 0) {
                throw new ReferralDomainException("Reservation " + reservation.getReservationReference()
                        + " was already consumed with amount " + reservation.getConsumedCreditAmount());
            }
            if (existingConsTx.isEmpty() && reservation.getConsumptionTxReference() != null) {
                // Check if the committed consumption tx had a different idempotency key
                Optional<HirrCreditLedgerTransactionEntity> committedConsTx = ledgerTransactionRepository
                        .findByTransactionReference(reservation.getConsumptionTxReference());
                if (committedConsTx.isPresent()
                        && committedConsTx.get().getIdempotencyKey() != null
                        && !committedConsTx.get().getIdempotencyKey().equals(consIdemKey)) {
                    throw new ReferralDomainException("Reservation " + reservation.getReservationReference()
                            + " has already been consumed");
                }
            }
            log.info("Idempotent replay for consumed reservation ref={}", reservation.getReservationReference());
            return CreditConsumptionResultDto.builder()
                    .reservationReference(reservation.getReservationReference())
                    .walletReference(reservation.getWalletReference())
                    .ownerUserId(reservation.getOwnerUserId())
                    .companyId(reservation.getCompanyId())
                    .consumedCreditAmount(reservation.getConsumedCreditAmount())
                    .releasedRemainingAmount(reservation.getReleasedCreditAmount())
                    .walletAvailableCreditsAfter(wallet.getAvailableCredits())
                    .walletReservedCreditsAfter(wallet.getReservedCredits())
                    .walletRedeemedCreditsAfter(wallet.getRedeemedCredits())
                    .reservationState(reservation.getReservationState())
                    .featureType(reservation.getFeatureType())
                    .businessOperationReference(reservation.getBusinessOperationReference())
                    .consumptionLedgerTxReference(reservation.getConsumptionTxReference())
                    .releaseLedgerTxReference(reservation.getReleaseTxReference())
                    .idempotentReplay(true)
                    .consumedAt(reservation.getConsumedAt())
                    .build();
        }

        // 2. Validate consumable state
        if (reservation.getReservationState() != CreditReservationState.RESERVED) {
            throw new ReferralDomainException("Cannot consume reservation in state " + reservation.getReservationState()
                    + "; reservation must be in RESERVED state");
        }

        // 3. Check expiration
        LocalDateTime now = LocalDateTime.now();
        if (reservation.getExpiresAt() != null && now.isAfter(reservation.getExpiresAt())) {
            throw new ReferralDomainException("Credit reservation has expired at " + reservation.getExpiresAt()
                    + " and cannot be consumed");
        }

        // 4. Calculate consumption amount
        BigDecimal remainingReserved = reservation.getRemainingReservedAmount();
        BigDecimal consumeAmount = request.getConsumptionAmount() != null
                ? request.getConsumptionAmount().setScale(2, RoundingMode.HALF_UP)
                : remainingReserved;

        if (consumeAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Consumption amount must be strictly greater than zero");
        }
        if (consumeAmount.compareTo(remainingReserved) > 0) {
            throw new ReferralDomainException("Requested consumption amount (" + consumeAmount
                    + ") exceeds remaining reserved credits (" + remainingReserved + ")");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        // 5. Post CREDIT_CONSUMPTION ledger transaction
        RecordLedgerTransactionRequest consLedgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .sourceType(HirrCreditSourceType.GENERAL_LEDGER_TRANSACTION)
                .creditQuantity(consumeAmount)
                .relatedTransactionReference(reservation.getReservationTxReference())
                .reason(request.getConsumptionNotes() != null ? request.getConsumptionNotes()
                        : "Credit consumption for " + reservation.getBusinessOperationType())
                .idempotencyKey(consIdemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto consTx = ledgerService.recordTransaction(consLedgerReq, authentication);

        // 6. Handle release of any remaining unconsumed credits
        BigDecimal releasedRemaining = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String releaseTxRef = null;
        HirrCreditLedgerTransactionDto relTx = null;
        BigDecimal unconsumedLeft = remainingReserved.subtract(consumeAmount);

        if (Boolean.TRUE.equals(request.getReleaseRemainingUnconsumed()) && unconsumedLeft.compareTo(BigDecimal.ZERO) > 0) {
            String relIdemKey = "TX:REL-REST:" + request.getIdempotencyKey().trim();
            RecordLedgerTransactionRequest relLedgerReq = RecordLedgerTransactionRequest.builder()
                    .accountPositionId(wallet.getId())
                    .walletReference(wallet.getAccountReference())
                    .accountType(wallet.getAccountType())
                    .ownerUserId(wallet.getOwnerUserId())
                    .companyId(wallet.getCompanyId())
                    .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                    .sourceType(HirrCreditSourceType.GENERAL_LEDGER_TRANSACTION)
                    .creditQuantity(unconsumedLeft)
                    .relatedTransactionReference(reservation.getReservationTxReference())
                    .reason("Auto-release of unconsumed reservation balance upon partial consumption")
                    .idempotencyKey(relIdemKey)
                    .actorUserId(actorUserId)
                    .actorRole(actorRole)
                    .build();

            relTx = ledgerService.recordTransaction(relLedgerReq, authentication);
            releasedRemaining = unconsumedLeft;
            releaseTxRef = relTx.getTransactionReference();
        }

        // 7. Update reservation entity
        reservation.setConsumedCreditAmount(reservation.getConsumedCreditAmount().add(consumeAmount));
        if (releasedRemaining.compareTo(BigDecimal.ZERO) > 0) {
            reservation.setReleasedCreditAmount(reservation.getReleasedCreditAmount().add(releasedRemaining));
            reservation.setReleasedAt(now);
            reservation.setReleaseTxReference(releaseTxRef);
        }
        reservation.setReservationState(CreditReservationState.CONSUMED);
        reservation.setConsumedAt(now);
        reservation.setConsumptionTxReference(consTx.getTransactionReference());
        if (request.getBusinessOperationReference() != null && !request.getBusinessOperationReference().isBlank()) {
            reservation.setBusinessOperationReference(request.getBusinessOperationReference().trim());
        }
        reservation.setUpdatedByUserId(actorUserId);

        HirrCreditReservationEntity saved = reservationRepository.save(reservation);

        // 8. Record Domain Audit Log
        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                "CONSUME_RESERVATION",
                CreditReservationState.RESERVED.name(),
                CreditReservationState.CONSUMED.name(),
                "Consumed " + consumeAmount + " credits with txRef=" + consTx.getTransactionReference()
                        + (releasedRemaining.compareTo(BigDecimal.ZERO) > 0 ? " (released " + releasedRemaining + ")" : ""),
                saved.getReservationReference()
        );

        // 9. Publish Domain Event
        eventPublisher.publishEvent(CreditConsumedEvent.builder()
                .reservationReference(saved.getReservationReference())
                .walletReference(wallet.getAccountReference())
                .ownerUserId(saved.getOwnerUserId())
                .companyId(saved.getCompanyId())
                .amountConsumed(consumeAmount)
                .amountReleased(releasedRemaining)
                .featureType(saved.getFeatureType())
                .businessOperationReference(saved.getBusinessOperationReference())
                .ledgerTransactionReference(consTx.getTransactionReference())
                .consumedAt(now)
                .build());

        BigDecimal availableAfter = relTx != null ? relTx.getAvailableAfter() : consTx.getAvailableAfter();
        BigDecimal reservedAfter = relTx != null ? relTx.getReservedAfter() : consTx.getReservedAfter();

        return CreditConsumptionResultDto.builder()
                .reservationReference(saved.getReservationReference())
                .walletReference(wallet.getAccountReference())
                .ownerUserId(saved.getOwnerUserId())
                .companyId(saved.getCompanyId())
                .consumedCreditAmount(consumeAmount)
                .releasedRemainingAmount(releasedRemaining)
                .walletAvailableCreditsAfter(availableAfter)
                .walletReservedCreditsAfter(reservedAfter)
                .walletRedeemedCreditsAfter(wallet.getRedeemedCredits())
                .reservationState(saved.getReservationState())
                .featureType(saved.getFeatureType())
                .businessOperationReference(saved.getBusinessOperationReference())
                .consumptionLedgerTxReference(consTx.getTransactionReference())
                .releaseLedgerTxReference(releaseTxRef)
                .idempotentReplay(false)
                .consumedAt(now)
                .build();
    }

    @Override
    @Transactional
    public CreditConsumptionResultDto directConsume(
            DirectCreditConsumptionRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Valid positive amount is required for direct consumption");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for direct consumption");
        }

        String idemKey = request.getIdempotencyKey().trim();
        BigDecimal requestedAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        // 1. Check if reservation for this direct consumption was already created
        Optional<HirrCreditReservationEntity> existing = reservationRepository.findByIdempotencyKey(idemKey);
        if (existing.isPresent()) {
            HirrCreditReservationEntity res = existing.get();
            if (res.getReservedCreditAmount() != null && res.getReservedCreditAmount().compareTo(requestedAmount) != 0) {
                throw new ReferralDomainException("Idempotency key '" + idemKey
                        + "' was previously used with a different direct consumption amount");
            }
            if (request.getBusinessOperationType() != null
                    && res.getBusinessOperationType() != null
                    && !res.getBusinessOperationType().equals(request.getBusinessOperationType().trim())) {
                throw new ReferralDomainException("Idempotency key '" + idemKey
                        + "' was previously used for a different businessOperationType");
            }
            if (res.getReservationState() == CreditReservationState.CONSUMED) {
                HirrCreditAccountPositionEntity wallet = accountPositionRepository
                        .findById(res.getAccountPositionId()).orElse(null);
                if (wallet != null) {
                    verifyWalletAccess(wallet, authentication);
                }
                log.info("Idempotent replay for direct consumption ref={}", res.getReservationReference());
                return CreditConsumptionResultDto.builder()
                        .reservationReference(res.getReservationReference())
                        .walletReference(res.getWalletReference())
                        .ownerUserId(res.getOwnerUserId())
                        .companyId(res.getCompanyId())
                        .consumedCreditAmount(res.getConsumedCreditAmount())
                        .releasedRemainingAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .walletAvailableCreditsAfter(wallet != null ? wallet.getAvailableCredits() : null)
                        .walletReservedCreditsAfter(wallet != null ? wallet.getReservedCredits() : null)
                        .walletRedeemedCreditsAfter(wallet != null ? wallet.getRedeemedCredits() : null)
                        .reservationState(res.getReservationState())
                        .featureType(res.getFeatureType())
                        .businessOperationReference(res.getBusinessOperationReference())
                        .consumptionLedgerTxReference(res.getConsumptionTxReference())
                        .idempotentReplay(true)
                        .consumedAt(res.getConsumedAt())
                        .build();
            }
        }

        // 2. Reserve amount
        CreateCreditReservationRequest resReq = CreateCreditReservationRequest.builder()
                .accountPositionId(request.getAccountPositionId())
                .walletReference(request.getWalletReference())
                .amount(requestedAmount)
                .featureType(request.getFeatureType())
                .businessOperationType(request.getBusinessOperationType())
                .businessOperationReference(request.getBusinessOperationReference())
                .reservationNotes(request.getReason() != null ? request.getReason() : "Direct credit consumption")
                .ttlMinutes(5)
                .idempotencyKey(idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        CreditReservationDto resDto = createReservation(resReq, authentication);

        // 3. Immediately consume the reserved amount
        ConsumeCreditReservationRequest consReq = ConsumeCreditReservationRequest.builder()
                .reservationReference(resDto.getReservationReference())
                .consumptionAmount(requestedAmount)
                .businessOperationReference(request.getBusinessOperationReference())
                .consumptionNotes(request.getReason())
                .releaseRemainingUnconsumed(true)
                .idempotencyKey("CONS:" + idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        return consumeReservation(consReq, authentication);
    }

    @Override
    @Transactional
    public CreditReservationReleaseResultDto releaseReservation(
            ReleaseCreditReservationRequest request,
            Authentication authentication
    ) {
        return releaseOrExpireReservation(request, authentication, false);
    }

    private CreditReservationReleaseResultDto releaseOrExpireReservation(
            ReleaseCreditReservationRequest request,
            Authentication authentication,
            boolean markAsExpired
    ) {
        if (request == null || request.getReservationReference() == null || request.getReservationReference().isBlank()) {
            throw new ReferralDomainException("reservationReference is required for reservation release");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for reservation release");
        }

        String relIdemKey = "TX:REL:" + request.getIdempotencyKey().trim();

        HirrCreditReservationEntity reservation = reservationRepository
                .findWithLockByReservationReference(request.getReservationReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reservation not found: " + request.getReservationReference()));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findWithLockById(reservation.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found for reservation"));

        verifyWalletAccess(wallet, authentication);

        Optional<HirrCreditLedgerTransactionEntity> existingRelTx = ledgerTransactionRepository.findByIdempotencyKey(relIdemKey);
        if (existingRelTx.isPresent()) {
            HirrCreditLedgerTransactionEntity tx = existingRelTx.get();
            if (reservation.getReleaseTxReference() != null
                    && !reservation.getReleaseTxReference().equals(tx.getTransactionReference())) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used for a different release transaction");
            }
            if (request.getReleaseAmount() != null
                    && tx.getCreditQuantity().compareTo(request.getReleaseAmount().setScale(2, RoundingMode.HALF_UP)) != 0) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used with a different release amount");
            }
        }

        // 1. Idempotency / duplicate check: if already fully RELEASED
        if (reservation.getReservationState() == CreditReservationState.RELEASED) {
            if (existingRelTx.isEmpty() && reservation.getReleaseTxReference() != null) {
                Optional<HirrCreditLedgerTransactionEntity> committedRelTx = ledgerTransactionRepository
                        .findByTransactionReference(reservation.getReleaseTxReference());
                if (committedRelTx.isPresent()
                        && committedRelTx.get().getIdempotencyKey() != null
                        && !committedRelTx.get().getIdempotencyKey().equals(relIdemKey)) {
                    throw new ReferralDomainException("Reservation " + reservation.getReservationReference()
                            + " has already been released");
                }
            }
            log.info("Idempotent replay for already released reservation ref={}", reservation.getReservationReference());
            return CreditReservationReleaseResultDto.builder()
                    .reservationReference(reservation.getReservationReference())
                    .walletReference(reservation.getWalletReference())
                    .ownerUserId(reservation.getOwnerUserId())
                    .companyId(reservation.getCompanyId())
                    .releasedAmount(reservation.getReleasedCreditAmount())
                    .remainingReservedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .walletAvailableCreditsAfter(wallet.getAvailableCredits())
                    .walletReservedCreditsAfter(wallet.getReservedCredits())
                    .reservationState(reservation.getReservationState())
                    .releaseLedgerTxReference(reservation.getReleaseTxReference())
                    .releaseReason(reservation.getReservationNotes())
                    .idempotentReplay(true)
                    .releasedAt(reservation.getReleasedAt())
                    .build();
        }

        // 2. Validate state
        if (reservation.getReservationState() == CreditReservationState.EXPIRED) {
            if (markAsExpired && existingRelTx.isPresent()) {
                return CreditReservationReleaseResultDto.builder()
                        .reservationReference(reservation.getReservationReference())
                        .walletReference(reservation.getWalletReference())
                        .ownerUserId(reservation.getOwnerUserId())
                        .companyId(reservation.getCompanyId())
                        .releasedAmount(reservation.getReleasedCreditAmount())
                        .remainingReservedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .walletAvailableCreditsAfter(wallet.getAvailableCredits())
                        .walletReservedCreditsAfter(wallet.getReservedCredits())
                        .reservationState(reservation.getReservationState())
                        .releaseLedgerTxReference(reservation.getReleaseTxReference())
                        .releaseReason(request.getReleaseReason())
                        .idempotentReplay(true)
                        .releasedAt(reservation.getReleasedAt())
                        .build();
            }
            throw new ReferralDomainException("Reservation is already expired");
        }

        if (reservation.getReservationState() == CreditReservationState.CONSUMED
                && reservation.getRemainingReservedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Cannot release reservation " + reservation.getReservationReference()
                    + " because it has already been consumed");
        }

        BigDecimal remainingReserved = reservation.getRemainingReservedAmount();
        if (remainingReserved.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Reservation has no remaining reserved credits to release");
        }

        BigDecimal releaseAmount = request.getReleaseAmount() != null
                ? request.getReleaseAmount().setScale(2, RoundingMode.HALF_UP)
                : remainingReserved;

        if (releaseAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Release amount must be strictly greater than zero");
        }
        if (releaseAmount.compareTo(remainingReserved) > 0) {
            throw new ReferralDomainException("Requested release amount (" + releaseAmount
                    + ") exceeds remaining reserved credits (" + remainingReserved + ")");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        LocalDateTime now = LocalDateTime.now();

        // 3. Post RESERVATION_RELEASE ledger transaction
        RecordLedgerTransactionRequest relLedgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(wallet.getAccountType())
                .ownerUserId(wallet.getOwnerUserId())
                .companyId(wallet.getCompanyId())
                .transactionType(HirrCreditTransactionType.RESERVATION_RELEASE)
                .sourceType(HirrCreditSourceType.GENERAL_LEDGER_TRANSACTION)
                .creditQuantity(releaseAmount)
                .relatedTransactionReference(reservation.getReservationTxReference())
                .reason(request.getReleaseReason() != null ? request.getReleaseReason() : "Reservation released")
                .idempotencyKey(relIdemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto relTx = ledgerService.recordTransaction(relLedgerReq, authentication);
        BigDecimal availableAfter = relTx.getAvailableAfter();
        BigDecimal reservedAfter = relTx.getReservedAfter();

        // 4. Module 63 integration: ensure released credits are not returned to spendable balance if their underlying allocation has expired
        BigDecimal expiredOnRelease = expireUnderlyingAllocationsIfPastExpiry(
                wallet, releaseAmount, reservation.getReservationReference(), now, actorUserId, actorRole, authentication
        );
        if (expiredOnRelease.compareTo(BigDecimal.ZERO) > 0 && availableAfter != null) {
            availableAfter = availableAfter.subtract(expiredOnRelease).max(BigDecimal.ZERO);
        }

        // 5. Update reservation entity
        BigDecimal newReleased = reservation.getReleasedCreditAmount().add(releaseAmount);
        reservation.setReleasedCreditAmount(newReleased);
        if (markAsExpired) {
            reservation.setReservationState(CreditReservationState.EXPIRED);
        } else if (reservation.getRemainingReservedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            reservation.setReservationState(CreditReservationState.RELEASED);
        }
        reservation.setReleasedAt(now);
        reservation.setReleaseTxReference(relTx.getTransactionReference());
        reservation.setUpdatedByUserId(actorUserId);

        HirrCreditReservationEntity saved = reservationRepository.save(reservation);

        // 6. Record Domain Audit Log
        recordAuditLog(
                saved.getId(),
                saved.getCompanyId(),
                actorUserId,
                actorRole,
                markAsExpired ? "EXPIRE_RESERVATION" : "RELEASE_RESERVATION",
                CreditReservationState.RESERVED.name(),
                saved.getReservationState().name(),
                (markAsExpired ? "Expired and released " : "Released ") + releaseAmount
                        + " credits with txRef=" + relTx.getTransactionReference(),
                saved.getReservationReference()
        );

        // 7. Publish Domain Event
        eventPublisher.publishEvent(CreditReservationReleasedEvent.builder()
                .reservationReference(saved.getReservationReference())
                .walletReference(wallet.getAccountReference())
                .ownerUserId(saved.getOwnerUserId())
                .companyId(saved.getCompanyId())
                .releasedAmount(releaseAmount)
                .releaseReason(request.getReleaseReason())
                .ledgerTransactionReference(relTx.getTransactionReference())
                .releasedAt(now)
                .build());

        return CreditReservationReleaseResultDto.builder()
                .reservationReference(saved.getReservationReference())
                .walletReference(wallet.getAccountReference())
                .ownerUserId(saved.getOwnerUserId())
                .companyId(saved.getCompanyId())
                .releasedAmount(releaseAmount)
                .remainingReservedAmount(saved.getRemainingReservedAmount())
                .walletAvailableCreditsAfter(availableAfter)
                .walletReservedCreditsAfter(reservedAfter)
                .reservationState(saved.getReservationState())
                .releaseLedgerTxReference(relTx.getTransactionReference())
                .releaseReason(request.getReleaseReason())
                .idempotentReplay(false)
                .releasedAt(now)
                .build();
    }

    @Override
    @Transactional
    public CreditTransactionReversalDto reverseTransaction(
            ReverseCreditTransactionRequest request,
            Authentication authentication
    ) {
        if (request == null || request.getOriginalTransactionReference() == null || request.getOriginalTransactionReference().isBlank()) {
            throw new ReferralDomainException("originalTransactionReference is required for transaction reversal");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for transaction reversal");
        }

        // 1. Find original ledger transaction
        HirrCreditLedgerTransactionEntity origTx = ledgerTransactionRepository
                .findByTransactionReference(request.getOriginalTransactionReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException("Original transaction not found: " + request.getOriginalTransactionReference()));

        // 2. Check if transaction is reversible
        HirrCreditTransactionType origType = origTx.getTransactionType();
        HirrCreditTransactionType compensatingType;

        if (origType == HirrCreditTransactionType.CREDIT_CONSUMPTION) {
            compensatingType = HirrCreditTransactionType.REDEMPTION_REFUND;
        } else if (origType == HirrCreditTransactionType.REFERRAL_CREDIT_AWARD || origType == HirrCreditTransactionType.PROMOTIONAL_CREDIT_AWARD) {
            compensatingType = HirrCreditTransactionType.REWARD_REVERSAL;
        } else if (origType == HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT) {
            compensatingType = HirrCreditTransactionType.CORRECTION_TRANSACTION;
        } else {
            throw new ReferralDomainException("Transaction of type " + origType + " is not eligible for reversal");
        }

        // 3. Authorization check
        verifyAdminAccessForReversal(origTx, compensatingType, authentication);

        // 4. Calculate cumulative previous reversals for this original transaction
        List<HirrCreditLedgerTransactionEntity> previousReversals = ledgerTransactionRepository
                .findByCompensatedTransactionIdOrderByCreatedAtAsc(origTx.getId());

        BigDecimal alreadyReversed = previousReversals.stream()
                .map(HirrCreditLedgerTransactionEntity::getCreditQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 5. Check idempotency BEFORE checking maxReversible so retries of full reversals return idempotent replay
        String revIdemKey = "TX:REV:" + request.getIdempotencyKey().trim();
        Optional<HirrCreditLedgerTransactionEntity> existingCompTx = ledgerTransactionRepository
                .findByIdempotencyKey(revIdemKey);
        if (existingCompTx.isPresent()) {
            HirrCreditLedgerTransactionEntity compTx = existingCompTx.get();
            if (compTx.getCompensatedTransactionId() != null
                    && !compTx.getCompensatedTransactionId().equals(origTx.getId())) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used to reverse a different transaction");
            }
            if (request.getReversalAmount() != null
                    && compTx.getCreditQuantity().compareTo(request.getReversalAmount().setScale(2, RoundingMode.HALF_UP)) != 0) {
                throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                        + "' was previously used with a different reversal amount");
            }
            HirrCreditAccountPositionEntity wallet = accountPositionRepository
                    .findById(origTx.getAccountPositionId()).orElse(null);
            String walletRef = wallet != null ? wallet.getAccountReference() : "WALLET-" + origTx.getAccountPositionId();

            log.info("Idempotent replay for reversal txRef={}", compTx.getTransactionReference());
            return CreditTransactionReversalDto.builder()
                    .compensatingTransactionReference(compTx.getTransactionReference())
                    .originalTransactionReference(origTx.getTransactionReference())
                    .accountPositionId(origTx.getAccountPositionId())
                    .walletReference(walletRef)
                    .ownerUserId(compTx.getOwnerUserId())
                    .companyId(compTx.getCompanyId())
                    .compensatingTransactionType(compTx.getTransactionType())
                    .reversalAmount(compTx.getCreditQuantity())
                    .cumulativeReversedAmount(alreadyReversed)
                    .originalTransactionAmount(origTx.getCreditQuantity())
                    .walletAvailableCreditsAfter(compTx.getAvailableAfter())
                    .walletPendingCreditsAfter(compTx.getPendingAfter())
                    .walletRedeemedCreditsAfter(wallet != null ? wallet.getRedeemedCredits() : null)
                    .walletReversedCreditsAfter(wallet != null ? wallet.getReversedCredits() : null)
                    .reversalReasonType(request.getReversalReasonType())
                    .reversalReasonNotes(request.getReversalReasonNotes())
                    .idempotentReplay(true)
                    .reversedAt(compTx.getCreatedAt())
                    .build();
        }

        // 6. Validate remaining reversible amount
        BigDecimal maxReversible = origTx.getCreditQuantity().subtract(alreadyReversed);
        if (maxReversible.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Original transaction " + origTx.getTransactionReference()
                    + " has already been fully reversed");
        }

        BigDecimal reversalAmount = request.getReversalAmount() != null
                ? request.getReversalAmount().setScale(2, RoundingMode.HALF_UP)
                : maxReversible;

        if (reversalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Reversal amount must be strictly greater than zero");
        }
        if (reversalAmount.compareTo(maxReversible) > 0) {
            throw new ReferralDomainException("Requested reversal amount (" + reversalAmount
                    + ") exceeds maximum eligible reversible amount (" + maxReversible + ")");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        LocalDateTime now = LocalDateTime.now();

        CreditRewardLifecycleState targetLifecycleState = CreditRewardLifecycleState.REVERSED;
        if (compensatingType == HirrCreditTransactionType.REWARD_REVERSAL
                && origTx.getLifecycleStateAfter() == CreditRewardLifecycleState.PENDING) {
            targetLifecycleState = CreditRewardLifecycleState.PENDING;
        }

        // 7. Record compensating ledger transaction via ledger service
        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(origTx.getAccountPositionId())
                .accountType(origTx.getAccountType())
                .ownerUserId(origTx.getOwnerUserId())
                .companyId(origTx.getCompanyId())
                .creditAwardId(origTx.getCreditAwardId())
                .creditAwardReference(origTx.getCreditAwardReference())
                .referralSubmissionId(origTx.getReferralSubmissionId())
                .transactionType(compensatingType)
                .sourceType(origTx.getSourceType())
                .rewardUnitType(origTx.getRewardUnitType())
                .creditQuantity(reversalAmount)
                .targetLifecycleState(targetLifecycleState)
                .policyReference(origTx.getPolicyReference())
                .policyVersion(origTx.getPolicyVersion())
                .compensatedTransactionId(origTx.getId())
                .relatedTransactionReference(origTx.getTransactionReference())
                .reason("Compensating reversal (" + request.getReversalReasonType() + "): " + request.getReversalReasonNotes())
                .idempotencyKey(revIdemKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto compTxDto = ledgerService.recordTransaction(ledgerReq, authentication);

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findById(origTx.getAccountPositionId()).orElse(null);
        String walletRef = compTxDto.getWalletReference() != null
                ? compTxDto.getWalletReference()
                : (wallet != null ? wallet.getAccountReference() : "WALLET-" + origTx.getAccountPositionId());

        // 8. Update associated operational award record if reversing a referral credit award
        if (creditAwardRepository != null && origTx.getTransactionReference() != null) {
            creditAwardRepository.findByLedgerTransactionReference(origTx.getTransactionReference())
                    .ifPresent(award -> {
                        BigDecimal newReversed = (award.getReversedCreditQuantity() != null
                                ? award.getReversedCreditQuantity() : BigDecimal.ZERO).add(reversalAmount);
                        award.setReversedCreditQuantity(newReversed);
                        if (newReversed.compareTo(award.getCreditQuantity()) >= 0) {
                            award.setLifecycleState(CreditRewardLifecycleState.REVERSED);
                            award.setAvailableCreditQuantity(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                        } else if (award.getAvailableCreditQuantity() != null) {
                            award.setAvailableCreditQuantity(
                                    award.getAvailableCreditQuantity().subtract(reversalAmount).max(BigDecimal.ZERO)
                            );
                        }
                        award.setCancelledOrReversedAt(now);
                        award.setReversalReasonType(request.getReversalReasonType());
                        award.setReversalReasonNotes(request.getReversalReasonNotes());
                        award.setUpdatedByUserId(actorUserId);
                        creditAwardRepository.save(award);
                    });
        }

        // 9. Record Domain Audit Log
        recordAuditLog(
                origTx.getId(),
                origTx.getCompanyId(),
                actorUserId,
                actorRole,
                "REVERSE_TRANSACTION",
                origTx.getTransactionType().name(),
                compensatingType.name(),
                "Reversed " + reversalAmount + " credits from txRef=" + origTx.getTransactionReference()
                        + "; compensating txRef=" + compTxDto.getTransactionReference(),
                compTxDto.getTransactionReference()
        );

        // 10. Publish Domain Event
        eventPublisher.publishEvent(CreditTransactionReversedEvent.builder()
                .compensatingTransactionReference(compTxDto.getTransactionReference())
                .originalTransactionReference(origTx.getTransactionReference())
                .walletReference(walletRef)
                .ownerUserId(origTx.getOwnerUserId())
                .companyId(origTx.getCompanyId())
                .compensatingTransactionType(compensatingType)
                .reversalAmount(reversalAmount)
                .reversalReasonType(request.getReversalReasonType())
                .reversedAt(now)
                .build());

        return CreditTransactionReversalDto.builder()
                .compensatingTransactionReference(compTxDto.getTransactionReference())
                .originalTransactionReference(origTx.getTransactionReference())
                .accountPositionId(origTx.getAccountPositionId())
                .walletReference(walletRef)
                .ownerUserId(origTx.getOwnerUserId())
                .companyId(origTx.getCompanyId())
                .compensatingTransactionType(compensatingType)
                .reversalAmount(reversalAmount)
                .cumulativeReversedAmount(alreadyReversed.add(reversalAmount))
                .originalTransactionAmount(origTx.getCreditQuantity())
                .walletAvailableCreditsAfter(compTxDto.getAvailableAfter())
                .walletPendingCreditsAfter(compTxDto.getPendingAfter())
                .walletRedeemedCreditsAfter(wallet != null ? wallet.getRedeemedCredits() : null)
                .walletReversedCreditsAfter(wallet != null ? wallet.getReversedCredits() : null)
                .reversalReasonType(request.getReversalReasonType())
                .reversalReasonNotes(request.getReversalReasonNotes())
                .idempotentReplay(false)
                .reversedAt(now)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CreditReservationDto getReservationByReference(
            String reservationReference,
            Authentication authentication
    ) {
        if (reservationReference == null || reservationReference.isBlank()) {
            throw new ReferralDomainException("reservationReference is required");
        }

        HirrCreditReservationEntity res = reservationRepository
                .findByReservationReference(reservationReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reservation not found: " + reservationReference));

        HirrCreditAccountPositionEntity wallet = accountPositionRepository
                .findById(res.getAccountPositionId()).orElse(null);

        if (wallet != null) {
            verifyWalletAccess(wallet, authentication);
        }

        return toReservationDto(res, false, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditReservationDto> listReservations(
            Long accountPositionId,
            Long companyId,
            Long ownerUserId,
            Pageable pageable,
            Authentication authentication
    ) {
        verifyReadAuthorization(companyId, ownerUserId, authentication);

        Page<HirrCreditReservationEntity> page;
        if (accountPositionId != null) {
            page = reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(accountPositionId, pageable);
        } else if (companyId != null) {
            page = reservationRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
        } else if (ownerUserId != null) {
            page = reservationRepository.findByOwnerUserIdOrderByCreatedAtDesc(ownerUserId, pageable);
        } else {
            page = reservationRepository.findAll(pageable);
        }

        return page.map(r -> toReservationDto(r, false, null));
    }

    @Override
    @Transactional
    public ReservationExpirationSweepResultDto sweepExpiredReservations(
            Integer batchSize,
            Authentication authentication
    ) {
        long startTime = System.currentTimeMillis();
        String sweepId = "SWEEP-RES-EXP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int batch = (batchSize != null && batchSize > 0) ? Math.min(batchSize, 200) : 50;

        LocalDateTime now = LocalDateTime.now();
        List<HirrCreditReservationEntity> expiredReservations = reservationRepository
                .findActiveReservationsPastExpiry(now, PageRequest.of(0, batch));

        int processed = 0;
        int released = 0;
        int failed = 0;
        BigDecimal totalReleasedCredits = BigDecimal.ZERO;
        List<String> releasedRefs = new ArrayList<>();
        List<String> failureDetails = new ArrayList<>();

        for (HirrCreditReservationEntity res : expiredReservations) {
            processed++;
            try {
                ReleaseCreditReservationRequest relReq = ReleaseCreditReservationRequest.builder()
                        .reservationReference(res.getReservationReference())
                        .releaseReason("Automated reservation expiration sweep " + sweepId)
                        .idempotencyKey("EXP-SWEEP:" + res.getReservationReference())
                        .build();

                CreditReservationReleaseResultDto relResult = releaseOrExpireReservation(relReq, authentication, true);

                released++;
                totalReleasedCredits = totalReleasedCredits.add(relResult.getReleasedAmount());
                releasedRefs.add(res.getReservationReference());
            } catch (Exception ex) {
                failed++;
                failureDetails.add("Reservation " + res.getReservationReference() + ": " + ex.getMessage());
                log.error("Sweep failed for reservation {}: {}", res.getReservationReference(), ex.getMessage());
            }
        }

        long duration = System.currentTimeMillis() - startTime;
        log.info("Reservation expiration sweep {} finished: processed={}, released={}, failed={}, credits={}",
                sweepId, processed, released, failed, totalReleasedCredits);

        return ReservationExpirationSweepResultDto.builder()
                .sweepId(sweepId)
                .executedAt(now)
                .processedCount(processed)
                .releasedCount(released)
                .failedCount(failed)
                .totalCreditsReleased(totalReleasedCredits)
                .releasedReservationReferences(releasedRefs)
                .failureDetails(failureDetails)
                .executionDurationMs(duration)
                .build();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private void validateReservationRequest(CreateCreditReservationRequest request) {
        if (request == null) {
            throw new ReferralDomainException("CreateCreditReservationRequest cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Reservation amount must be strictly greater than zero");
        }
        if (request.getAmount().scale() > 2) {
            throw new ReferralDomainException("Reservation amount cannot exceed 2 decimal places");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit reservation");
        }
        if (request.getBusinessOperationType() == null || request.getBusinessOperationType().isBlank()) {
            throw new ReferralDomainException("businessOperationType is required for credit reservation");
        }
        if (request.getAccountPositionId() == null && (request.getWalletReference() == null || request.getWalletReference().isBlank())) {
            throw new ReferralDomainException("Either accountPositionId or walletReference must be specified");
        }
    }

    private void validateReservationIdempotencyMatch(
            HirrCreditReservationEntity existing,
            CreateCreditReservationRequest request,
            BigDecimal requestedAmount
    ) {
        if (existing.getReservedCreditAmount() != null
                && existing.getReservedCreditAmount().compareTo(requestedAmount) != 0) {
            throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                    + "' was previously used for a different reservation amount");
        }
        if (existing.getBusinessOperationType() != null
                && !existing.getBusinessOperationType().equals(request.getBusinessOperationType().trim())) {
            throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                    + "' was previously used for a different businessOperationType");
        }
        if (request.getFeatureType() != null
                && existing.getFeatureType() != null
                && existing.getFeatureType() != request.getFeatureType()) {
            throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                    + "' was previously used for a different featureType");
        }
        if (request.getAccountPositionId() != null
                && existing.getAccountPositionId() != null
                && !existing.getAccountPositionId().equals(request.getAccountPositionId())) {
            throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                    + "' was previously used for a different wallet accountPositionId");
        }
        if (request.getWalletReference() != null
                && !request.getWalletReference().isBlank()
                && existing.getWalletReference() != null
                && !existing.getWalletReference().equals(request.getWalletReference().trim())) {
            throw new ReferralDomainException("Idempotency key '" + request.getIdempotencyKey()
                    + "' was previously used for a different walletReference");
        }
    }

    private BigDecimal calculateExpiredUnsweptAwardCredits(Long accountPositionId, LocalDateTime now) {
        if (creditAwardRepository == null || accountPositionId == null) {
            return BigDecimal.ZERO;
        }
        List<ReferralCreditAwardRecordEntity> availableAwards = creditAwardRepository
                .findByAccountPositionIdAndLifecycleStateOrderByExpirationAtAsc(
                        accountPositionId, CreditRewardLifecycleState.AVAILABLE
                );
        if (availableAwards == null || availableAwards.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return availableAwards.stream()
                .filter(a -> a.getExpirationAt() != null && now.isAfter(a.getExpirationAt()))
                .map(a -> a.getAvailableCreditQuantity() != null ? a.getAvailableCreditQuantity() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private LocalDateTime findEarliestActiveAwardExpiry(Long accountPositionId, LocalDateTime now) {
        if (creditAwardRepository == null || accountPositionId == null) {
            return null;
        }
        List<ReferralCreditAwardRecordEntity> availableAwards = creditAwardRepository
                .findByAccountPositionIdAndLifecycleStateOrderByExpirationAtAsc(
                        accountPositionId, CreditRewardLifecycleState.AVAILABLE
                );
        if (availableAwards == null || availableAwards.isEmpty()) {
            return null;
        }
        return availableAwards.stream()
                .filter(a -> a.getExpirationAt() != null && !now.isAfter(a.getExpirationAt()))
                .filter(a -> a.getAvailableCreditQuantity() != null && a.getAvailableCreditQuantity().compareTo(BigDecimal.ZERO) > 0)
                .map(ReferralCreditAwardRecordEntity::getExpirationAt)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }

    private BigDecimal expireUnderlyingAllocationsIfPastExpiry(
            HirrCreditAccountPositionEntity wallet,
            BigDecimal releasedAmount,
            String reservationReference,
            LocalDateTime now,
            Long actorUserId,
            String actorRole,
            Authentication authentication
    ) {
        if (creditAwardRepository == null || wallet == null || wallet.getId() == null) {
            return BigDecimal.ZERO;
        }
        List<ReferralCreditAwardRecordEntity> availableAwards = creditAwardRepository
                .findByAccountPositionIdAndLifecycleStateOrderByExpirationAtAsc(
                        wallet.getId(), CreditRewardLifecycleState.AVAILABLE
                );
        if (availableAwards == null || availableAwards.isEmpty()) {
            return BigDecimal.ZERO;
        }

        BigDecimal totalExpiredNow = BigDecimal.ZERO;
        BigDecimal remainingToCheck = releasedAmount;

        for (ReferralCreditAwardRecordEntity award : availableAwards) {
            if (remainingToCheck.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            if (award.getExpirationAt() != null && now.isAfter(award.getExpirationAt())) {
                BigDecimal awardAvail = award.getAvailableCreditQuantity() != null
                        ? award.getAvailableCreditQuantity() : BigDecimal.ZERO;
                BigDecimal toExpire = awardAvail.min(remainingToCheck).min(wallet.getAvailableCredits());
                if (toExpire.compareTo(BigDecimal.ZERO) > 0) {
                    String expIdemKey = "TX:EXP-ON-REL:" + reservationReference + ":" + award.getCreditAwardReference();
                    RecordLedgerTransactionRequest expReq = RecordLedgerTransactionRequest.builder()
                            .accountPositionId(wallet.getId())
                            .walletReference(wallet.getAccountReference())
                            .accountType(wallet.getAccountType())
                            .ownerUserId(wallet.getOwnerUserId())
                            .companyId(wallet.getCompanyId())
                            .creditAwardId(award.getId())
                            .creditAwardReference(award.getCreditAwardReference())
                            .referralSubmissionId(award.getReferralSubmissionId())
                            .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                            .sourceType(award.getSourceType())
                            .rewardUnitType(award.getRewardUnitType())
                            .creditQuantity(toExpire)
                            .targetLifecycleState(CreditRewardLifecycleState.EXPIRED)
                            .policyReference(award.getPolicyReference())
                            .policyVersion(award.getPolicyVersion())
                            .reason("Underlying credit allocation expired while held in reservation " + reservationReference)
                            .idempotencyKey(expIdemKey)
                            .actorUserId(actorUserId)
                            .actorRole(actorRole)
                            .build();

                    HirrCreditLedgerTransactionDto expTx = ledgerService.recordTransaction(expReq, authentication);

                    award.setExpiredCreditQuantity(
                            (award.getExpiredCreditQuantity() != null ? award.getExpiredCreditQuantity() : BigDecimal.ZERO)
                                    .add(toExpire)
                    );
                    BigDecimal remAwardAvail = awardAvail.subtract(toExpire).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                    award.setAvailableCreditQuantity(remAwardAvail);
                    if (remAwardAvail.compareTo(BigDecimal.ZERO) <= 0) {
                        award.setLifecycleState(CreditRewardLifecycleState.EXPIRED);
                        award.setExpirationProcessedAt(now);
                    }
                    award.setExpirationTxReference(expTx.getTransactionReference());
                    award.setUpdatedByUserId(actorUserId);
                    creditAwardRepository.save(award);

                    totalExpiredNow = totalExpiredNow.add(toExpire);
                    remainingToCheck = remainingToCheck.subtract(toExpire);
                }
            }
        }
        return totalExpiredNow;
    }

    private HirrCreditAccountPositionEntity resolveAndLockWallet(Long accountPositionId, String walletReference) {
        if (accountPositionId != null) {
            return accountPositionRepository.findWithLockById(accountPositionId)
                    .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found with id: " + accountPositionId));
        }
        return accountPositionRepository.findWithLockByAccountReference(walletReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found with ref: " + walletReference));
    }

    private CreditReservationDto toReservationDto(
            HirrCreditReservationEntity entity,
            boolean isIdempotentReplay,
            HirrCreditLedgerTransactionDto ledgerTx
    ) {
        BigDecimal availAfter = ledgerTx != null ? ledgerTx.getAvailableAfter() : null;
        BigDecimal resAfter = ledgerTx != null ? ledgerTx.getReservedAfter() : null;

        return CreditReservationDto.builder()
                .id(entity.getId())
                .reservationReference(entity.getReservationReference())
                .accountPositionId(entity.getAccountPositionId())
                .walletReference(entity.getWalletReference())
                .accountType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .reservedCreditAmount(entity.getReservedCreditAmount())
                .consumedCreditAmount(entity.getConsumedCreditAmount())
                .releasedCreditAmount(entity.getReleasedCreditAmount())
                .remainingReservedAmount(entity.getRemainingReservedAmount())
                .reservationState(entity.getReservationState())
                .featureType(entity.getFeatureType())
                .businessOperationType(entity.getBusinessOperationType())
                .businessOperationReference(entity.getBusinessOperationReference())
                .reservationNotes(entity.getReservationNotes())
                .expiresAt(entity.getExpiresAt())
                .consumedAt(entity.getConsumedAt())
                .releasedAt(entity.getReleasedAt())
                .reservationTxReference(entity.getReservationTxReference())
                .consumptionTxReference(entity.getConsumptionTxReference())
                .releaseTxReference(entity.getReleaseTxReference())
                .pricingDecisionReference(entity.getPricingDecisionReference())
                .pricingPolicyCode(entity.getPricingPolicyCode())
                .pricingPolicyVersion(entity.getPricingPolicyVersion())
                .idempotencyKey(entity.getIdempotencyKey())
                .idempotentReplay(isIdempotentReplay)
                .correlationId(entity.getCorrelationId())
                .walletAvailableCreditsAfter(availAfter)
                .walletReservedCreditsAfter(resAfter)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private void verifyWalletAccess(HirrCreditAccountPositionEntity wallet, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return; // Internal system worker execution
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
            if (wallet.getOwnerUserId() != null && principal.getId().equals(wallet.getOwnerUserId())) {
                return; // Owner accessing individual wallet
            }
            if (wallet.getCompanyId() != null) {
                Optional<CompanyMember> member = companyMemberRepository
                        .findByCompanyIdAndUserId(wallet.getCompanyId(), principal.getId());
                if (member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE
                        && (member.get().getRole() == CompanyRole.COMPANY_OWNER
                        || member.get().getRole() == CompanyRole.COMPANY_ADMIN)) {
                    return;
                }
            }
        }
        throw new ReferralAccessDeniedException("Access denied to wallet " + wallet.getAccountReference());
    }

    private void verifyAdminAccessForReversal(
            HirrCreditLedgerTransactionEntity origTx,
            HirrCreditTransactionType compensatingType,
            Authentication authentication
    ) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return;
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
            if (!compensatingType.isRequiresAdminAuthorization() && origTx.getCompanyId() != null) {
                Optional<CompanyMember> member = companyMemberRepository
                        .findByCompanyIdAndUserId(origTx.getCompanyId(), principal.getId());
                if (member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE
                        && (member.get().getRole() == CompanyRole.COMPANY_OWNER
                        || member.get().getRole() == CompanyRole.COMPANY_ADMIN)) {
                    return;
                }
            }
        }
        throw new ReferralAccessDeniedException("Administrator privileges required for transaction reversal");
    }

    private void verifyReadAuthorization(Long companyId, Long ownerUserId, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return;
        }
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return;
            }
            if (ownerUserId != null && principal.getId().equals(ownerUserId)) {
                return;
            }
            if (companyId != null) {
                Optional<CompanyMember> member = companyMemberRepository
                        .findByCompanyIdAndUserId(companyId, principal.getId());
                if (member.isPresent() && member.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                    return;
                }
            }
        }
        throw new ReferralAccessDeniedException("Access denied to credit reservations history");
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
                    .entityType("HIRR_CREDIT_RESERVATION")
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
            log.warn("Failed to write reservation audit log for id={}: {}", entityId, ex.getMessage());
        }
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
