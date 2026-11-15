package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportVerificationExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportVerificationExecutionRepository extends JpaRepository<SupportVerificationExecutionEntity, Long> {

    Optional<SupportVerificationExecutionEntity> findByExecutionReference(String executionReference);

    List<SupportVerificationExecutionEntity> findByCriterionIdOrderByAttemptNumberDesc(Long criterionId);

    List<SupportVerificationExecutionEntity> findByPlanIdOrderByExecutedAtDesc(Long planId);

    List<SupportVerificationExecutionEntity> findByResolutionIdOrderByExecutedAtDesc(Long resolutionId);

    long countByCriterionId(Long criterionId);
}

