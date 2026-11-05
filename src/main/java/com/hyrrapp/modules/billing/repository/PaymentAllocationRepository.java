package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PaymentAllocationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocationEntity, Long> {

    Optional<PaymentAllocationEntity> findByAllocationReference(String allocationReference);

    Optional<PaymentAllocationEntity> findByIdempotencyKey(String idempotencyKey);

    List<PaymentAllocationEntity> findByTransactionIdOrderByAllocatedAtDesc(Long transactionId);

    List<PaymentAllocationEntity> findByInvoiceIdOrderByAllocatedAtDesc(Long invoiceId);

    List<PaymentAllocationEntity> findByBillingAccountIdOrderByAllocatedAtDesc(Long billingAccountId);

    @Query("SELECT COALESCE(SUM(a.allocatedAmount), 0) FROM PaymentAllocationEntity a WHERE a.transactionId = :transactionId")
    BigDecimal sumAllocatedAmountByTransactionId(@Param("transactionId") Long transactionId);

    @Query("SELECT COALESCE(SUM(a.allocatedAmount), 0) FROM PaymentAllocationEntity a WHERE a.invoiceId = :invoiceId")
    BigDecimal sumAllocatedAmountByInvoiceId(@Param("invoiceId") Long invoiceId);
}

