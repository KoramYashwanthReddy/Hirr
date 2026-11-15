package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationBatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationBatchRepository extends JpaRepository<SupportMigrationBatchEntity, Long> {

    Optional<SupportMigrationBatchEntity> findByBatchId(String batchId);

    List<SupportMigrationBatchEntity> findByMigrationIdOrderByBatchSequenceAsc(String migrationId);

    List<SupportMigrationBatchEntity> findByMigrationIdOrderByStartedAtDesc(String migrationId);

    long countByMigrationId(String migrationId);
}

