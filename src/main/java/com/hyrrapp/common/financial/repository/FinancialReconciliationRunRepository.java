package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialReconciliationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialReconciliationRunRepository extends JpaRepository<FinancialReconciliationRunEntity, Long> {

    Optional<FinancialReconciliationRunEntity> findByRunReference(String runReference);

    List<FinancialReconciliationRunEntity> findAllByOrderByCreatedAtDesc();
}

