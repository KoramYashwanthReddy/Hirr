package com.hyrrapp.modules.billing.entitlement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface EntitlementOverrideRepository extends JpaRepository<EntitlementOverrideEntity, Long> {

    List<EntitlementOverrideEntity> findByBillingAccountIdAndStatus(Long billingAccountId, EntitlementStatus status);

    List<EntitlementOverrideEntity> findByBillingAccountId(Long billingAccountId);

    @Query("SELECT o FROM EntitlementOverrideEntity o " +
           "WHERE o.billingAccountId = :accountId " +
           "AND o.status = :status " +
           "AND o.effectiveFrom <= :now " +
           "AND (o.effectiveTo IS NULL OR o.effectiveTo > :now)")
    List<EntitlementOverrideEntity> findCurrentlyEffective(
            @Param("accountId") Long accountId,
            @Param("status") EntitlementStatus status,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT o FROM EntitlementOverrideEntity o " +
           "WHERE o.billingAccountId = :accountId " +
           "AND o.featureCode = :featureCode " +
           "AND o.status = :status " +
           "AND o.effectiveFrom <= :now " +
           "AND (o.effectiveTo IS NULL OR o.effectiveTo > :now)")
    List<EntitlementOverrideEntity> findCurrentlyEffectiveByFeature(
            @Param("accountId") Long accountId,
            @Param("featureCode") String featureCode,
            @Param("status") EntitlementStatus status,
            @Param("now") LocalDateTime now
    );
}
