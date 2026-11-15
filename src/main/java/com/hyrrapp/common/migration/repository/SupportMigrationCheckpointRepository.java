package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationCheckpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationCheckpointRepository extends JpaRepository<SupportMigrationCheckpointEntity, Long> {

    Optional<SupportMigrationCheckpointEntity> findByCheckpointId(String checkpointId);

    Optional<SupportMigrationCheckpointEntity> findTopByMigrationIdOrderByUpdatedAtDesc(String migrationId);

    List<SupportMigrationCheckpointEntity> findByMigrationIdOrderByUpdatedAtDesc(String migrationId);
}

