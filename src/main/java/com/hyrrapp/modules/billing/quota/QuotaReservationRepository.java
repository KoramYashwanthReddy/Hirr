package com.hyrrapp.modules.billing.quota;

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
public interface QuotaReservationRepository extends JpaRepository<QuotaReservationEntity, Long> {

    Optional<QuotaReservationEntity> findByBillingAccountIdAndMetricKeyAndReservationKey(
            Long billingAccountId,
            String metricKey,
            String reservationKey
    );

    Optional<QuotaReservationEntity> findByReservationKey(String reservationKey);

    @Query("SELECT COALESCE(SUM(r.reservedQuantity), 0) FROM QuotaReservationEntity r " +
           "WHERE r.billingAccountId = :billingAccountId " +
           "AND r.metricKey = :metricKey " +
           "AND r.status = 'RESERVED' " +
           "AND r.expiresAt > :now")
    BigDecimal sumActiveReservationsForAccountAndMetric(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey,
            @Param("now") LocalDateTime now
    );

    List<QuotaReservationEntity> findByStatusAndExpiresAtBefore(
            QuotaReservationStatus status,
            LocalDateTime cutoff
    );

    Page<QuotaReservationEntity> findByBillingAccountIdOrderByCreatedAtDesc(
            Long billingAccountId,
            Pageable pageable
    );

    Page<QuotaReservationEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(QuotaReservationStatus status);
}
