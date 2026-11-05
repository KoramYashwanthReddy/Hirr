package com.hyrrapp.notification.portability.repository;

import com.hyrrapp.notification.portability.entity.NotificationMigrationCheckpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationMigrationCheckpointRepository extends JpaRepository<NotificationMigrationCheckpointEntity, Long> {

    Optional<NotificationMigrationCheckpointEntity> findByMigrationVersion(String migrationVersion);

    List<NotificationMigrationCheckpointEntity> findAllByOrderByCreatedAtDesc();

    boolean existsByMigrationVersion(String migrationVersion);
}

