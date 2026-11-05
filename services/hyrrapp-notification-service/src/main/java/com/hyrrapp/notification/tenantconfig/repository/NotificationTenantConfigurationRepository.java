package com.hyrrapp.notification.tenantconfig.repository;

import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationTenantConfigurationRepository extends JpaRepository<NotificationTenantConfigurationEntity, Long> {

    Optional<NotificationTenantConfigurationEntity> findByTenantId(Long tenantId);

    boolean existsByTenantId(Long tenantId);

    @org.springframework.transaction.annotation.Transactional
    void deleteByTenantId(Long tenantId);
}
