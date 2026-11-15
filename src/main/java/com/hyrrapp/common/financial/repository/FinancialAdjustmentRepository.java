package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialAdjustmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("commonFinancialAdjustmentRepository")
public interface FinancialAdjustmentRepository extends JpaRepository<FinancialAdjustmentEntity, Long> {

    Optional<FinancialAdjustmentEntity> findByAdjustmentReference(String adjustmentReference);

    List<FinancialAdjustmentEntity> findByTransactionReferenceOrderByCreatedAtDesc(String transactionReference);

    List<FinancialAdjustmentEntity> findAllByOrderByCreatedAtDesc();
}

