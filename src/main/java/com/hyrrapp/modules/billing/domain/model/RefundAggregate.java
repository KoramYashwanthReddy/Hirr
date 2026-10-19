package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Domain Aggregate Root representing a customer refund request and fulfillment lifecycle.
 */
@Getter
@ToString
public class RefundAggregate {

    private final Long id;
    private final String refundNo;
    private final Long transactionId;
    private final String transactionNo;
    private final CustomerReference customer;
    private String customerName;
    private String customerEmail;
    private final Money requestedAmount;
    private Money refundedAmount;
    private RefundStatus status;
    private String reason;
    private String providerRefundId;
    private String rejectionReason;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Builder(toBuilder = true)
    public RefundAggregate(Long id,
                           String refundNo,
                           Long transactionId,
                           String transactionNo,
                           CustomerReference customer,
                           String customerName,
                           String customerEmail,
                           Money requestedAmount,
                           Money refundedAmount,
                           RefundStatus status,
                           String reason,
                           String providerRefundId,
                           String rejectionReason,
                           LocalDateTime createdAt,
                           LocalDateTime updatedAt) {
        this.id = id;
        this.refundNo = refundNo;
        this.transactionId = transactionId;
        this.transactionNo = transactionNo;
        this.customer = customer;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.requestedAmount = requestedAmount;
        this.refundedAmount = (refundedAmount != null) ? refundedAmount : Money.zero(requestedAmount != null ? requestedAmount.getCurrency() : "INR");
        this.status = (status != null) ? status : RefundStatus.REQUESTED;
        this.reason = reason;
        this.providerRefundId = providerRefundId;
        this.rejectionReason = rejectionReason;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();

        validateInvariants();
    }

    public void validateInvariants() {
        if (refundNo == null || refundNo.isBlank()) {
            throw new InvalidDomainInvariantException("Refund number cannot be empty");
        }
        if (transactionId == null || transactionId <= 0) {
            throw new InvalidDomainInvariantException("Refund must reference a valid positive transactionId");
        }
        if (customer == null) {
            throw new InvalidDomainInvariantException("Refund must be associated with a CustomerReference");
        }
        if (requestedAmount == null || requestedAmount.isZero() || requestedAmount.isNegative()) {
            throw new InvalidDomainInvariantException("Refund requested amount must be positive, got: " + requestedAmount);
        }
        if (refundedAmount != null && refundedAmount.greaterThan(requestedAmount)) {
            throw new InvalidDomainInvariantException(String.format(
                    "Refunded amount %s cannot exceed requested amount %s", refundedAmount, requestedAmount));
        }
    }

    public void approve() {
        this.status = RefundStatus.PROCESSING;
        this.updatedAt = LocalDateTime.now();
    }

    public void completeRefund(String providerRefundId, Money actualAmount) {
        this.providerRefundId = providerRefundId;
        this.refundedAmount = (actualAmount != null) ? actualAmount : this.requestedAmount;
        this.status = RefundStatus.SUCCEEDED;
        this.updatedAt = LocalDateTime.now();
    }

    public void failRefund(String failureReason) {
        this.rejectionReason = failureReason;
        this.status = RefundStatus.FAILED;
        this.updatedAt = LocalDateTime.now();
    }

    public void cancelRefund(String cancelReason) {
        this.rejectionReason = cancelReason;
        this.status = RefundStatus.CANCELLED;
        this.updatedAt = LocalDateTime.now();
    }
}
