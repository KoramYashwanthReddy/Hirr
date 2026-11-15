package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportNotificationAuditEventRepository")
public interface NotificationAuditEventRepository extends JpaRepository<NotificationAuditEventEntity, String> {
    List<NotificationAuditEventEntity> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, String targetId);
    List<NotificationAuditEventEntity> findTop50ByOrderByCreatedAtDesc();
}

