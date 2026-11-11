package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {

    List<SubscriptionEntity> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);

    interface GlobalSearchProjection {
        Long getId();
        SubscriptionStatus getStatus();
        String getPlanName();
        String getCompanyName();
        Long getCompanyId();
        Long getUserId();
    }

    @Query(value = "SELECT s.id AS id, s.status AS status, p.name AS \"planName\", c.name AS \"companyName\", " +
            "s.company_id AS \"companyId\", s.user_id AS \"userId\" FROM billing_subscriptions s " +
            "LEFT JOIN billing_subscription_plans p ON p.id = s.plan_id " +
            "LEFT JOIN companies c ON c.id = s.company_id " +
            "WHERE (:query = '' OR CAST(s.id AS TEXT) ILIKE CONCAT('%', :query, '%') " +
            "OR CAST(s.status AS TEXT) ILIKE CONCAT('%', :query, '%') " +
            "OR COALESCE(p.name, '') ILIKE CONCAT('%', :query, '%') " +
            "OR COALESCE(c.name, '') ILIKE CONCAT('%', :query, '%') " +
            "OR CAST(s.company_id AS TEXT) ILIKE CONCAT('%', :query, '%') " +
            "OR CAST(s.user_id AS TEXT) ILIKE CONCAT('%', :query, '%')) ORDER BY s.id ASC",
            nativeQuery = true)
    List<GlobalSearchProjection> searchGlobalSubscriptions(
            @Param("query") String query, org.springframework.data.domain.Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SubscriptionEntity s WHERE s.id = :id")
    Optional<SubscriptionEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SubscriptionEntity s WHERE s.companyId = :companyId AND s.status = 'ACTIVE'")
    Optional<SubscriptionEntity> findActiveByCompanyIdForUpdate(@Param("companyId") Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SubscriptionEntity s WHERE s.userId = :userId AND s.status = 'ACTIVE'")
    Optional<SubscriptionEntity> findActiveByUserIdForUpdate(@Param("userId") Long userId);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.companyId = :companyId AND s.status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD') ORDER BY s.updatedAt DESC, s.id DESC")
    List<SubscriptionEntity> findActiveSubscriptionsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.userId = :userId AND s.status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD') ORDER BY s.updatedAt DESC, s.id DESC")
    List<SubscriptionEntity> findActiveSubscriptionsByUserId(@Param("userId") Long userId);

    @Query("SELECT s.companyId FROM SubscriptionEntity s WHERE s.companyId IS NOT NULL AND s.status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD') GROUP BY s.companyId HAVING COUNT(s) > 1")
    List<Long> findCompanyIdsWithDuplicateActiveSubscriptions();

    @Query("SELECT s.userId FROM SubscriptionEntity s WHERE s.userId IS NOT NULL AND s.status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD') GROUP BY s.userId HAVING COUNT(s) > 1")
    List<Long> findUserIdsWithDuplicateActiveSubscriptions();

    List<SubscriptionEntity> findBySubscriberType(PlanAudience subscriberType);
    List<SubscriptionEntity> findByStatus(SubscriptionStatus status);
    List<SubscriptionEntity> findByStatusAndIdGreaterThanOrderByIdAsc(SubscriptionStatus status, Long id, Pageable pageable);
    List<SubscriptionEntity> findByStatusIn(List<SubscriptionStatus> statuses);
    List<SubscriptionEntity> findByCompanyId(Long companyId);
    List<SubscriptionEntity> findByUserId(Long userId);
    List<SubscriptionEntity> findByBillingAccountId(Long billingAccountId);
    long countByBillingAccountId(Long billingAccountId);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.billingAccountId = :billingAccountId AND s.status = 'ACTIVE' ORDER BY s.id DESC")
    Optional<SubscriptionEntity> findActiveByBillingAccountId(@org.springframework.data.repository.query.Param("billingAccountId") Long billingAccountId);

    Optional<SubscriptionEntity> findByCompanyIdAndStatus(Long companyId, SubscriptionStatus status);
    Optional<SubscriptionEntity> findByUserIdAndStatus(Long userId, SubscriptionStatus status);
    Optional<SubscriptionEntity> findByProviderSubscriptionId(String providerSubscriptionId);
    Optional<SubscriptionEntity> findByRecurringMandateId(String recurringMandateId);
    long countByStatus(SubscriptionStatus status);

    List<SubscriptionEntity> findByNextBillingDateBeforeAndStatusIn(java.time.LocalDateTime cutoff, List<SubscriptionStatus> statuses);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.nextBillingDate < :cutoff AND s.status IN :statuses AND s.id > :afterId ORDER BY s.id ASC")
    List<SubscriptionEntity> findDueRenewalSweepBatch(
            @org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff,
            @org.springframework.data.repository.query.Param("statuses") List<SubscriptionStatus> statuses,
            @org.springframework.data.repository.query.Param("afterId") Long afterId,
            org.springframework.data.domain.Pageable pageable
    );

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.status IN :statuses AND s.nextBillingDate <= :cutoff AND s.autoRenew = true ORDER BY s.nextBillingDate ASC")
    org.springframework.data.domain.Page<SubscriptionEntity> findDueRenewals(
            @org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff,
            @org.springframework.data.repository.query.Param("statuses") List<SubscriptionStatus> statuses,
            org.springframework.data.domain.Pageable pageable
    );

    long countByNextBillingDateBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.status = 'CANCEL_SCHEDULED' AND ((s.scheduledCancellationAt IS NOT NULL AND s.scheduledCancellationAt <= :now) OR (s.currentPeriodEnd IS NOT NULL AND s.currentPeriodEnd <= :now) OR (s.nextBillingDate IS NOT NULL AND s.nextBillingDate <= :now))")
    List<SubscriptionEntity> findDueScheduledCancellations(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.status IN ('IN_GRACE_PERIOD', 'PAST_DUE') AND s.gracePeriodEndDate IS NOT NULL AND s.gracePeriodEndDate <= :now")
    List<SubscriptionEntity> findDueGracePeriodExpirations(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    @Query("SELECT s FROM SubscriptionEntity s WHERE s.status = 'ACTIVE' AND s.autoRenew = false AND ((s.currentPeriodEnd IS NOT NULL AND s.currentPeriodEnd <= :now) OR (s.nextBillingDate IS NOT NULL AND s.nextBillingDate <= :now))")
    List<SubscriptionEntity> findDueNonRenewingExpirations(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    @Query("SELECT COUNT(s) FROM SubscriptionEntity s WHERE s.createdAt BETWEEN :startDate AND :endDate")
    long countNewSubscriptionsBetween(@org.springframework.data.repository.query.Param("startDate") java.time.LocalDateTime startDate, @org.springframework.data.repository.query.Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT COUNT(s) FROM SubscriptionEntity s WHERE s.status IN ('CANCELED', 'EXPIRED') AND s.updatedAt BETWEEN :startDate AND :endDate")
    long countCanceledSubscriptionsBetween(@org.springframework.data.repository.query.Param("startDate") java.time.LocalDateTime startDate, @org.springframework.data.repository.query.Param("endDate") java.time.LocalDateTime endDate);

    @Query("SELECT s.planId, COUNT(s) FROM SubscriptionEntity s WHERE s.status = 'ACTIVE' GROUP BY s.planId")
    List<Object[]> countActiveSubscriptionsByPlan();

    @Query("SELECT s.subscriberType, COUNT(s) FROM SubscriptionEntity s WHERE s.status = 'ACTIVE' GROUP BY s.subscriberType")
    List<Object[]> countActiveSubscriptionsByAudience();

    List<SubscriptionEntity> findByCreatedAtBetweenOrderByCreatedAtAsc(java.time.LocalDateTime startDate, java.time.LocalDateTime endDate);

    @Query("SELECT s FROM SubscriptionEntity s WHERE " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:subscriberType IS NULL OR s.subscriberType = :subscriberType)")
    List<SubscriptionEntity> filterSubscriptions(
            @org.springframework.data.repository.query.Param("status") SubscriptionStatus status,
            @org.springframework.data.repository.query.Param("subscriberType") PlanAudience subscriberType
    );

    @Query("SELECT s FROM SubscriptionEntity s WHERE " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:search IS NULL OR CAST(s.id AS string) LIKE %:search% OR CAST(s.companyId AS string) LIKE %:search% OR CAST(s.userId AS string) LIKE %:search%)")
    org.springframework.data.domain.Page<SubscriptionEntity> searchSubscriptions(
            @org.springframework.data.repository.query.Param("status") SubscriptionStatus status,
            @org.springframework.data.repository.query.Param("search") String search,
            org.springframework.data.domain.Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(s.currentPrice), 0) FROM SubscriptionEntity s WHERE s.status = 'ACTIVE'")
    BigDecimal calculateMRR();

    @Query("SELECT COUNT(s) FROM SubscriptionEntity s WHERE s.planId = :planId AND s.status IN ('ACTIVE', 'TRIALING', 'IN_GRACE_PERIOD', 'PAST_DUE')")
    long countActiveOrTrialingSubscriptionsByPlanId(@org.springframework.data.repository.query.Param("planId") Long planId);

    @Query("SELECT COUNT(s) FROM SubscriptionEntity s WHERE s.planVersionId = :planVersionId AND s.status IN ('ACTIVE', 'TRIALING', 'IN_GRACE_PERIOD', 'PAST_DUE')")
    long countActiveOrTrialingSubscriptionsByPlanVersionId(@org.springframework.data.repository.query.Param("planVersionId") Long planVersionId);
}
