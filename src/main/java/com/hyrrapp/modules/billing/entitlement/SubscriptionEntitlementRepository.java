package com.hyrrapp.modules.billing.entitlement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionEntitlementRepository extends JpaRepository<SubscriptionEntitlementEntity, Long> {

    List<SubscriptionEntitlementEntity> findBySubscriptionIdAndStatus(Long subscriptionId, EntitlementStatus status);

    List<SubscriptionEntitlementEntity> findBySubscriptionId(Long subscriptionId);

    List<SubscriptionEntitlementEntity> findByBillingAccountIdAndStatus(Long billingAccountId, EntitlementStatus status);

    Optional<SubscriptionEntitlementEntity> findBySubscriptionIdAndFeatureCodeAndSource(
            Long subscriptionId, String featureCode, EntitlementSource source
    );

    @Query("SELECT e FROM SubscriptionEntitlementEntity e " +
           "WHERE e.billingAccountId = :accountId " +
           "AND e.status = :status " +
           "AND e.effectiveFrom <= :now " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo > :now)")
    List<SubscriptionEntitlementEntity> findCurrentlyEffective(
            @Param("accountId") Long accountId,
            @Param("status") EntitlementStatus status,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT e FROM SubscriptionEntitlementEntity e " +
           "WHERE e.billingAccountId = :accountId " +
           "AND e.featureCode = :featureCode " +
           "AND e.status = :status " +
           "AND e.effectiveFrom <= :now " +
           "AND (e.effectiveTo IS NULL OR e.effectiveTo > :now)")
    List<SubscriptionEntitlementEntity> findCurrentlyEffectiveByFeature(
            @Param("accountId") Long accountId,
            @Param("featureCode") String featureCode,
            @Param("status") EntitlementStatus status,
            @Param("now") LocalDateTime now
    );

    void deleteBySubscriptionId(Long subscriptionId);
}
