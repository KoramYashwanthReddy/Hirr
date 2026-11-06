package com.hyrrapp.modules.resumeintelligence.review.repository;

import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeExtractionStagingRepository extends JpaRepository<ResumeExtractionStagingEntity, Long> {

    Optional<ResumeExtractionStagingEntity> findByStagingKey(String stagingKey);

    Optional<ResumeExtractionStagingEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeExtractionStagingEntity> findTopByDocumentIdOrderByCreatedAtDesc(Long documentId);

    List<ResumeExtractionStagingEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ResumeExtractionStagingEntity> findByCandidateIdAndStatusOrderByCreatedAtDesc(Long candidateId, ReviewWorkflowStatus status);

    List<ResumeExtractionStagingEntity> findByDocumentIdOrderByCreatedAtDesc(Long documentId);

    @Query("SELECT s FROM ResumeExtractionStagingEntity s WHERE s.candidate.id = :candidateId AND s.id = :stagingId")
    Optional<ResumeExtractionStagingEntity> findByCandidateIdAndId(@Param("candidateId") Long candidateId, @Param("stagingId") Long stagingId);

    @Query("SELECT s FROM ResumeExtractionStagingEntity s WHERE s.candidate.id = :candidateId AND s.stagingKey = :stagingKey")
    Optional<ResumeExtractionStagingEntity> findByCandidateIdAndStagingKey(@Param("candidateId") Long candidateId, @Param("stagingKey") String stagingKey);
}

