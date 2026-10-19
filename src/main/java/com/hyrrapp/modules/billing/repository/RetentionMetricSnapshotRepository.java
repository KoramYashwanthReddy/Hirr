package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.RetentionMetricSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RetentionMetricSnapshotRepository extends JpaRepository<RetentionMetricSnapshotEntity, Long> {

    Optional<RetentionMetricSnapshotEntity> findBySnapshotDateAndPeriodTypeAndCohortType(
            LocalDate snapshotDate, String periodType, String cohortType);

    List<RetentionMetricSnapshotEntity> findByCohortTypeOrderBySnapshotDateDesc(String cohortType);

    List<RetentionMetricSnapshotEntity> findTop12ByOrderBySnapshotDateDesc();

    List<RetentionMetricSnapshotEntity> findBySnapshotDateBetweenOrderBySnapshotDateAsc(
            LocalDate startDate, LocalDate endDate);
}
