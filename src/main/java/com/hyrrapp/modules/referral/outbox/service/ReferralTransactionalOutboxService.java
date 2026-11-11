package com.hyrrapp.modules.referral.outbox.service;

import com.hyrrapp.modules.automation.entity.OutboxEvent;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Transactional Outbox Service for Referral & Hirr Credits Domain Operations (Module 92).
 *
 * Guarantees that authoritative referral lifecycle state changes and financial credit movements
 * commit atomically with their corresponding outbox events in the same database transaction.
 * If the business transaction rolls back, the outbox event rolls back.
 */
public interface ReferralTransactionalOutboxService {

    OutboxEvent recordReferralSubmitted(
            Long referralId,
            Long referrerUserId,
            Long candidateUserId,
            Long companyId,
            String correlationId,
            Map<String, Object> details
    );

    OutboxEvent recordReferralQualified(
            Long referralId,
            Long companyId,
            String milestone,
            String correlationId
    );

    OutboxEvent recordReferralCompleted(
            Long referralId,
            Long companyId,
            String correlationId
    );

    OutboxEvent recordReferralCancelled(
            Long referralId,
            Long companyId,
            String reason,
            String correlationId
    );

    OutboxEvent recordCreditAwardIssued(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            Long companyId,
            BigDecimal creditQuantity,
            String sourceEventId,
            String idempotencyKey
    );

    OutboxEvent recordCreditAwardMatured(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            BigDecimal creditQuantity
    );

    OutboxEvent recordCreditAwardExpired(
            Long awardId,
            String awardReference,
            Long referrerUserId,
            BigDecimal creditQuantity
    );

    OutboxEvent recordCreditReserved(
            String reservationReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String purpose
    );

    OutboxEvent recordCreditReservationReleased(
            String reservationReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity
    );

    OutboxEvent recordCreditConsumed(
            String transactionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String purpose
    );

    OutboxEvent recordCreditRefunded(
            String refundReference,
            String transactionReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String reason
    );

    OutboxEvent recordCreditReversed(
            String transactionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditQuantity,
            String reason
    );

    OutboxEvent recordCreditRedemptionSucceeded(
            String redemptionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditsSpent,
            String planOrAddonCode
    );

    OutboxEvent recordCreditRedemptionFailed(
            String redemptionReference,
            String walletReference,
            Long userId,
            Long companyId,
            BigDecimal creditsAttempted,
            String reason
    );

    OutboxEvent recordDisputeAdjusted(
            Long disputeId,
            String disputeReference,
            Long companyId,
            BigDecimal creditDelta,
            String reason
    );
}

