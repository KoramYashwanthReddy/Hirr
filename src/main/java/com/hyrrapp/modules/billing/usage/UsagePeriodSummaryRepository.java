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
public interface UsagePeriodSummaryRepository extends JpaRepository<UsagePeriodSummaryEntity, Long> {

    Optional<UsagePeriodSummaryEntity> findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(
            Long billingAccountId, String metricKey, LocalDateTime periodStart, LocalDateTime periodEnd
    );

    List<UsagePeriodSummaryEntity> findByBillingAccountIdAndStatus(Long billingAccountId, PeriodSummaryStatus status);

    Page<UsagePeriodSummaryEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    Page<UsagePeriodSummaryEntity> findByBillingAccountIdAndMetricKey(Long billingAccountId, String metricKey, Pageable pageable);

    List<UsagePeriodSummaryEntity> findByStatus(PeriodSummaryStatus status);

    @Query("SELECT s FROM UsagePeriodSummaryEntity s WHERE s.billingAccountId = :billingAccountId " +
            "AND s.metricKey = :metricKey AND s.periodStart <= :timestamp AND s.periodEnd > :timestamp")
    Optional<UsagePeriodSummaryEntity> findPeriodForTimestamp(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey,
            @Param("timestamp") LocalDateTime timestamp
    );

    @Query("SELECT s FROM UsagePeriodSummaryEntity s WHERE s.billingAccountId = :billingAccountId " +
            "AND s.metricKey = :metricKey AND s.periodEnd <= :timestamp AND s.status = 'CLOSED' " +
            "ORDER BY s.periodEnd DESC")
    List<UsagePeriodSummaryEntity> findLatestClosedPeriods(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey,
            Pageable pageable
    );
}
