package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityIssueEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessibilityIssueRepository extends JpaRepository<AccessibilityIssueEntity, Long> {
    Optional<AccessibilityIssueEntity> findByIssueId(String issueId);
    List<AccessibilityIssueEntity> findByEvaluationId(String evaluationId);
    List<AccessibilityIssueEntity> findByStatus(String status);
    List<AccessibilityIssueEntity> findBySeverity(String severity);
    List<AccessibilityIssueEntity> findByWcagCriterion(String wcagCriterion);
    List<AccessibilityIssueEntity> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
    long countBySeverity(String severity);
}

