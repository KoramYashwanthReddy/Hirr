package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class RiskSignalCollector {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RefundRepository refundRepository;
    private final CheckoutSessionRepository checkoutSessionRepository;

    public List<RiskSignalEntity> collectSignals(String assessmentId, RiskAssessmentRequest request) {
        List<RiskSignalEntity> signals = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        Long accountId = request.getBillingAccountId();

        // 1. Payment Attempt Velocity in the last 15 minutes
        if (accountId != null) {
            try {
                List<PaymentTransactionEntity> recentTx = paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(accountId);
                LocalDateTime fifteenMinsAgo = now.minusMinutes(15);
                long recentAttempts = recentTx.stream()
                        .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().isAfter(fifteenMinsAgo))
                        .count();

                if (recentAttempts >= 10) {
                    signals.add(buildSignal(assessmentId, "VELOCITY", RiskSignalCode.PAYMENT_ATTEMPT_VELOCITY_HIGH,
                            RiskSignalSeverity.CRITICAL, 45,
                            "Extreme payment velocity detected: " + recentAttempts + " attempts in 15 minutes",
                            "ACCOUNT:" + accountId));
                } else if (recentAttempts >= 5) {
                    signals.add(buildSignal(assessmentId, "VELOCITY", RiskSignalCode.PAYMENT_ATTEMPT_VELOCITY_HIGH,
                            RiskSignalSeverity.HIGH, 30,
                            "Elevated payment velocity: " + recentAttempts + " attempts in 15 minutes",
                            "ACCOUNT:" + accountId));
                }

                // 2. Repeated Payment Declines in the last 2 hours
                LocalDateTime twoHoursAgo = now.minusHours(2);
                long recentDeclines = recentTx.stream()
                        .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().isAfter(twoHoursAgo) && t.getStatus() == TransactionStatus.FAILED)
                        .count();

                if (recentDeclines >= 3) {
                    signals.add(buildSignal(assessmentId, "DECLINE_HISTORY", RiskSignalCode.REPEATED_PAYMENT_DECLINES,
                            RiskSignalSeverity.HIGH, 35,
                            "Repeated payment declines detected: " + recentDeclines + " confirmed failed payments in 2 hours",
                            "ACCOUNT:" + accountId));
                }
            } catch (Exception ex) {
                log.warn("Failed collecting payment velocity signals: {}", ex.getMessage());
            }
        }

        // 3. Amount and Currency Consistency Checks
        if (request.getPaymentTransactionId() != null) {
            paymentTransactionRepository.findById(request.getPaymentTransactionId()).ifPresent(tx -> {
                if (request.getAmount() != null && tx.getAmount() != null && request.getAmount().compareTo(tx.getAmount()) != 0) {
                    signals.add(buildSignal(assessmentId, "CONSISTENCY", RiskSignalCode.ORDER_AMOUNT_MISMATCH,
                            RiskSignalSeverity.CRITICAL, 55,
                            "Amount discrepancy: request specifies " + request.getAmount() + " but recorded transaction is " + tx.getAmount(),
                            "TX:" + tx.getTransactionNo()));
                }
                if (request.getCurrency() != null && tx.getCurrency() != null && !request.getCurrency().equalsIgnoreCase(tx.getCurrency())) {
                    signals.add(buildSignal(assessmentId, "CONSISTENCY", RiskSignalCode.CURRENCY_MISMATCH,
                            RiskSignalSeverity.CRITICAL, 50,
                            "Currency mismatch: request currency " + request.getCurrency() + " does not match recorded " + tx.getCurrency(),
                            "TX:" + tx.getTransactionNo()));
                }
                if (accountId != null && tx.getBillingAccountId() != null && !accountId.equals(tx.getBillingAccountId())) {
                    signals.add(buildSignal(assessmentId, "SECURITY", RiskSignalCode.UNTRUSTED_TRANSACTION_ASSOCIATION,
                            RiskSignalSeverity.CRITICAL, 60,
                            "Untrusted transaction association: transaction belongs to account " + tx.getBillingAccountId() + ", not " + accountId,
                            "TX:" + tx.getTransactionNo()));
                }
            });
        }

        // 4. Refund Velocity and Duplicate Refund Abuse
        if (request.getAssessmentType() == RiskAssessmentType.REFUND) {
            if (accountId != null) {
                try {
                    List<RefundEntity> refunds = refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(accountId);
                    LocalDateTime dayAgo = now.minusHours(24);
                    long recentRefunds = refunds.stream()
                            .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isAfter(dayAgo))
                            .count();

                    if (recentRefunds >= 3) {
                        signals.add(buildSignal(assessmentId, "REFUND", RiskSignalCode.REFUND_VELOCITY_HIGH,
                                RiskSignalSeverity.HIGH, 35,
                                "High refund velocity: " + recentRefunds + " refunds requested in last 24 hours",
                                "ACCOUNT:" + accountId));
                    }
                } catch (Exception ex) {
                    log.warn("Failed collecting refund velocity signals: {}", ex.getMessage());
                }
            }

            if (request.getPaymentTransactionId() != null) {
                try {
                    List<RefundEntity> txRefunds = refundRepository.findByTransactionId(request.getPaymentTransactionId());
                    if (txRefunds.size() > 1) {
                        signals.add(buildSignal(assessmentId, "REFUND", RiskSignalCode.DUPLICATE_REFUND_ATTEMPT,
                                RiskSignalSeverity.MEDIUM, 30,
                                "Multiple refund requests on transaction " + request.getPaymentTransactionId(),
                                "TX:" + request.getPaymentTransactionId()));
                    }

                    BigDecimal priorRefunds = refundRepository.sumRefundsForTransaction(request.getPaymentTransactionId());
                    if (priorRefunds == null) priorRefunds = BigDecimal.ZERO;
                    BigDecimal requestedRefund = request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO;
                    BigDecimal totalRefund = priorRefunds.add(requestedRefund);

                    paymentTransactionRepository.findById(request.getPaymentTransactionId()).ifPresent(tx -> {
                        if (tx.getAmount() != null && totalRefund.compareTo(tx.getAmount()) > 0) {
                            signals.add(buildSignal(assessmentId, "REFUND", RiskSignalCode.REFUND_EXCEEDS_PAYMENT,
                                    RiskSignalSeverity.CRITICAL, 65,
                                    "Cumulative refunds (" + totalRefund + ") exceed original payment amount (" + tx.getAmount() + ")",
                                    "TX:" + tx.getTransactionNo()));
                        }
                    });
                } catch (Exception ex) {
                    log.warn("Failed collecting transaction refund signals: {}", ex.getMessage());
                }
            }
        }

        // 5. Checkout Session Reuse and Validity
        if (request.getAssessmentType() == RiskAssessmentType.CHECKOUT && request.getSubjectId() != null) {
            checkoutSessionRepository.findByCheckoutReference(request.getSubjectId()).ifPresent(session -> {
                if (session.getExpiresAt() != null && session.getExpiresAt().isBefore(now)) {
                    signals.add(buildSignal(assessmentId, "CHECKOUT", RiskSignalCode.INVALID_CHECKOUT_REUSE,
                            RiskSignalSeverity.HIGH, 40,
                            "Attempt to evaluate/reuse expired checkout session " + session.getCheckoutReference(),
                            "SESSION:" + session.getCheckoutReference()));
                }
                if (session.getStatus() == CheckoutStatus.COMPLETED) {
                    signals.add(buildSignal(assessmentId, "CHECKOUT", RiskSignalCode.INVALID_CHECKOUT_REUSE,
                            RiskSignalSeverity.HIGH, 40,
                            "Attempt to reuse already completed checkout session " + session.getCheckoutReference(),
                            "SESSION:" + session.getCheckoutReference()));
                }
            });
        }

        // 6. Idempotency and Client IP burst signals
        if (request.getMetadata() != null) {
            Object ipBurst = request.getMetadata().get("ip_burst");
            if (Boolean.TRUE.equals(ipBurst)) {
                signals.add(buildSignal(assessmentId, "NETWORK", RiskSignalCode.SUSPICIOUS_IP_BURST,
                        RiskSignalSeverity.MEDIUM, 25,
                        "Elevated request burst observed from client IP " + request.getClientIp(),
                        "IP:" + request.getClientIp()));
            }

            Object conflictKey = request.getMetadata().get("idempotency_conflict");
            if (Boolean.TRUE.equals(conflictKey)) {
                signals.add(buildSignal(assessmentId, "INTEGRITY", RiskSignalCode.IDEMPOTENCY_ABUSE_PATTERN,
                        RiskSignalSeverity.HIGH, 35,
                        "Idempotency conflict detected: payload mismatch for key " + request.getIdempotencyKey(),
                        "KEY:" + request.getIdempotencyKey()));
            }
        }

        return signals;
    }

    private RiskSignalEntity buildSignal(String assessmentId, String signalType, String code,
                                         RiskSignalSeverity severity, int contribution,
                                         String explanation, String evidenceRef) {
        return RiskSignalEntity.builder()
                .signalId("SIG-" + UUID.randomUUID().toString())
                .assessmentId(assessmentId)
                .signalType(signalType)
                .signalCode(code)
                .severity(severity)
                .scoreContribution(contribution)
                .safeExplanation(explanation)
                .evidenceReference(evidenceRef)
                .detectionTimestamp(LocalDateTime.now())
                .build();
    }
}
