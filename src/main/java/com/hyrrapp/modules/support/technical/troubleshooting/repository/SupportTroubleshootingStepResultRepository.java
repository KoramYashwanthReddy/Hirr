package com.hyrrapp.modules.support.technical.troubleshooting.repository;

import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportTroubleshootingStepResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingStepResultRepository extends JpaRepository<SupportTroubleshootingStepResultEntity, Long> {

    Optional<SupportTroubleshootingStepResultEntity> findByResultId(String resultId);

    List<SupportTroubleshootingStepResultEntity> findByAttemptIdOrderByStepOrderAsc(String attemptId);

    Optional<SupportTroubleshootingStepResultEntity> findByAttemptIdAndStepId(String attemptId, String stepId);

    long countByAttemptId(String attemptId);
}

