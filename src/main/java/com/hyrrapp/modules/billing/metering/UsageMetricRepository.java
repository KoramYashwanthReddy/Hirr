package com.hyrrapp.modules.billing.metering;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsageMetricRepository extends JpaRepository<UsageMetricEntity, Long> {

    Optional<UsageMetricEntity> findByMetricKey(String metricKey);

    boolean existsByMetricKey(String metricKey);

    List<UsageMetricEntity> findByStatus(UsageMetricStatus status);
}
