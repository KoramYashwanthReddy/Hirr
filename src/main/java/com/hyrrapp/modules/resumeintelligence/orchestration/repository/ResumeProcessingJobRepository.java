package com.hyrrapp.modules.resumeintelligence.orchestration.repository;

import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeProcessingJobRepository extends JpaRepository<ResumeProcessingJobEntity, Long> {

    Optional<ResumeProcessingJobEntity> findByJobKey(String jobKey);

    Optional<ResumeProcessingJobEntity> findTopByDocumentIdOrderByCreatedAtDesc(Long documentId);

    Optional<ResumeProcessingJobEntity> findTopByResumeVersionIdOrderByCreatedAtDesc(Long resumeVersionId);

    List<ResumeProcessingJobEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ResumeProcessingJobEntity> findByStatusOrderByCreatedAtAsc(ProcessingJobStatus status);

    List<ResumeProcessingJobEntity> findByStatusAndNextRetryAtBefore(ProcessingJobStatus status, LocalDateTime threshold);

    List<ResumeProcessingJobEntity> findByStatusAndLeaseExpiresAtBefore(ProcessingJobStatus status, LocalDateTime threshold);

    @Query("SELECT j FROM ResumeProcessingJobEntity j WHERE j.candidate.id = :candidateId AND j.id = :jobId")
    Optional<ResumeProcessingJobEntity> findByCandidateIdAndJobId(@Param("candidateId") Long candidateId, @Param("jobId") Long jobId);

    @Query("SELECT j FROM ResumeProcessingJobEntity j WHERE j.candidate.id = :candidateId AND j.jobKey = :jobKey")
    Optional<ResumeProcessingJobEntity> findByCandidateIdAndJobKey(@Param("candidateId") Long candidateId, @Param("jobKey") String jobKey);

    @Query("SELECT j FROM ResumeProcessingJobEntity j WHERE j.document.id = :documentId AND j.candidate.id = :candidateId ORDER BY j.createdAt DESC")
    List<ResumeProcessingJobEntity> findByDocumentIdAndCandidateId(@Param("documentId") Long documentId, @Param("candidateId") Long candidateId);

    long countByStatus(ProcessingJobStatus status);

    long countByStatusIn(java.util.Collection<ProcessingJobStatus> statuses);

    Optional<ResumeProcessingJobEntity> findTopByStatusOrderByCompletedAtDesc(ProcessingJobStatus status);

    @Query("SELECT j FROM ResumeProcessingJobEntity j WHERE " +
           "(:status IS NULL OR j.status = :status) AND " +
           "(:stage IS NULL OR j.currentStage = :stage) AND " +
           "(:errorCategory IS NULL OR j.lastErrorCategory = :errorCategory) AND " +
           "(:search IS NULL OR :search = '' OR " +
           "LOWER(j.jobKey) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(j.correlationId) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(j.lastErrorMessage) LIKE LOWER(CONCAT('%', :search, '%')))")
    org.springframework.data.domain.Page<ResumeProcessingJobEntity> findFilteredJobs(
            @Param("status") ProcessingJobStatus status,
            @Param("stage") com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType stage,
            @Param("errorCategory") com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory errorCategory,
            @Param("search") String search,
            org.springframework.data.domain.Pageable pageable);

    @Query("SELECT j FROM ResumeProcessingJobEntity j WHERE j.status = 'FAILED' ORDER BY j.updatedAt DESC")
    List<ResumeProcessingJobEntity> findRecentFailures(org.springframework.data.domain.Pageable pageable);
}

