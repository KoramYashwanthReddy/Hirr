package com.hyrrapp.common.recovery.repository;

import com.hyrrapp.common.recovery.entity.SupportRecoveryDrillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRecoveryDrillRepository extends JpaRepository<SupportRecoveryDrillEntity, Long> {
    Optional<SupportRecoveryDrillEntity> findByDrillId(String drillId);
    List<SupportRecoveryDrillEntity> findTop50ByOrderByStartedAtDesc();
    boolean existsByDrillId(String drillId);
}

