package com.hyrrapp.modules.billing.exception.repository;

import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionEntity;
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
public interface SubscriptionExceptionRepository extends JpaRepository<SubscriptionExceptionEntity, Long> {

    Optional<SubscriptionExceptionEntity> findByExceptionNumber(String exceptionNumber);

    List<SubscriptionExceptionEntity> findByCompanyId(Long companyId);

    List<SubscriptionExceptionEntity> findByCompanyIdAndStatus(Long companyId, SubscriptionExceptionStatus status);

    Page<SubscriptionExceptionEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<SubscriptionExceptionEntity> findByCompanyIdAndStatus(Long companyId, SubscriptionExceptionStatus status, Pageable pageable);

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.companyId = :companyId " +
           "AND e.status = 'ACTIVE' " +
           "AND e.effectiveFrom <= :evalTime " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo >= :evalTime)")
    List<SubscriptionExceptionEntity> findActiveEffectiveExceptions(
            @Param("companyId") Long companyId,
            @Param("evalTime") LocalDateTime evalTime
    );

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.companyId = :companyId " +
           "AND e.exceptionType = :exceptionType " +
           "AND e.status = 'ACTIVE' " +
           "AND e.effectiveFrom <= :evalTime " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo >= :evalTime)")
    List<SubscriptionExceptionEntity> findActiveEffectiveByType(
            @Param("companyId") Long companyId,
            @Param("exceptionType") SubscriptionExceptionType exceptionType,
            @Param("evalTime") LocalDateTime evalTime
    );

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.companyId = :companyId " +
           "AND e.subscriptionId = :subscriptionId " +
           "AND e.status = 'ACTIVE' " +
           "AND e.effectiveFrom <= :evalTime " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo >= :evalTime)")
    List<SubscriptionExceptionEntity> findActiveEffectiveBySubscription(
            @Param("companyId") Long companyId,
            @Param("subscriptionId") Long subscriptionId,
            @Param("evalTime") LocalDateTime evalTime
    );

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.companyId = :companyId " +
           "AND e.targetFeatureCode = :featureCode " +
           "AND e.status = 'ACTIVE' " +
           "AND e.effectiveFrom <= :evalTime " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo >= :evalTime)")
    List<SubscriptionExceptionEntity> findActiveFeatureGrants(
            @Param("companyId") Long companyId,
            @Param("featureCode") String featureCode,
            @Param("evalTime") LocalDateTime evalTime
    );

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.companyId = :companyId " +
           "AND e.targetMetricKey = :metricKey " +
           "AND e.status = 'ACTIVE' " +
           "AND e.effectiveFrom <= :evalTime " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo >= :evalTime)")
    List<SubscriptionExceptionEntity> findActiveQuotaExceptions(
            @Param("companyId") Long companyId,
            @Param("metricKey") String metricKey,
            @Param("evalTime") LocalDateTime evalTime
    );

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.status = 'SCHEDULED' AND e.effectiveFrom <= :evalTime")
    List<SubscriptionExceptionEntity> findScheduledReadyToActivate(@Param("evalTime") LocalDateTime evalTime);

    @Query("SELECT e FROM SubscriptionExceptionEntity e WHERE e.status = 'ACTIVE' AND e.effectiveTo IS NOT NULL AND e.effectiveTo <= :evalTime")
    List<SubscriptionExceptionEntity> findActiveExpired(@Param("evalTime") LocalDateTime evalTime);

    long countByStatus(SubscriptionExceptionStatus status);

    long countByCategory(SubscriptionExceptionCategory category);
}
