package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialTransactionRepository extends JpaRepository<FinancialTransactionEntity, Long> {

    Optional<FinancialTransactionEntity> findByTransactionReference(String transactionReference);

    Optional<FinancialTransactionEntity> findByProviderPaymentId(String providerPaymentId);

    Optional<FinancialTransactionEntity> findByProviderOrderId(String providerOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from FinancialTransactionEntity t where t.transactionReference = :reference")
    Optional<FinancialTransactionEntity> lockForWebhookByReference(@Param("reference") String reference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from FinancialTransactionEntity t where t.providerPaymentId = :paymentId")
    Optional<FinancialTransactionEntity> lockForWebhookByPaymentId(@Param("paymentId") String paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from FinancialTransactionEntity t where t.providerOrderId = :orderId")
    Optional<FinancialTransactionEntity> lockForWebhookByOrderId(@Param("orderId") String orderId);

    Optional<FinancialTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    List<FinancialTransactionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<FinancialTransactionEntity> findAllByOrderByCreatedAtDesc();

    List<FinancialTransactionEntity> findByStatus(String status);

    long countByStatus(String status);

    long countByReconciliationStatus(String reconciliationStatus);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransactionEntity t WHERE t.status = 'CAPTURED'")
    BigDecimal sumCapturedAmount();

    @Query("SELECT COALESCE(SUM(t.refundedAmount), 0) FROM FinancialTransactionEntity t")
    BigDecimal sumRefundedAmount();
}

