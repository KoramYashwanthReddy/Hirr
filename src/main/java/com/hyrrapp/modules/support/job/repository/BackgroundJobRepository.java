package com.hyrrapp.modules.support.job.repository;

import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository("supportBackgroundJobRepository")
public interface BackgroundJobRepository extends JpaRepository<BackgroundJobEntity, String> {

    @Query("SELECT j FROM SupportBackgroundJobEntity j WHERE j.jobType = :jobType AND " +
           "((:tenantId IS NULL AND j.tenantId IS NULL) OR j.tenantId = :tenantId) AND " +
           "j.idempotencyKey = :idempotencyKey")
    Optional<BackgroundJobEntity> findByIdempotencyScope(
            @Param("jobType") String jobType,
            @Param("tenantId") Long tenantId,
            @Param("idempotencyKey") String idempotencyKey);

    @Query("SELECT j FROM SupportBackgroundJobEntity j WHERE " +
           "j.status IN ('QUEUED', 'SCHEDULED', 'RETRY_WAIT') AND " +
           "(j.scheduledAt IS NULL OR j.scheduledAt <= :now) AND " +
           "(j.nextAttemptAt IS NULL OR j.nextAttemptAt <= :now) AND " +
           "(j.leaseExpiry IS NULL OR j.leaseExpiry < :now) " +
           "ORDER BY j.priority DESC, j.createdAt ASC")
    List<BackgroundJobEntity> findEligibleJobsForClaim(@Param("now") Instant now, Pageable pageable);

    @Query("SELECT j FROM SupportBackgroundJobEntity j WHERE " +
           "j.status = 'PROCESSING' AND j.leaseExpiry < :now " +
           "ORDER BY j.leaseExpiry ASC")
    List<BackgroundJobEntity> findStaleLeasedJobs(@Param("now") Instant now, Pageable pageable);

    Page<BackgroundJobEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<BackgroundJobEntity> findByJobTypeOrderByCreatedAtDesc(String jobType, Pageable pageable);

    Page<BackgroundJobEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);

    Page<BackgroundJobEntity> findByCorrelationIdOrderByCreatedAtDesc(String correlationId, Pageable pageable);

    Page<BackgroundJobEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(String status);

    long countByJobType(String jobType);
}

