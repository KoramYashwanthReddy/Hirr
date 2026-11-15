package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationActionExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AutomationActionExecutionRepository extends JpaRepository<AutomationActionExecutionEntity, Long> {

    List<AutomationActionExecutionEntity> findByExecution_ExecutionIdOrderByActionOrderAsc(String executionId);
}

