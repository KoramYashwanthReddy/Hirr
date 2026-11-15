package com.hyrrapp.modules.support.workflow.repository;

import com.hyrrapp.modules.support.workflow.entity.SupportWorkflowConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowConfigurationRepository extends JpaRepository<SupportWorkflowConfigurationEntity, Long> {

    Optional<SupportWorkflowConfigurationEntity> findByConfigId(String configId);

    List<SupportWorkflowConfigurationEntity> findByConfigType(String configType);

    List<SupportWorkflowConfigurationEntity> findByScopeType(String scopeType);

    List<SupportWorkflowConfigurationEntity> findByLifecycleState(String lifecycleState);

    List<SupportWorkflowConfigurationEntity> findByScopeTypeAndScopeId(String scopeType, String scopeId);

    boolean existsByConfigId(String configId);
}

