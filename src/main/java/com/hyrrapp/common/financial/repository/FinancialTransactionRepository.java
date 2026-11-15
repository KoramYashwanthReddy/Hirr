package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialTransactionRepository extends JpaRepository<FinancialTransactionEntity, Long> {

    Optional<FinancialTransactionEntity> findByTransactionReference(String transactionReference);

    Optional<FinancialTransactionEntity> findByProviderPaymentId(String providerPaymentId);

    Optional<FinancialTransactionEntity> findByProviderOrderId(String providerOrderId);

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

