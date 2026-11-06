package com.hyrrapp.modules.resumeintelligence.quality.repository;

import com.hyrrapp.modules.resumeintelligence.quality.entity.ResumeQualityAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeQualityAssessmentRepository extends JpaRepository<ResumeQualityAssessmentEntity, Long> {

    Optional<ResumeQualityAssessmentEntity> findByResumeVersionId(Long resumeVersionId);

    @Query("SELECT rqa FROM ResumeQualityAssessmentEntity rqa WHERE rqa.document.id = :documentId ORDER BY rqa.id DESC LIMIT 1")
    Optional<ResumeQualityAssessmentEntity> findLatestByDocumentId(@Param("documentId") Long documentId);

    void deleteByResumeVersionId(Long resumeVersionId);
}

