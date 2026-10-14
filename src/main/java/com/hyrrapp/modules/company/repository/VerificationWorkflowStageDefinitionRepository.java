package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationWorkflowStageDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationWorkflowStageDefinitionRepository extends JpaRepository<VerificationWorkflowStageDefinition, Long> {

    List<VerificationWorkflowStageDefinition> findByWorkflowVersionIdOrderByDisplayOrderAsc(Long workflowVersionId);

    Optional<VerificationWorkflowStageDefinition> findByWorkflowVersionIdAndStageKey(Long workflowVersionId, String stageKey);

    void deleteByWorkflowVersionId(Long workflowVersionId);
}
