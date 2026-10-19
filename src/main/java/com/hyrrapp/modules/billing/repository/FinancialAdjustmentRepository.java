package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.FinancialAdjustmentEntity;
import com.hyrrapp.modules.billing.entity.FinancialAdjustmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialAdjustmentRepository extends JpaRepository<FinancialAdjustmentEntity, Long> {

    Optional<FinancialAdjustmentEntity> findByAdjustmentReference(String adjustmentReference);

    List<FinancialAdjustmentEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    Page<FinancialAdjustmentEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId, Pageable pageable);

    List<FinancialAdjustmentEntity> findByStatus(FinancialAdjustmentStatus status);

    Page<FinancialAdjustmentEntity> findByStatus(FinancialAdjustmentStatus status, Pageable pageable);
}
