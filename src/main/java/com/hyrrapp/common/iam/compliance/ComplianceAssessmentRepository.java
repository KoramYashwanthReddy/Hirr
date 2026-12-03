package com.hyrrapp.common.iam.compliance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplianceAssessmentRepository extends JpaRepository<ComplianceAssessmentEntity, Long> {
    Optional<ComplianceAssessmentEntity> findByIdempotencyKey(String idempotencyKey);
    List<ComplianceAssessmentEntity> findByControlIdOrderByAssessedAtDescIdDesc(Long controlId);
}
