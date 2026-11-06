package com.hyrrapp.modules.resumeintelligence.contact.repository;

import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeContactExtractionRepository extends JpaRepository<ResumeContactExtractionEntity, Long> {

    Optional<ResumeContactExtractionEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeContactExtractionEntity> findByDocumentId(Long documentId);

    Optional<ResumeContactExtractionEntity> findByCandidateIdAndResumeVersionId(Long candidateId, Long resumeVersionId);
}

