package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanPriceHistoryEntity;
import com.hyrrapp.modules.billing.entity.PriceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PlanPriceHistoryRepository extends JpaRepository<PlanPriceHistoryEntity, Long> {

    List<PlanPriceHistoryEntity> findByPlanIdOrderByEffectiveStartDateDesc(Long planId);

    List<PlanPriceHistoryEntity> findByPlanCodeOrderByEffectiveStartDateDesc(String planCode);

    List<PlanPriceHistoryEntity> findByPlanIdAndStatus(Long planId, PriceStatus status);

    @Query("SELECT p FROM PlanPriceHistoryEntity p WHERE p.planId = :planId AND p.status = :status AND p.currency = :currency AND p.billingInterval = :interval AND p.effectiveStartDate <= :evaluationTime AND (p.effectiveEndDate IS NULL OR p.effectiveEndDate > :evaluationTime) ORDER BY p.effectiveStartDate DESC")
    List<PlanPriceHistoryEntity> findEffectivePrices(
            @Param("planId") Long planId,
            @Param("status") PriceStatus status,
            @Param("currency") String currency,
            @Param("interval") BillingInterval interval,
            @Param("evaluationTime") LocalDateTime evaluationTime);

    @Query("SELECT p FROM PlanPriceHistoryEntity p WHERE p.planCode = :planCode AND p.status = :status AND p.currency = :currency AND p.billingInterval = :interval AND p.effectiveStartDate <= :evaluationTime AND (p.effectiveEndDate IS NULL OR p.effectiveEndDate > :evaluationTime) ORDER BY p.effectiveStartDate DESC")
    List<PlanPriceHistoryEntity> findEffectivePricesByCode(
            @Param("planCode") String planCode,
            @Param("status") PriceStatus status,
            @Param("currency") String currency,
            @Param("interval") BillingInterval interval,
            @Param("evaluationTime") LocalDateTime evaluationTime);

    Optional<PlanPriceHistoryEntity> findFirstByPlanIdAndStatusOrderByEffectiveStartDateDesc(Long planId, PriceStatus status);

    List<PlanPriceHistoryEntity> findByStatusAndEffectiveStartDateLessThanEqual(PriceStatus status, LocalDateTime now);
}
