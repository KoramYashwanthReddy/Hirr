package com.hyrrapp.modules.recommendation.experiment.repository;

import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExperimentAuditLogRepository extends JpaRepository<ExperimentAuditLog, Long> {

    List<ExperimentAuditLog> findByExperimentIdOrderByCreatedAtDesc(Long experimentId);

    Page<ExperimentAuditLog> findByExperimentIdOrderByCreatedAtDesc(Long experimentId, Pageable pageable);
}
