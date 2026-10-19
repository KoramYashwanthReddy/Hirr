package com.hyrrapp.modules.billing.usage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OveragePolicyRepository extends JpaRepository<OveragePolicyEntity, Long> {

    @Query("SELECT p FROM OveragePolicyEntity p WHERE p.billingAccountId = :billingAccountId " +
            "AND p.metricKey = :metricKey AND p.status = 'ACTIVE'")
    Optional<OveragePolicyEntity> findAccountOverride(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey
    );

    @Query("SELECT p FROM OveragePolicyEntity p WHERE p.planId = :planId " +
            "AND p.metricKey = :metricKey AND p.billingAccountId IS NULL AND p.status = 'ACTIVE'")
    Optional<OveragePolicyEntity> findPlanPolicy(
            @Param("planId") Long planId,
            @Param("metricKey") String metricKey
    );

    @Query("SELECT p FROM OveragePolicyEntity p WHERE p.metricKey = :metricKey " +
            "AND p.planId IS NULL AND p.billingAccountId IS NULL AND p.status = 'ACTIVE'")
    Optional<OveragePolicyEntity> findDefaultPolicy(@Param("metricKey") String metricKey);

    List<OveragePolicyEntity> findByMetricKeyAndStatus(String metricKey, String status);

    Page<OveragePolicyEntity> findByStatus(String status, Pageable pageable);
}
