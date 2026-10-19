package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BackgroundJobRepository extends JpaRepository<BackgroundJobEntity, Long> {

    Optional<BackgroundJobEntity> findByJobId(String jobId);

    Optional<BackgroundJobEntity> findByJobIdAndClaimToken(String jobId, String claimToken);

    Optional<BackgroundJobEntity> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    List<BackgroundJobEntity> findByStatusAndClaimUntilBefore(JobStatus status, LocalDateTime claimUntil);

    List<BackgroundJobEntity> findByStatusInAndNextAttemptAtBeforeAndPausedFalseOrderByPriorityAscNextAttemptAtAsc(
            Collection<JobStatus> statuses, LocalDateTime now, Pageable pageable
    );

    @Query("SELECT j FROM BackgroundJobEntity j WHERE j.status IN :statuses AND j.nextAttemptAt <= :now AND j.paused = false AND (j.claimUntil IS NULL OR j.claimUntil < :now) ORDER BY j.priority ASC, j.nextAttemptAt ASC")
    List<BackgroundJobEntity> findEligibleJobsForClaim(
            @Param("statuses") Collection<JobStatus> statuses,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    Page<BackgroundJobEntity> findByStatusOrderByCreatedAtDesc(JobStatus status, Pageable pageable);

    Page<BackgroundJobEntity> findByJobTypeOrderByCreatedAtDesc(JobType jobType, Pageable pageable);

    Page<BackgroundJobEntity> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    Page<BackgroundJobEntity> findByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, JobStatus status, Pageable pageable);

    long countByStatus(JobStatus status);

    long countByJobType(JobType jobType);

    long countByTenantIdAndStatus(String tenantId, JobStatus status);

    Optional<BackgroundJobEntity> findFirstByStatusOrderByCreatedAtAsc(JobStatus status);
}
