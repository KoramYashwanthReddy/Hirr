package com.hyrrapp.modules.resumeintelligence.skills.repository;

import com.hyrrapp.modules.resumeintelligence.skills.entity.ResumeSkillCanonicalizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeSkillCanonicalizationRepository extends JpaRepository<ResumeSkillCanonicalizationEntity, Long> {

    Optional<ResumeSkillCanonicalizationEntity> findByResumeVersionId(Long resumeVersionId);

    @Query("SELECT r FROM ResumeSkillCanonicalizationEntity r WHERE r.document.id = :documentId AND r.candidate.id = :candidateId ORDER BY r.resumeVersion.versionNumber DESC")
    List<ResumeSkillCanonicalizationEntity> findByDocumentIdAndCandidateIdOrderByVersionDesc(
            @Param("documentId") Long documentId,
            @Param("candidateId") Long candidateId
    );

    @Query("SELECT r FROM ResumeSkillCanonicalizationEntity r WHERE r.document.id = :documentId AND r.candidate.id = :candidateId AND r.resumeVersion.versionNumber = :versionNumber")
    Optional<ResumeSkillCanonicalizationEntity> findByDocumentIdAndCandidateIdAndVersionNumber(
            @Param("documentId") Long documentId,
            @Param("candidateId") Long candidateId,
            @Param("versionNumber") Integer versionNumber
    );

    boolean existsByResumeVersionId(Long resumeVersionId);
}

