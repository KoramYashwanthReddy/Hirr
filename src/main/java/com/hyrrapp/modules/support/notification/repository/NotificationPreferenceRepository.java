package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationPreferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportNotificationPreferenceRepository")
public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreferenceEntity, String> {
    List<NotificationPreferenceEntity> findByUserId(Long userId);
    Optional<NotificationPreferenceEntity> findByUserIdAndCategory(Long userId, String category);
}

