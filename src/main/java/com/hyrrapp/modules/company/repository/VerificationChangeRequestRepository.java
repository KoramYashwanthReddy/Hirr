package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationChangeRequest;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationChangeRequestRepository extends JpaRepository<VerificationChangeRequest, Long> {

    List<VerificationChangeRequest> findByVerificationCaseIdOrderByCreatedAtDesc(Long verificationCaseId);

    List<VerificationChangeRequest> findByVerificationCaseIdAndStatusOrderByCreatedAtDesc(Long verificationCaseId, String status);

    List<VerificationChangeRequest> findByVerificationCaseIdAndStageTypeOrderByCreatedAtDesc(Long verificationCaseId, VerificationStageType stageType);

    boolean existsByVerificationCaseIdAndStatus(Long verificationCaseId, String status);
}
