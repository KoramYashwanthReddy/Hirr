package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationRuleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportAutomationRuleRepository")
public interface AutomationRuleRepository extends JpaRepository<AutomationRuleEntity, Long> {

    Optional<AutomationRuleEntity> findByRuleId(String ruleId);

    @Query("SELECT r FROM AutomationRuleEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId OR r.companyId = 'ALL') AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:triggerType IS NULL OR r.triggerType = :triggerType) " +
           "ORDER BY r.priority ASC, r.ruleId ASC")
    Page<AutomationRuleEntity> searchRules(
            @Param("companyId") String companyId,
            @Param("status") String status,
            @Param("triggerType") String triggerType,
            Pageable pageable);

    @Query("SELECT r FROM AutomationRuleEntity r WHERE " +
           "(r.companyId = :companyId OR r.companyId = 'ALL') AND " +
           "r.triggerType = :triggerType AND " +
           "r.status = 'PUBLISHED' " +
           "ORDER BY r.priority ASC, r.ruleId ASC")
    List<AutomationRuleEntity> findActiveRulesForTrigger(
            @Param("companyId") String companyId,
            @Param("triggerType") String triggerType);

    long countByStatus(String status);

    long countByStatusAndCompanyId(String status, String companyId);
}

