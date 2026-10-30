package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.PreHireVerificationCase;
import com.hyrrapp.modules.recruitment.enums.VerificationCaseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PreHireVerificationCaseRepository extends JpaRepository<PreHireVerificationCase, Long> {

    List<PreHireVerificationCase> findByWorkflowId(Long workflowId);

    Optional<PreHireVerificationCase> findByIdAndCompanyId(Long id, Long companyId);

    List<PreHireVerificationCase> findByWorkflowIdAndIsMandatoryTrue(Long workflowId);

    List<PreHireVerificationCase> findByWorkflowIdAndStatus(Long workflowId, VerificationCaseStatus status);
}

