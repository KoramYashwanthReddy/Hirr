package com.hyrrapp.modules.resumeintelligence.versioning.repository;

import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeExtractionResultRepository extends JpaRepository<ResumeExtractionResultEntity, Long> {

    Optional<ResumeExtractionResultEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeExtractionResultEntity> findByDocumentId(Long documentId);

    Optional<ResumeExtractionResultEntity> findByCandidateIdAndDocumentId(Long candidateId, Long documentId);
}

