package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationTemplateVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportNotificationTemplateVersionRepository")
public interface NotificationTemplateVersionRepository extends JpaRepository<NotificationTemplateVersionEntity, String> {
    List<NotificationTemplateVersionEntity> findByTemplateIdOrderByVersionNumberDesc(String templateId);
    Optional<NotificationTemplateVersionEntity> findByTemplateIdAndVersionNumber(String templateId, Integer versionNumber);
}

