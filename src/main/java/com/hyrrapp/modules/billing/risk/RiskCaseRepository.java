package com.hyrrapp.modules.billing.risk;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RiskCaseRepository extends JpaRepository<RiskCaseEntity, Long> {

    Optional<RiskCaseEntity> findByCaseId(String caseId);

    Optional<RiskCaseEntity> findByAssessmentId(String assessmentId);

    Page<RiskCaseEntity> findByStatus(RiskCaseStatus status, Pageable pageable);

    Page<RiskCaseEntity> findByAssignedReviewer(String assignedReviewer, Pageable pageable);

    Page<RiskCaseEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    Page<RiskCaseEntity> findBySeverity(RiskCategory severity, Pageable pageable);

    long countByStatus(RiskCaseStatus status);

    long countBySeverity(RiskCategory severity);

    long countByStatusAndSeverity(RiskCaseStatus status, RiskCategory severity);
}
