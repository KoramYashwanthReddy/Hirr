package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.event.PaymentSucceededDomainEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionDomainEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.entity.TransactionType;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain Aggregate Root representing a distinct payment attempt or provider transaction.
 * Maintained as an independent aggregate to preserve complete financial auditability.
 */
@Getter
@ToString
public class PaymentTransactionAggregate {

    private final Long id;
    private final String transactionNo;
    private final CustomerReference customer;
    private String customerName;
    private String customerEmail;
    private final TransactionType transactionType;
    private final Long planId;
    private final Long addonId;
    private final Money amount;
    private final PaymentProviderType provider;
    private String providerOrderId;
    private String providerPaymentId;
    private String providerSignature;
    private TransactionStatus status;
    private String failureReason;
    private String rawResponseJson;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private final List<SubscriptionDomainEvent> domainEvents = new ArrayList<>();

    @Builder(toBuilder = true)
    public PaymentTransactionAggregate(Long id,
                                       String transactionNo,
                                       CustomerReference customer,
                                       String customerName,
                                       String customerEmail,
                                       TransactionType transactionType,
                                       Long planId,
                                       Long addonId,
                                       Money amount,
                                       PaymentProviderType provider,
                                       String providerOrderId,
                                       String providerPaymentId,
                                       String providerSignature,
                                       TransactionStatus status,
                                       String failureReason,
                                       String rawResponseJson,
                                       LocalDateTime createdAt,
                                       LocalDateTime updatedAt) {
        this.id = id;
        this.transactionNo = transactionNo;
        this.customer = customer;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.transactionType = (transactionType != null) ? transactionType : TransactionType.SUBSCRIPTION_PAYMENT;
        this.planId = planId;
        this.addonId = addonId;
        this.amount = amount;
        this.provider = (provider != null) ? provider : PaymentProviderType.RAZORPAY;
        this.providerOrderId = providerOrderId;
        this.providerPaymentId = providerPaymentId;
        this.providerSignature = providerSignature;
        this.status = (status != null) ? status : TransactionStatus.PENDING;
        this.failureReason = failureReason;
        this.rawResponseJson = rawResponseJson;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : LocalDateTime.now();

        validateInvariants();
    }

    public void validateInvariants() {
        if (transactionNo == null || transactionNo.isBlank()) {
            throw new InvalidDomainInvariantException("Transaction number cannot be empty");
        }
        if (customer == null) {
            throw new InvalidDomainInvariantException("Payment transaction must be associated with a CustomerReference");
        }
        if (amount == null || amount.isZero() || amount.isNegative()) {
            throw new InvalidDomainInvariantException("Payment transaction amount must be positive, got: " + amount);
        }
        if (status == null) {
            throw new InvalidDomainInvariantException("Payment transaction status cannot be null");
        }
    }

    public void markSuccess(String providerPaymentId, String providerSignature, String rawResponse) {
        if (this.status == TransactionStatus.SUCCEEDED) {
            return;
        }
        this.status = TransactionStatus.SUCCEEDED;
        this.providerPaymentId = providerPaymentId;
        this.providerSignature = providerSignature;
        this.rawResponseJson = rawResponse;
        this.failureReason = null;
        this.updatedAt = LocalDateTime.now();

        this.domainEvents.add(new PaymentSucceededDomainEvent(
                this.id,
                this.transactionNo,
                this.customer,
                this.amount,
                this.providerPaymentId));
    }

    public void markFailed(String reason, String rawResponse) {
        this.status = TransactionStatus.FAILED;
        this.failureReason = reason;
        this.rawResponseJson = rawResponse;
        this.updatedAt = LocalDateTime.now();
    }

    public void markRefunded() {
        this.status = TransactionStatus.REFUNDED;
        this.updatedAt = LocalDateTime.now();
    }

    public List<SubscriptionDomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void clearDomainEvents() {
        this.domainEvents.clear();
    }
}
