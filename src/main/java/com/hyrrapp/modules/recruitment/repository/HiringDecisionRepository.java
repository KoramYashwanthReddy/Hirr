package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionWorkflowStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HiringDecisionRepository extends JpaRepository<HiringDecision, Long> {

    Optional<HiringDecision> findByIdAndCompanyId(Long id, Long companyId);

    Optional<HiringDecision> findByApplicationIdAndCompanyId(Long applicationId, Long companyId);

    Optional<HiringDecision> findByApplicationId(Long applicationId);

    List<HiringDecision> findByJobId(Long jobId);

    List<HiringDecision> findByCompanyId(Long companyId);

    Page<HiringDecision> findByCompanyId(Long companyId, Pageable pageable);

    List<HiringDecision> findByCompanyIdAndDecision(Long companyId, HiringDecisionStatus decision);

    Page<HiringDecision> findByCompanyIdAndDecision(Long companyId, HiringDecisionStatus decision, Pageable pageable);

    List<HiringDecision> findByCompanyIdAndApprovalStatus(Long companyId, ApprovalStatus approvalStatus);

    Page<HiringDecision> findByCompanyIdAndApprovalStatus(Long companyId, ApprovalStatus approvalStatus, Pageable pageable);

    long countByCompanyIdAndApprovalStatus(Long companyId, ApprovalStatus approvalStatus);

    long countByCompanyIdAndDecision(Long companyId, HiringDecisionStatus decision);

    // ─── MODULE 24 WORKFLOW QUERIES ───
    List<HiringDecision> findByApplicationIdAndIsSupersededFalse(Long applicationId);

    Optional<HiringDecision> findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(Long applicationId);

    Optional<HiringDecision> findFirstByApplicationIdAndIsSupersededFalseOrderByIdDesc(Long applicationId);

    List<HiringDecision> findByCompanyIdAndWorkflowStatus(Long companyId, HiringDecisionWorkflowStatus workflowStatus);

    Page<HiringDecision> findByCompanyIdAndWorkflowStatus(Long companyId, HiringDecisionWorkflowStatus workflowStatus, Pageable pageable);

    long countByCompanyIdAndWorkflowStatus(Long companyId, HiringDecisionWorkflowStatus workflowStatus);
}
