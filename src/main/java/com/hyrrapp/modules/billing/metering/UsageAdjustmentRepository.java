package com.hyrrapp.modules.billing.metering;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface UsageAdjustmentRepository extends JpaRepository<UsageAdjustmentEntity, Long> {

    List<UsageAdjustmentEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    List<UsageAdjustmentEntity> findByOriginalRecordId(Long originalRecordId);

    @Query("SELECT COALESCE(SUM(a.adjustmentQuantity), 0) FROM UsageAdjustmentEntity a " +
           "WHERE a.billingAccountId = :accountId AND a.metricKey = :metricKey " +
           "AND a.createdAt >= :start AND a.createdAt < :end " +
           "AND a.status = :status")
    BigDecimal sumAdjustmentForPeriod(
            @Param("accountId") Long accountId,
            @Param("metricKey") String metricKey,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("status") UsageAdjustmentStatus status
    );
}
