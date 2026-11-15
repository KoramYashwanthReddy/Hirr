package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessibilityEvaluationRepository extends JpaRepository<AccessibilityEvaluationEntity, Long> {
    Optional<AccessibilityEvaluationEntity> findByEvaluationId(String evaluationId);
    List<AccessibilityEvaluationEntity> findByEvaluationType(String evaluationType);
    List<AccessibilityEvaluationEntity> findByStatus(String status);
    List<AccessibilityEvaluationEntity> findAllByOrderByEvaluatedAtDesc();
}

