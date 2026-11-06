package com.hyrrapp.modules.resumeintelligence.qualifications.repository;

import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeQualificationExtractionRepository extends JpaRepository<ResumeQualificationExtractionEntity, Long> {

    Optional<ResumeQualificationExtractionEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeQualificationExtractionEntity> findFirstByDocumentIdOrderByExtractedAtDesc(Long documentId);

    void deleteByResumeVersionId(Long resumeVersionId);
}

