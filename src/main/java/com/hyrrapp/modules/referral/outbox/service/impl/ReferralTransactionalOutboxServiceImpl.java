package com.hyrrapp.modules.referral.outbox.service.impl;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.service.ReferralTransactionalOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Implementation of ReferralTransactionalOutboxService (Module 92).
 * Integrates directly with the platform's TransactionalOutboxService, ensuring all events
 * share the caller's active database transaction (Propagation.REQUIRED).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralTransactionalOutboxServiceImpl implements ReferralTransactionalOutboxService {

    private final TransactionalOutboxService transactionalOutboxService;

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordReferralSubmitted(
            Long referralId,
            Long referrerUserId,
            Long candidateUserId,
            Long companyId,
            String correlationId,
            Map<String, Object> details
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("referralId", referralId);
        payload.put("referrerUserId", referrerUserId);
        payload.put("candidateUserId", candidateUserId);
        payload.put("companyId", companyId);
        if (details != null) {
            payload.putAll(details);
        }

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_SUBMITTED for referral #{} company #{}", referralId, companyId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_SUBMITTED,
                "REFERRAL_SUBMISSION",
                referralId,
                referrerUserId,
                tenantId,
                correlationId,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordReferralQualified(
            Long referralId,
            Long companyId,
            String milestone,
            String correlationId
    ) {
        Map<String, Object> payload = Map.of(
                "referralId", referralId,
                "companyId", companyId != null ? companyId : 0L,
                "milestone", milestone != null ? milestone : "UNKNOWN"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_QUALIFIED for referral #{} milestone {}", referralId, milestone);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_QUALIFIED,
                "REFERRAL_SUBMISSION",
                referralId,
                null,
                tenantId,
                correlationId,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordReferralCompleted(
            Long referralId,
            Long companyId,
            String correlationId
    ) {
        Map<String, Object> payload = Map.of(
                "referralId", referralId,
                "companyId", companyId != null ? companyId : 0L
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_COMPLETED for referral #{}", referralId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_COMPLETED,
                "REFERRAL_SUBMISSION",
                referralId,
                null,
                tenantId,
                correlationId,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordReferralCancelled(
            Long referralId,
            Long companyId,
            String reason,
            String correlationId
    ) {
        Map<String, Object> payload = Map.of(
                "referralId", referralId,
                "companyId", companyId != null ? companyId : 0L,
                "reason", reason != null ? reason : "Referral cancelled"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CANCELLED for referral #{}", referralId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CANCELLED,
                "REFERRAL_SUBMISSION",
                referralId,
                null,
                tenantId,
                correlationId,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditAwardIssued(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            Long companyId,
            BigDecimal creditQuantity,
            String sourceEventId,
            String idempotencyKey
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("awardId", awardId);
        payload.put("awardReference", awardReference);
        payload.put("referrerUserId", referrerUserId);
        payload.put("companyId", companyId);
        payload.put("creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0");
        if (sourceEventId != null) payload.put("sourceEventId", sourceEventId);
        if (idempotencyKey != null) payload.put("idempotencyKey", idempotencyKey);

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_AWARD_ISSUED for award #{} reference {}", awardId, awardReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_AWARD_ISSUED,
                "REFERRAL_CREDIT_AWARD",
                awardId,
                referrerUserId,
                tenantId,
                sourceEventId,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditAwardMatured(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            BigDecimal creditQuantity
    ) {
        Map<String, Object> payload = Map.of(
                "awardId", awardId,
                "awardReference", awardReference != null ? awardReference : "",
                "referrerUserId", referrerUserId != null ? referrerUserId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0"
        );

        log.info("Outbox: recording REFERRAL_CREDIT_AWARD_MATURED for award #{}", awardId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_AWARD_MATURED,
                "REFERRAL_CREDIT_AWARD",
                awardId,
                referrerUserId,
                null,
                null,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditAwardExpired(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            BigDecimal creditQuantity
    ) {
        Map<String, Object> payload = Map.of(
                "awardId", awardId,
                "awardReference", awardReference != null ? awardReference : "",
                "referrerUserId", referrerUserId != null ? referrerUserId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0"
        );

        log.info("Outbox: recording REFERRAL_CREDIT_AWARD_EXPIRED for award #{}", awardId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_AWARD_EXPIRED,
                "REFERRAL_CREDIT_AWARD",
                awardId,
                referrerUserId,
                null,
                null,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditReserved(
            String reservationReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String purpose
    ) {
        Map<String, Object> payload = Map.of(
                "reservationReference", reservationReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0",
                "purpose", purpose != null ? purpose : "GENERAL"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_RESERVED reference {}", reservationReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_RESERVED,
                "CREDIT_RESERVATION",
                0L,
                userId,
                tenantId,
                reservationReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditReservationReleased(
            String reservationReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity
    ) {
        Map<String, Object> payload = Map.of(
                "reservationReference", reservationReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_RESERVATION_RELEASED reference {}", reservationReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_RESERVATION_RELEASED,
                "CREDIT_RESERVATION",
                0L,
                userId,
                tenantId,
                reservationReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditConsumed(
            String transactionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String purpose
    ) {
        Map<String, Object> payload = Map.of(
                "transactionReference", transactionReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0",
                "purpose", purpose != null ? purpose : "CONSUMPTION"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_CONSUMED reference {}", transactionReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_CONSUMED,
                "HIRR_CREDIT_TRANSACTION",
                0L,
                userId,
                tenantId,
                transactionReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditRefunded(
            String refundReference,
            String transactionReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String reason
    ) {
        Map<String, Object> payload = Map.of(
                "refundReference", refundReference,
                "transactionReference", transactionReference != null ? transactionReference : "",
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0",
                "reason", reason != null ? reason : "Refunded"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_REFUNDED reference {}", refundReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_REFUNDED,
                "HIRR_CREDIT_TRANSACTION",
                0L,
                userId,
                tenantId,
                refundReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditReversed(
            String transactionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String reason
    ) {
        Map<String, Object> payload = Map.of(
                "transactionReference", transactionReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditQuantity", creditQuantity != null ? creditQuantity.toString() : "0",
                "reason", reason != null ? reason : "Reversed"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_REVERSED reference {}", transactionReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_REVERSED,
                "HIRR_CREDIT_TRANSACTION",
                0L,
                userId,
                tenantId,
                transactionReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditRedemptionSucceeded(
            String redemptionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditsSpent,
            String planOrAddonCode
    ) {
        Map<String, Object> payload = Map.of(
                "redemptionReference", redemptionReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditsSpent", creditsSpent != null ? creditsSpent.toString() : "0",
                "planOrAddonCode", planOrAddonCode != null ? planOrAddonCode : "UNKNOWN"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_REDEMPTION_SUCCEEDED reference {}", redemptionReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
                "CREDIT_REDEMPTION",
                0L,
                userId,
                tenantId,
                redemptionReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordCreditRedemptionFailed(
            String redemptionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditsAttempted,
            String reason
    ) {
        Map<String, Object> payload = Map.of(
                "redemptionReference", redemptionReference,
                "walletReference", walletReference,
                "userId", userId != null ? userId : 0L,
                "companyId", companyId != null ? companyId : 0L,
                "creditsAttempted", creditsAttempted != null ? creditsAttempted.toString() : "0",
                "reason", reason != null ? reason : "Redemption failed"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_CREDIT_REDEMPTION_FAILED reference {}", redemptionReference);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_CREDIT_REDEMPTION_FAILED,
                "CREDIT_REDEMPTION",
                0L,
                userId,
                tenantId,
                redemptionReference,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordDisputeAdjusted(
            Long disputeId,
            String disputeReference,
            Long companyId,
            BigDecimal creditDelta,
            String reason
    ) {
        Map<String, Object> payload = Map.of(
                "disputeId", disputeId,
                "disputeReference", disputeReference != null ? disputeReference : "",
                "companyId", companyId != null ? companyId : 0L,
                "creditDelta", creditDelta != null ? creditDelta.toString() : "0",
                "reason", reason != null ? reason : "Dispute adjustment"
        );

        String tenantId = companyId != null ? String.valueOf(companyId) : null;
        log.info("Outbox: recording REFERRAL_DISPUTE_ADJUSTED for dispute #{}", disputeId);
        return transactionalOutboxService.recordEvent(
                EventType.REFERRAL_DISPUTE_ADJUSTED,
                "REFERRAL_DISPUTE",
                disputeId,
                null,
                tenantId,
                disputeReference,
                payload
        );
    }
}

