package com.hyrrapp.notification.portability.repository;

import com.hyrrapp.notification.portability.entity.NotificationDataPortabilityAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationDataPortabilityAuditRepository extends JpaRepository<NotificationDataPortabilityAuditEntity, Long> {

    List<NotificationDataPortabilityAuditEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<NotificationDataPortabilityAuditEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<NotificationDataPortabilityAuditEntity> findAllByOrderByCreatedAtDesc();
}

