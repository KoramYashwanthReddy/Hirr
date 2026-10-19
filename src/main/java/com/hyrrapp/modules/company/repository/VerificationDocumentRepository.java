package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationDocument;
import com.hyrrapp.modules.company.entity.VerificationDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationDocumentRepository extends JpaRepository<VerificationDocument, Long> {

    List<VerificationDocument> findByVerificationCaseIdOrderByUploadedAtDesc(Long verificationCaseId);

    List<VerificationDocument> findByVerificationCaseCompanyIdOrderByUploadedAtDesc(Long companyId);

    Optional<VerificationDocument> findByIdAndVerificationCaseCompanyId(Long id, Long companyId);

    List<VerificationDocument> findByVerificationCaseIdAndVerificationStageId(Long verificationCaseId, Long verificationStageId);

    List<VerificationDocument> findByVerificationStageId(Long verificationStageId);

    List<VerificationDocument> findByVerificationCaseIdAndIsArchivedFalseOrderByUploadedAtDesc(Long verificationCaseId);

    Optional<VerificationDocument> findTopByVerificationCaseIdAndDocumentTypeOrderByUploadedAtDesc(Long verificationCaseId, VerificationDocumentType documentType);

    Optional<VerificationDocument> findTopByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(Long verificationCaseId, VerificationDocumentType documentType);

    List<VerificationDocument> findByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(Long verificationCaseId, VerificationDocumentType documentType);

    Optional<VerificationDocument> findFirstByChecksumAndVerificationCaseCompanyIdNot(String checksum, Long companyId);

    List<VerificationDocument> findByChecksumInAndVerificationCaseCompanyIdNot(List<String> checksums, Long companyId);

    @Modifying
    @Query("UPDATE VerificationDocument d SET d.fileData = null, d.validationStatus = 'SCRUBBED' " +
           "WHERE (d.validationStatus = 'INFECTED' OR d.validationStatus = 'QUARANTINED') " +
           "AND d.uploadedAt < :cutoff AND d.fileData IS NOT NULL")
    int scrubQuarantinedDocumentData(@Param("cutoff") LocalDateTime cutoff);
}
