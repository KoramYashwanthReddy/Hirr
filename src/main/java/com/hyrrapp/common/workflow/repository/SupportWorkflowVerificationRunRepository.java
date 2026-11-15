package com.hyrrapp.common.workflow.repository;

import com.hyrrapp.common.workflow.entity.SupportWorkflowVerificationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowVerificationRunRepository extends JpaRepository<SupportWorkflowVerificationRunEntity, Long> {

    Optional<SupportWorkflowVerificationRunEntity> findByRunId(String runId);

    List<SupportWorkflowVerificationRunEntity> findByTargetEnvironment(String targetEnvironment);

    List<SupportWorkflowVerificationRunEntity> findByStatus(String status);

    List<SupportWorkflowVerificationRunEntity> findAllByOrderByStartedAtDesc();

    long countByStatus(String status);
}

