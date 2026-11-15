package com.hyrrapp.common.recovery.repository;

import com.hyrrapp.common.recovery.entity.SupportRecoveryObjectiveEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SupportRecoveryObjectiveRepository extends JpaRepository<SupportRecoveryObjectiveEntity, Long> {
    Optional<SupportRecoveryObjectiveEntity> findByObjectiveId(String objectiveId);
    Optional<SupportRecoveryObjectiveEntity> findByDataCategory(String dataCategory);
    boolean existsByObjectiveId(String objectiveId);
}

