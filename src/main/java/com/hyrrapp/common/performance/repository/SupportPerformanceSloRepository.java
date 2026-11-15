package com.hyrrapp.common.performance.repository;

import com.hyrrapp.common.performance.entity.SupportPerformanceSloEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPerformanceSloRepository extends JpaRepository<SupportPerformanceSloEntity, Long> {
    Optional<SupportPerformanceSloEntity> findBySloId(String sloId);
    List<SupportPerformanceSloEntity> findByEnabledTrue();
    List<SupportPerformanceSloEntity> findByOperationCategory(String operationCategory);
    boolean existsBySloId(String sloId);
}

