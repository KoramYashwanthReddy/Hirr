package com.hyrrapp.common.loadrecovery.repository;

import com.hyrrapp.common.loadrecovery.entity.SupportDisasterRecoveryDrillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDisasterRecoveryDrillRepository extends JpaRepository<SupportDisasterRecoveryDrillEntity, Long> {
    Optional<SupportDisasterRecoveryDrillEntity> findByDrillId(String drillId);
    List<SupportDisasterRecoveryDrillEntity> findByExperimentIdOrderByExecutedAtAsc(String experimentId);
    List<SupportDisasterRecoveryDrillEntity> findAllByOrderByExecutedAtDesc();
    long countByStatus(String status);
}

