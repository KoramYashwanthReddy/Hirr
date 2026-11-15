package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialReconciliationRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialReconciliationRecordRepository extends JpaRepository<FinancialReconciliationRecordEntity, Long> {

    Optional<FinancialReconciliationRecordEntity> findByRecordId(String recordId);

    List<FinancialReconciliationRecordEntity> findByRunReferenceOrderByCreatedAtDesc(String runReference);

    List<FinancialReconciliationRecordEntity> findByOutcome(String outcome);

    List<FinancialReconciliationRecordEntity> findAllByOrderByCreatedAtDesc();

    long countByOutcome(String outcome);

    long countByResolutionStatus(String resolutionStatus);
}

