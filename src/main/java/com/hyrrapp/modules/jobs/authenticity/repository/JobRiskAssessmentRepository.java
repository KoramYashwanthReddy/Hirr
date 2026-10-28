package com.hyrrapp.modules.jobs.authenticity.repository;

import com.hyrrapp.modules.jobs.authenticity.entity.JobRiskAssessment;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobRiskAssessmentRepository extends JpaRepository<JobRiskAssessment, Long> {

    Optional<JobRiskAssessment> findTopByJobIdOrderByAssessmentTimestampDesc(Long jobId);

    List<JobRiskAssessment> findByJobIdOrderByAssessmentTimestampDesc(Long jobId);

    Page<JobRiskAssessment> findByRiskLevel(JobRiskLevel riskLevel, Pageable pageable);

    Page<JobRiskAssessment> findByRequiresReview(Boolean requiresReview, Pageable pageable);

    Page<JobRiskAssessment> findByStatus(JobRiskAssessmentStatus status, Pageable pageable);

    @Query("SELECT a FROM JobRiskAssessment a WHERE " +
           "(:riskLevel IS NULL OR a.riskLevel = :riskLevel) AND " +
           "(:requiresReview IS NULL OR a.requiresReview = :requiresReview) AND " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:jobId IS NULL OR a.jobId = :jobId)")
    Page<JobRiskAssessment> findFiltered(
            @Param("riskLevel") JobRiskLevel riskLevel,
            @Param("requiresReview") Boolean requiresReview,
            @Param("status") JobRiskAssessmentStatus status,
            @Param("jobId") Long jobId,
            Pageable pageable
    );

    long countByRiskLevel(JobRiskLevel riskLevel);

    long countByRequiresReview(Boolean requiresReview);
}
