package com.hyrrapp.modules.support.notification.repository;

import com.hyrrapp.modules.support.notification.entity.NotificationPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository("supportNotificationPolicyRepository")
public interface NotificationPolicyRepository extends JpaRepository<NotificationPolicyEntity, String> {
    Optional<NotificationPolicyEntity> findByCategory(String category);
}

