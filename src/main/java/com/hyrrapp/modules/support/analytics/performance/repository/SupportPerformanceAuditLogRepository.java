package com.hyrrapp.modules.support.analytics.performance.repository;

import com.hyrrapp.modules.support.analytics.performance.entity.SupportPerformanceAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportPerformanceAuditLogRepository extends JpaRepository<SupportPerformanceAuditLogEntity, Long> {
    List<SupportPerformanceAuditLogEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<SupportPerformanceAuditLogEntity> findByDimensionOrderByCreatedAtDesc(String dimension);
}

