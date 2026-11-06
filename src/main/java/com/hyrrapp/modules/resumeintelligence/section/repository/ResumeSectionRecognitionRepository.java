package com.hyrrapp.modules.resumeintelligence.section.repository;

import com.hyrrapp.modules.resumeintelligence.section.entity.ResumeSectionRecognitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeSectionRecognitionRepository extends JpaRepository<ResumeSectionRecognitionEntity, Long> {

    Optional<ResumeSectionRecognitionEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeSectionRecognitionEntity> findByResumeVersion_RootDocumentIdAndResumeVersion_VersionNumber(Long rootDocumentId, Integer versionNumber);

    Optional<ResumeSectionRecognitionEntity> findTopByResumeVersion_Candidate_IdAndDocument_IdOrderByRecognizedAtDesc(Long candidateId, Long documentId);

    Optional<ResumeSectionRecognitionEntity> findByResumeVersion_IdAndCandidate_Id(Long resumeVersionId, Long candidateId);
}

