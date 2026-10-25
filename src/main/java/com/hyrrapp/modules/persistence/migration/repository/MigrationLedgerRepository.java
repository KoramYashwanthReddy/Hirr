package com.hyrrapp.modules.persistence.migration.repository;

import com.hyrrapp.modules.persistence.migration.MigrationPhase;
import com.hyrrapp.modules.persistence.migration.MigrationStatus;
import com.hyrrapp.modules.persistence.migration.entity.MigrationLedgerEntity;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for durable migration ledger management (Module 48).
 */
@Repository
public interface MigrationLedgerRepository extends JpaRepository<MigrationLedgerEntity, Long> {

    Optional<MigrationLedgerEntity> findByMigrationId(String migrationId);

    List<MigrationLedgerEntity> findByStatus(MigrationStatus status);

    Page<MigrationLedgerEntity> findByStatus(MigrationStatus status, Pageable pageable);

    List<MigrationLedgerEntity> findBySourceDomain(DatabaseDomain sourceDomain);

    List<MigrationLedgerEntity> findBySourceDomainAndTargetDomain(DatabaseDomain sourceDomain, DatabaseDomain targetDomain);

    List<MigrationLedgerEntity> findByTableName(String tableName);

    List<MigrationLedgerEntity> findByPhase(MigrationPhase phase);

    long countByStatus(MigrationStatus status);
}
