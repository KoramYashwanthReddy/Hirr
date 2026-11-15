package com.hyrrapp.common.loadrecovery.repository;

import com.hyrrapp.common.loadrecovery.entity.SupportLoadDrillAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportLoadDrillAuditRepository extends JpaRepository<SupportLoadDrillAuditEntity, Long> {
    List<SupportLoadDrillAuditEntity> findByExperimentIdOrderByTimestampDesc(String experimentId);
    List<SupportLoadDrillAuditEntity> findAllByOrderByTimestampDesc();
    List<SupportLoadDrillAuditEntity> findTop20ByOrderByTimestampDesc();
}

