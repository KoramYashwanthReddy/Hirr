package com.hyrrapp.modules.billing.renewal;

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
public interface SubscriptionRenewalRepository extends JpaRepository<SubscriptionRenewalEntity, Long> {

    Optional<SubscriptionRenewalEntity> findByRenewalOccurrenceRef(String renewalOccurrenceRef);

    Optional<SubscriptionRenewalEntity> findBySubscriptionIdAndPeriodStartAndPeriodEnd(
            Long subscriptionId, LocalDateTime periodStart, LocalDateTime periodEnd
    );

    List<SubscriptionRenewalEntity> findBySubscriptionIdOrderByScheduledRenewalTimeDesc(Long subscriptionId);

    List<SubscriptionRenewalEntity> findByBillingAccountIdOrderByScheduledRenewalTimeDesc(Long billingAccountId);

    Page<SubscriptionRenewalEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    Page<SubscriptionRenewalEntity> findByStatus(RenewalStatus status, Pageable pageable);

    @Query("SELECT r FROM SubscriptionRenewalEntity r WHERE " +
           "(r.status = 'SCHEDULED' AND r.scheduledRenewalTime <= :cutoff AND (r.lockedUntil IS NULL OR r.lockedUntil <= :now)) " +
           "OR (r.status = 'FAILED_RETRYABLE' AND r.nextRetryAt <= :cutoff AND (r.lockedUntil IS NULL OR r.lockedUntil <= :now)) " +
           "ORDER BY r.scheduledRenewalTime ASC")
    List<SubscriptionRenewalEntity> findDueRenewalsForExecution(
            @Param("cutoff") LocalDateTime cutoff,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT r FROM SubscriptionRenewalEntity r WHERE r.status = 'PROCESSING' AND r.lockedUntil <= :now")
    List<SubscriptionRenewalEntity> findAbandonedProcessingLeases(@Param("now") LocalDateTime now);

    long countByStatus(RenewalStatus status);

    @Query("SELECT r FROM SubscriptionRenewalEntity r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:subId IS NULL OR r.subscriptionId = :subId) AND " +
           "(:accountId IS NULL OR r.billingAccountId = :accountId) " +
           "ORDER BY r.createdAt DESC")
    Page<SubscriptionRenewalEntity> filterRenewals(
            @Param("status") RenewalStatus status,
            @Param("subId") Long subId,
            @Param("accountId") Long accountId,
            Pageable pageable
    );
}
