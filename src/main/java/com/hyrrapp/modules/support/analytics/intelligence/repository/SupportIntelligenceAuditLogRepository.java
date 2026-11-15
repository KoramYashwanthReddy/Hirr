package com.hyrrapp.modules.support.analytics.intelligence.repository;

import com.hyrrapp.modules.support.analytics.intelligence.entity.SupportIntelligenceAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportIntelligenceAuditLogRepository extends JpaRepository<SupportIntelligenceAuditLogEntity, Long> {
    List<SupportIntelligenceAuditLogEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<SupportIntelligenceAuditLogEntity> findByDomainOrderByCreatedAtDesc(String domain);
}

