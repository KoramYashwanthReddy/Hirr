package com.hyrrapp.modules.resumeintelligence.experience.repository;

import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeExperienceExtractionRepository extends JpaRepository<ResumeExperienceExtractionEntity, Long> {

    Optional<ResumeExperienceExtractionEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeExperienceExtractionEntity> findByDocumentId(Long documentId);

    void deleteByResumeVersionId(Long resumeVersionId);
}

