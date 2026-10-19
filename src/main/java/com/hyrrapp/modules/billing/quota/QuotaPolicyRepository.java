package com.hyrrapp.modules.billing.quota;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuotaPolicyRepository extends JpaRepository<QuotaPolicyEntity, Long> {

    @Query("SELECT p FROM QuotaPolicyEntity p WHERE p.billingAccountId = :billingAccountId AND p.metricKey = :metricKey AND p.status = 'ACTIVE'")
    Optional<QuotaPolicyEntity> findAccountOverride(
            @Param("billingAccountId") Long billingAccountId,
            @Param("metricKey") String metricKey
    );

    @Query("SELECT p FROM QuotaPolicyEntity p WHERE p.planId = :planId AND p.metricKey = :metricKey AND p.billingAccountId IS NULL AND p.status = 'ACTIVE'")
    Optional<QuotaPolicyEntity> findPlanPolicy(
            @Param("planId") Long planId,
            @Param("metricKey") String metricKey
    );

    @Query("SELECT p FROM QuotaPolicyEntity p WHERE p.metricKey = :metricKey AND p.planId IS NULL AND p.billingAccountId IS NULL AND p.status = 'ACTIVE'")
    Optional<QuotaPolicyEntity> findDefaultPolicy(@Param("metricKey") String metricKey);

    List<QuotaPolicyEntity> findByStatus(QuotaPolicyStatus status);

    List<QuotaPolicyEntity> findByMetricKey(String metricKey);

    Page<QuotaPolicyEntity> findAll(Pageable pageable);
}
