package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationRecordRepository extends JpaRepository<SupportMigrationRecordEntity, Long> {

    Optional<SupportMigrationRecordEntity> findByMappingId(String mappingId);

    Optional<SupportMigrationRecordEntity> findByMigrationIdAndSourceRecordId(String migrationId, String sourceRecordId);

    boolean existsByMigrationIdAndSourceRecordId(String migrationId, String sourceRecordId);

    List<SupportMigrationRecordEntity> findByMigrationIdOrderByMigratedAtDesc(String migrationId);

    List<SupportMigrationRecordEntity> findByMigrationIdAndStatus(String migrationId, String status);

    long countByMigrationId(String migrationId);

    long countByStatus(String status);

    long countByMigrationIdAndStatus(String migrationId, String status);
}
