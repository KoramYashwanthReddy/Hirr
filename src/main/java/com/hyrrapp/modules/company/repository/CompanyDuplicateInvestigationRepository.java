package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyDuplicateInvestigation;
import com.hyrrapp.modules.company.entity.DuplicateInvestigationStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyDuplicateInvestigationRepository extends JpaRepository<CompanyDuplicateInvestigation, Long> {

    Optional<CompanyDuplicateInvestigation> findByInvestigationNumber(String investigationNumber);

    List<CompanyDuplicateInvestigation> findByCandidateCompanyId(Long candidateCompanyId);

    List<CompanyDuplicateInvestigation> findByVerificationCaseId(Long verificationCaseId);

    Page<CompanyDuplicateInvestigation> findByStatus(DuplicateInvestigationStatus status, Pageable pageable);

    Page<CompanyDuplicateInvestigation> findByConfidence(DuplicateMatchConfidence confidence, Pageable pageable);

    Page<CompanyDuplicateInvestigation> findByStatusAndConfidence(
            DuplicateInvestigationStatus status, DuplicateMatchConfidence confidence, Pageable pageable);

    long countByStatus(DuplicateInvestigationStatus status);

    @Query("SELECT c FROM CompanyDuplicateInvestigation c WHERE " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:confidence IS NULL OR c.confidence = :confidence) " +
           "ORDER BY c.createdAt DESC")
    Page<CompanyDuplicateInvestigation> searchInvestigations(
            @Param("status") DuplicateInvestigationStatus status,
            @Param("confidence") DuplicateMatchConfidence confidence,
            Pageable pageable);
}
