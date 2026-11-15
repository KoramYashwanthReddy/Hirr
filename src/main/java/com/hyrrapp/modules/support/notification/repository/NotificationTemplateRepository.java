package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportNotificationTemplateRepository")
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplateEntity, String> {
    Optional<NotificationTemplateEntity> findByTemplateKey(String templateKey);
    List<NotificationTemplateEntity> findByCategory(String category);
    List<NotificationTemplateEntity> findByStatus(String status);
}

