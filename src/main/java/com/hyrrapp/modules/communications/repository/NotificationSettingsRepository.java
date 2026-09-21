package com.hyrrapp.modules.communications.repository;

import com.hyrrapp.modules.communications.entity.NotificationSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationSettingsRepository extends JpaRepository<NotificationSettings, Long> {
    Optional<NotificationSettings> findFirstByOrderByIdAsc();
}
