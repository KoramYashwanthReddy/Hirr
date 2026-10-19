package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxCalculationRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxCalculationRecordRepository extends JpaRepository<TaxCalculationRecordEntity, Long> {

    Optional<TaxCalculationRecordEntity> findByCalculationReference(String calculationReference);

    List<TaxCalculationRecordEntity> findByBillingAccountIdOrderByCalculatedAtDesc(Long billingAccountId);

    List<TaxCalculationRecordEntity> findByContextTypeAndContextReferenceId(String contextType, String contextReferenceId);
}
