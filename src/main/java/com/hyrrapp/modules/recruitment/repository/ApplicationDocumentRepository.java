package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.ApplicationDocument;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationDocumentRepository extends JpaRepository<ApplicationDocument, Long> {

    List<ApplicationDocument> findByApplicationIdAndIsActiveTrue(Long applicationId);

    List<ApplicationDocument> findByApplicationId(Long applicationId);

    List<ApplicationDocument> findByCompanyIdAndIsActiveTrue(Long companyId);

    List<ApplicationDocument> findByCandidateIdAndIsActiveTrue(Long candidateId);

    Optional<ApplicationDocument> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ApplicationDocument> findByIdAndCandidateId(Long id, Long candidateId);

    List<ApplicationDocument> findByApplicationIdAndDocumentCategoryAndIsActiveTrue(Long applicationId, RecruitmentDocumentCategory category);

    long countByApplicationIdAndIsActiveTrue(Long applicationId);

    List<ApplicationDocument> findByUserDocumentId(Long userDocumentId);
}

