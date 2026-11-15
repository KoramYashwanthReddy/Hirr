package com.hyrrapp.common.migration.repository;

import com.hyrrapp.common.migration.entity.SupportMigrationCutoverEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMigrationCutoverRepository extends JpaRepository<SupportMigrationCutoverEntity, Long> {

    Optional<SupportMigrationCutoverEntity> findByCutoverId(String cutoverId);

    Optional<SupportMigrationCutoverEntity> findTopByMigrationIdOrderByCreatedAtDesc(String migrationId);

    List<SupportMigrationCutoverEntity> findByMigrationIdOrderByCreatedAtDesc(String migrationId);

    List<SupportMigrationCutoverEntity> findAllByOrderByCreatedAtDesc();
}

