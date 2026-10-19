package com.hyrrapp.modules.billing.usage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsageRolloverRepository extends JpaRepository<UsageRolloverEntity, Long> {

    Optional<UsageRolloverEntity> findByBillingAccountIdAndMetricKeyAndSourcePeriodStartAndSourcePeriodEnd(
            Long billingAccountId, String metricKey, LocalDateTime start, LocalDateTime end
    );

    @Query("SELECT r FROM UsageRolloverEntity r WHERE r.billingAccountId = :billingAccountId " +
            "AND r.metricKey = :metricKey AND r.status = 'ACTIVE' AND r.expiresAt > :now " +
            "ORDER BY r.expiresAt ASC")
    List<UsageRolloverEntity> findActiveRollovers(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey,
            @Param("now") LocalDateTime now
    );

    List<UsageRolloverEntity> findByBillingAccountId(Long billingAccountId);

    Page<UsageRolloverEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    @Query("SELECT r FROM UsageRolloverEntity r WHERE r.status = 'ACTIVE' AND r.expiresAt <= :now")
    List<UsageRolloverEntity> findExpiredActiveRollovers(@Param("now") LocalDateTime now);
}
