package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationRuleApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationRuleApprovalRepository extends JpaRepository<AutomationRuleApprovalEntity, Long> {

    Optional<AutomationRuleApprovalEntity> findByApprovalId(String approvalId);

    List<AutomationRuleApprovalEntity> findByRule_RuleIdOrderByDecidedAtDesc(String ruleId);
}

