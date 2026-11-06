package com.hyrrapp.modules.resumeintelligence.layout.repository;

import com.hyrrapp.modules.resumeintelligence.layout.entity.ResumeLayoutAdaptationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeLayoutAdaptationRepository extends JpaRepository<ResumeLayoutAdaptationEntity, Long> {

    Optional<ResumeLayoutAdaptationEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeLayoutAdaptationEntity> findByResumeVersion_RootDocumentIdAndResumeVersion_VersionNumber(Long rootDocumentId, Integer versionNumber);

    Optional<ResumeLayoutAdaptationEntity> findTopByResumeVersion_Candidate_IdAndDocument_IdOrderByAdaptedAtDesc(Long candidateId, Long documentId);

    Optional<ResumeLayoutAdaptationEntity> findByResumeVersion_IdAndCandidate_Id(Long resumeVersionId, Long candidateId);
}

