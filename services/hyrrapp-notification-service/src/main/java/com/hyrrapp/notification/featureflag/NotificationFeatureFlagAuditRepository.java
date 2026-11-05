package com.hyrrapp.notification.featureflag;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationFeatureFlagAuditRepository extends JpaRepository<NotificationFeatureFlagAuditEntity, Long> {

    List<NotificationFeatureFlagAuditEntity> findByFlagKeyOrderByTimestampDesc(String flagKey);

    Page<NotificationFeatureFlagAuditEntity> findByFlagKeyOrderByTimestampDesc(String flagKey, Pageable pageable);

    List<NotificationFeatureFlagAuditEntity> findByTenantIdOrderByTimestampDesc(Long tenantId);
}

