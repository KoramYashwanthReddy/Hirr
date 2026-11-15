package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationDefinitionRepository extends JpaRepository<SupportMigrationDefinitionEntity, Long> {

    Optional<SupportMigrationDefinitionEntity> findByMigrationId(String migrationId);

    List<SupportMigrationDefinitionEntity> findByStatus(String status);

    List<SupportMigrationDefinitionEntity> findByTargetDomain(String targetDomain);

    boolean existsByMigrationId(String migrationId);
}

