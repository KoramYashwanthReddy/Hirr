package com.hyrrapp.modules.billing.usage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsageOverageRepository extends JpaRepository<UsageOverageEntity, Long> {

    Optional<UsageOverageEntity> findByPeriodSummaryId(Long periodSummaryId);

    Page<UsageOverageEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    List<UsageOverageEntity> findByBillingAccountIdAndStatus(Long billingAccountId, OverageStatus status);

    Page<UsageOverageEntity> findByStatus(OverageStatus status, Pageable pageable);

    List<UsageOverageEntity> findByStatus(OverageStatus status);
}
