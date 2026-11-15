package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationExecutionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository("supportAutomationExecutionRepository")
public interface AutomationExecutionRepository extends JpaRepository<AutomationExecutionEntity, Long> {

    Optional<AutomationExecutionEntity> findByExecutionId(String executionId);

    java.util.List<AutomationExecutionEntity> findByCorrelationId(String correlationId);

    @Query("SELECT e FROM AutomationExecutionEntity e WHERE " +
           "(:ruleId IS NULL OR e.rule.ruleId = :ruleId) AND " +
           "(:companyId IS NULL OR e.companyId = :companyId OR e.companyId = 'ALL') AND " +
           "(:targetRef IS NULL OR e.targetEntityReference = :targetRef) AND " +
           "(:overallOutcome IS NULL OR e.overallOutcome = :overallOutcome) " +
           "ORDER BY e.createdAt DESC")
    Page<AutomationExecutionEntity> searchExecutions(
            @Param("ruleId") String ruleId,
            @Param("companyId") String companyId,
            @Param("targetRef") String targetRef,
            @Param("overallOutcome") String overallOutcome,
            Pageable pageable);

    long countByOverallOutcome(String overallOutcome);

    long countByExecutionMode(String executionMode);
}

