package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {
    List<SubscriptionEntity> findBySubscriberType(PlanAudience subscriberType);
    List<SubscriptionEntity> findByStatus(SubscriptionStatus status);
    List<SubscriptionEntity> findByCompanyId(Long companyId);
    List<SubscriptionEntity> findByUserId(Long userId);
    Optional<SubscriptionEntity> findByCompanyIdAndStatus(Long companyId, SubscriptionStatus status);
    Optional<SubscriptionEntity> findByUserIdAndStatus(Long userId, SubscriptionStatus status);
    long countByStatus(SubscriptionStatus status);

    List<SubscriptionEntity> findByNextBillingDateBeforeAndStatusIn(java.time.LocalDateTime cutoff, List<SubscriptionStatus> statuses);

    long countByNextBillingDateBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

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

    @Query("SELECT COALESCE(SUM(s.currentPrice), 0) FROM SubscriptionEntity s WHERE s.status = 'ACTIVE'")
    BigDecimal calculateMRR();
}
