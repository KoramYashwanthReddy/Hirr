package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.AdoptionMetricSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdoptionMetricSnapshotRepository extends JpaRepository<AdoptionMetricSnapshotEntity, Long> {

    Optional<AdoptionMetricSnapshotEntity> findBySnapshotId(String snapshotId);

    List<AdoptionMetricSnapshotEntity> findByCompanyIdOrderByCalculatedAtDesc(Long companyId);

    List<AdoptionMetricSnapshotEntity> findByCompanyIdAndMetricKeyOrderByCalculatedAtDesc(Long companyId, String metricKey);
}

