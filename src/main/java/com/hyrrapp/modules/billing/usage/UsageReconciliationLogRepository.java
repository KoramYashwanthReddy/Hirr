package com.hyrrapp.modules.billing.usage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UsageReconciliationLogRepository extends JpaRepository<UsageReconciliationLogEntity, Long> {

    Page<UsageReconciliationLogEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    List<UsageReconciliationLogEntity> findByBillingAccountIdAndStatus(Long billingAccountId, String status);

    Page<UsageReconciliationLogEntity> findByStatus(String status, Pageable pageable);

    long countByStatus(String status);
}
