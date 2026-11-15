package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationReconciliationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationReconciliationRepository extends JpaRepository<SupportMigrationReconciliationEntity, Long> {

    Optional<SupportMigrationReconciliationEntity> findByReconciliationId(String reconciliationId);

    List<SupportMigrationReconciliationEntity> findByMigrationIdOrderByExecutedAtDesc(String migrationId);

    List<SupportMigrationReconciliationEntity> findAllByOrderByExecutedAtDesc();

    long countByStatus(String status);
}

