package com.hyrrapp.modules.billing.payment.service;

import com.hyrrapp.modules.billing.entity.PaymentAllocationEntity;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentAllocationService {

    /**
     * Atomically allocates a verified payment transaction to an invoice.
     * Enforces concurrency safety, non-over-allocation, and idempotent replays.
     */
    PaymentAllocationEntity allocatePayment(Long transactionId, Long invoiceId, BigDecimal amount, String idempotencyKey, String actor);

    /**
     * Retrieves all allocations for a given payment transaction.
     */
    List<PaymentAllocationEntity> getAllocationsByTransactionId(Long transactionId);

    /**
     * Retrieves all allocations for a given invoice.
     */
    List<PaymentAllocationEntity> getAllocationsByInvoiceId(Long invoiceId);

    /**
     * Calculates unallocated balance remaining on a payment transaction.
     */
    BigDecimal getRemainingUnallocatedAmount(Long transactionId);

    /**
     * Calculates unsettled balance remaining on an invoice.
     */
    BigDecimal getRemainingUnsettledAmount(Long invoiceId);
}

