package com.hyrrapp.modules.billing.risk;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RiskAssessmentRepository extends JpaRepository<RiskAssessmentEntity, Long> {

    Optional<RiskAssessmentEntity> findByAssessmentId(String assessmentId);

    Page<RiskAssessmentEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    Page<RiskAssessmentEntity> findByRiskCategory(RiskCategory riskCategory, Pageable pageable);

    Page<RiskAssessmentEntity> findByAppliedDecision(RiskDecision appliedDecision, Pageable pageable);

    long countByRiskCategory(RiskCategory riskCategory);

    long countByAppliedDecision(RiskDecision appliedDecision);

    long countByAssessmentStatus(RiskAssessmentStatus assessmentStatus);

    List<RiskAssessmentEntity> findTop10ByOrderByCreatedAtDesc();

    long countByCreatedAtAfter(LocalDateTime timestamp);
}
