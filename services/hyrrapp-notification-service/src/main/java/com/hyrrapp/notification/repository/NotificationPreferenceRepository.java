package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

    Optional<NotificationPreference> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    Optional<NotificationPreference> findByUserEmail(String userEmail);

    java.util.List<NotificationPreference> findByDigestEnabledTrue();
}
