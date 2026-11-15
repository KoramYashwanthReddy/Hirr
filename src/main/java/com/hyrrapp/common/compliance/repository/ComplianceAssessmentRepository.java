package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceAssessmentRepository extends JpaRepository<ComplianceAssessmentEntity, Long> {
    Optional<ComplianceAssessmentEntity> findByAssessmentId(String assessmentId);
    List<ComplianceAssessmentEntity> findByFrameworkId(String frameworkId);
    List<ComplianceAssessmentEntity> findByOrderByExecutedAtDesc();
    boolean existsByAssessmentId(String assessmentId);
}

