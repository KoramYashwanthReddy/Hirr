package com.hyrrapp.notification.tenantconfig.repository;

import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationTenantConfigurationAuditRepository extends JpaRepository<NotificationTenantConfigurationAuditEntity, Long> {

    List<NotificationTenantConfigurationAuditEntity> findByTenantIdOrderByTimestampDesc(Long tenantId);

    Page<NotificationTenantConfigurationAuditEntity> findByTenantId(Long tenantId, Pageable pageable);
}

