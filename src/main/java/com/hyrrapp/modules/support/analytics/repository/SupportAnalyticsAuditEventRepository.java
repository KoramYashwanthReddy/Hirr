package com.hyrrapp.modules.support.analytics.repository;

import com.hyrrapp.modules.support.analytics.entity.SupportAnalyticsAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportAnalyticsAuditEventRepository extends JpaRepository<SupportAnalyticsAuditEventEntity, Long> {
    List<SupportAnalyticsAuditEventEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<SupportAnalyticsAuditEventEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

