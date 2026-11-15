package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsReadinessAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsReadinessAssessmentRepository extends JpaRepository<OpsReadinessAssessmentEntity, Long> {

    Optional<OpsReadinessAssessmentEntity> findByAssessmentId(String assessmentId);

    List<OpsReadinessAssessmentEntity> findByEnvironment(String environment);

    List<OpsReadinessAssessmentEntity> findByLifecycleStatus(String lifecycleStatus);

    List<OpsReadinessAssessmentEntity> findAllByOrderByCreatedAtDesc();
}

