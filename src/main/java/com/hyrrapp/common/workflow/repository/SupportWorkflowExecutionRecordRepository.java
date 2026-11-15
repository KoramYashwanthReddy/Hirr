package com.hyrrapp.common.workflow.repository;

import com.hyrrapp.common.workflow.entity.SupportWorkflowExecutionRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowExecutionRecordRepository extends JpaRepository<SupportWorkflowExecutionRecordEntity, Long> {

    Optional<SupportWorkflowExecutionRecordEntity> findByExecutionId(String executionId);

    List<SupportWorkflowExecutionRecordEntity> findByRunIdOrderByExecutedAtAsc(String runId);

    List<SupportWorkflowExecutionRecordEntity> findByRoleName(String roleName);

    List<SupportWorkflowExecutionRecordEntity> findByStatus(String status);

    long countByStatus(String status);
}

