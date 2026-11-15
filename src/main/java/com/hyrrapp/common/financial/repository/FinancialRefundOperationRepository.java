package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialRefundOperationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialRefundOperationRepository extends JpaRepository<FinancialRefundOperationEntity, Long> {

    Optional<FinancialRefundOperationEntity> findByRefundReference(String refundReference);

    List<FinancialRefundOperationEntity> findByTransactionReferenceOrderByCreatedAtDesc(String transactionReference);

    List<FinancialRefundOperationEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);
}

