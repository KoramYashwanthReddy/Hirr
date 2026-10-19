package com.hyrrapp.modules.billing.metering;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsageRecordRepository extends JpaRepository<UsageRecordEntity, Long> {

    Optional<UsageRecordEntity> findByBillingAccountIdAndMetricKeyAndIdempotencyKey(
            Long billingAccountId, String metricKey, String idempotencyKey
    );

    Optional<UsageRecordEntity> findByIdempotencyKey(String idempotencyKey);

    List<UsageRecordEntity> findByBillingAccountIdAndMetricKeyAndEventTimestampBetweenAndStatus(
            Long billingAccountId, String metricKey, LocalDateTime start, LocalDateTime end, UsageRecordStatus status
    );

    Page<UsageRecordEntity> findByBillingAccountIdOrderByEventTimestampDesc(Long billingAccountId, Pageable pageable);

    Page<UsageRecordEntity> findByBillingAccountIdAndMetricKeyOrderByEventTimestampDesc(
            Long billingAccountId, String metricKey, Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(r.quantity), 0) FROM UsageRecordEntity r " +
           "WHERE r.billingAccountId = :accountId AND r.metricKey = :metricKey " +
           "AND r.eventTimestamp >= :start AND r.eventTimestamp < :end " +
           "AND r.status = :status")
    BigDecimal sumQuantityForPeriod(
            @Param("accountId") Long accountId,
            @Param("metricKey") String metricKey,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") UsageRecordStatus status
    );

    @Query("SELECT COALESCE(MAX(r.quantity), 0) FROM UsageRecordEntity r " +
           "WHERE r.billingAccountId = :accountId AND r.metricKey = :metricKey " +
           "AND r.eventTimestamp >= :start AND r.eventTimestamp < :end " +
           "AND r.status = :status")
    BigDecimal maxQuantityForPeriod(
            @Param("accountId") Long accountId,
            @Param("metricKey") String metricKey,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") UsageRecordStatus status
    );

    @Query("SELECT COUNT(r) FROM UsageRecordEntity r " +
           "WHERE r.billingAccountId = :accountId AND r.metricKey = :metricKey " +
           "AND r.eventTimestamp >= :start AND r.eventTimestamp < :end " +
           "AND r.status = :status")
    long countEventsForPeriod(
            @Param("accountId") Long accountId,
            @Param("metricKey") String metricKey,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") UsageRecordStatus status
    );

    @Query("SELECT COUNT(DISTINCT r.resourceId) FROM UsageRecordEntity r " +
           "WHERE r.billingAccountId = :accountId AND r.metricKey = :metricKey " +
           "AND r.eventTimestamp >= :start AND r.eventTimestamp < :end " +
           "AND r.status = :status AND r.resourceId IS NOT NULL")
    long countDistinctResourcesForPeriod(
            @Param("accountId") Long accountId,
            @Param("metricKey") String metricKey,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") UsageRecordStatus status
    );

    Optional<UsageRecordEntity> findFirstByBillingAccountIdAndMetricKeyAndStatusOrderByEventTimestampDesc(
            Long billingAccountId, String metricKey, UsageRecordStatus status
    );

    long countByMetricKey(String metricKey);
}
