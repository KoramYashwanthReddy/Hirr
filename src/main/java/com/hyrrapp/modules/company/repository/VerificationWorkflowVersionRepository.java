package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationWorkflowVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationWorkflowVersionRepository extends JpaRepository<VerificationWorkflowVersion, Long> {

    List<VerificationWorkflowVersion> findByWorkflowDefinitionIdOrderByVersionNumberDesc(Long workflowDefinitionId);

    Optional<VerificationWorkflowVersion> findByWorkflowDefinitionIdAndVersionNumber(Long workflowDefinitionId, Integer versionNumber);

    Optional<VerificationWorkflowVersion> findByWorkflowDefinitionWorkflowKeyAndVersionNumber(String workflowKey, Integer versionNumber);
}
