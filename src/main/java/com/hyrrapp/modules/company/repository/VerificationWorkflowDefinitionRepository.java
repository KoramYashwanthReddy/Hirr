package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationWorkflowDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VerificationWorkflowDefinitionRepository extends JpaRepository<VerificationWorkflowDefinition, Long> {

    Optional<VerificationWorkflowDefinition> findByWorkflowKey(String workflowKey);

    boolean existsByWorkflowKey(String workflowKey);
}
