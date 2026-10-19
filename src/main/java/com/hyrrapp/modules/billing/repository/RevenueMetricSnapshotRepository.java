package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.RevenueMetricSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RevenueMetricSnapshotRepository extends JpaRepository<RevenueMetricSnapshotEntity, Long> {

    Optional<RevenueMetricSnapshotEntity> findBySnapshotDateAndPeriodTypeAndCurrency(LocalDate snapshotDate, String periodType, String currency);

    List<RevenueMetricSnapshotEntity> findByCurrencyAndSnapshotDateBetweenOrderBySnapshotDateAsc(String currency, LocalDate startDate, LocalDate endDate);

    List<RevenueMetricSnapshotEntity> findTop30ByCurrencyOrderBySnapshotDateDesc(String currency);

    List<RevenueMetricSnapshotEntity> findAllByOrderBySnapshotDateDesc();
}
