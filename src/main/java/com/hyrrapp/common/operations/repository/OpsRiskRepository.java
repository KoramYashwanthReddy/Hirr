package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsRiskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsRiskRepository extends JpaRepository<OpsRiskEntity, Long> {

    Optional<OpsRiskEntity> findByRiskId(String riskId);

    List<OpsRiskEntity> findByStatus(String status);

    List<OpsRiskEntity> findBySeverity(String severity);

    List<OpsRiskEntity> findAllByOrderByCreatedAtDesc();
}

