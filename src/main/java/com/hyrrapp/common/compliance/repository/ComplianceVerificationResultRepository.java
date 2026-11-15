package com.hyrrapp.common.compliance.repository;

import com.hyrrapp.common.compliance.entity.ComplianceVerificationResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceVerificationResultRepository extends JpaRepository<ComplianceVerificationResultEntity, Long> {
    Optional<ComplianceVerificationResultEntity> findByResultId(String resultId);
    List<ComplianceVerificationResultEntity> findByAssessmentId(String assessmentId);
    List<ComplianceVerificationResultEntity> findByControlId(String controlId);
}

