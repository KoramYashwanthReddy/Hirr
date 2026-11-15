package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityAuditRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessibilityAuditRuleRepository extends JpaRepository<AccessibilityAuditRuleEntity, Long> {
    Optional<AccessibilityAuditRuleEntity> findByRuleId(String ruleId);
    List<AccessibilityAuditRuleEntity> findByIsActiveTrue();
    List<AccessibilityAuditRuleEntity> findByWcagPrinciple(String wcagPrinciple);
    List<AccessibilityAuditRuleEntity> findByWcagLevel(String wcagLevel);
    List<AccessibilityAuditRuleEntity> findByEvaluationType(String evaluationType);
}

