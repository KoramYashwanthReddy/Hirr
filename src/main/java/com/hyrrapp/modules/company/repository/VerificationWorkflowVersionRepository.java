package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationWorkflowVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationWorkflowVersionRepository extends JpaRepository<VerificationWorkflowVersion, Long> {

    @Query("SELECT DISTINCT v FROM VerificationWorkflowVersion v LEFT JOIN FETCH v.stages WHERE v.workflowDefinition.id = :workflowDefinitionId ORDER BY v.versionNumber DESC")
    List<VerificationWorkflowVersion> findByWorkflowDefinitionIdOrderByVersionNumberDesc(@Param("workflowDefinitionId") Long workflowDefinitionId);

    @Query("SELECT DISTINCT v FROM VerificationWorkflowVersion v LEFT JOIN FETCH v.stages WHERE v.workflowDefinition.id = :workflowDefinitionId AND v.versionNumber = :versionNumber")
    Optional<VerificationWorkflowVersion> findByWorkflowDefinitionIdAndVersionNumber(@Param("workflowDefinitionId") Long workflowDefinitionId, @Param("versionNumber") Integer versionNumber);

    @Query("SELECT DISTINCT v FROM VerificationWorkflowVersion v LEFT JOIN FETCH v.stages WHERE v.workflowDefinition.workflowKey = :workflowKey AND v.versionNumber = :versionNumber")
    Optional<VerificationWorkflowVersion> findByWorkflowDefinitionWorkflowKeyAndVersionNumber(@Param("workflowKey") String workflowKey, @Param("versionNumber") Integer versionNumber);
}
