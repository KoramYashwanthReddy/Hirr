package com.hyrrapp.common.performance.repository;

import com.hyrrapp.common.performance.entity.SupportPerformanceBenchmarkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPerformanceBenchmarkRepository extends JpaRepository<SupportPerformanceBenchmarkEntity, Long> {
    Optional<SupportPerformanceBenchmarkEntity> findByBenchmarkId(String benchmarkId);
    List<SupportPerformanceBenchmarkEntity> findTop50ByOrderByCreatedAtDesc();
    List<SupportPerformanceBenchmarkEntity> findByWorkloadProfileOrderByCreatedAtDesc(String workloadProfile);
    boolean existsByBenchmarkId(String benchmarkId);
}

