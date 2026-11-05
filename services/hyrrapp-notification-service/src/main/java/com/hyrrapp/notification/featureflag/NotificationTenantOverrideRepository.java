package com.hyrrapp.notification.featureflag;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationTenantOverrideRepository extends JpaRepository<NotificationTenantOverrideEntity, Long> {

    Optional<NotificationTenantOverrideEntity> findByFlagKeyAndTenantId(String flagKey, Long tenantId);

    List<NotificationTenantOverrideEntity> findByFlagKey(String flagKey);

    List<NotificationTenantOverrideEntity> findByTenantId(Long tenantId);

    void deleteByFlagKeyAndTenantId(String flagKey, Long tenantId);
}

