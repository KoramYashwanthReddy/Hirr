package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationDocument;
import com.hyrrapp.modules.company.entity.VerificationDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationDocumentRepository extends JpaRepository<VerificationDocument, Long> {

    List<VerificationDocument> findByVerificationCaseIdOrderByUploadedAtDesc(Long verificationCaseId);

    List<VerificationDocument> findByVerificationCaseIdAndVerificationStageId(Long verificationCaseId, Long verificationStageId);

    Optional<VerificationDocument> findTopByVerificationCaseIdAndDocumentTypeOrderByUploadedAtDesc(Long verificationCaseId, VerificationDocumentType documentType);

    List<VerificationDocument> findByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(Long verificationCaseId, VerificationDocumentType documentType);
}
