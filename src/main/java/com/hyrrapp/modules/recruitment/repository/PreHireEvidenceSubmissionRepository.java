package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.PreHireEvidenceSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PreHireEvidenceSubmissionRepository extends JpaRepository<PreHireEvidenceSubmission, Long> {

    List<PreHireEvidenceSubmission> findByVerificationCaseId(Long caseId);

    List<PreHireEvidenceSubmission> findByVerificationCaseIdOrderBySubmittedAtDesc(Long caseId);

    List<PreHireEvidenceSubmission> findByCandidateId(Long candidateId);

    List<PreHireEvidenceSubmission> findByDocumentId(Long documentId);
}

