package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.FailureClassification;
import com.hyrrapp.notification.entity.ScheduledJob;
import com.hyrrapp.notification.entity.ScheduledJobStatus;
import com.hyrrapp.notification.entity.ScheduledJobType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Module 24: Concurrency-safe Repository for Scheduled Background Jobs.
 */
@Repository
public interface ScheduledJobRepository extends JpaRepository<ScheduledJob, Long> {

    Optional<ScheduledJob> findByJobKey(String jobKey);

    Optional<ScheduledJob> findByIdempotencyKey(String idempotencyKey);

    List<ScheduledJob> findByBusinessEntityTypeAndBusinessEntityId(String businessEntityType, String businessEntityId);

    @Query("SELECT j FROM ScheduledJob j WHERE " +
           "(j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.SCHEDULED AND j.scheduledTime <= :now) " +
           "OR (j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RETRY_WAIT AND j.nextAttemptTime <= :now) " +
           "ORDER BY j.scheduledTime ASC")
    List<ScheduledJob> findDueJobsToClaim(@Param("now") LocalDateTime now, Pageable pageable);

    @Query("SELECT j FROM ScheduledJob j WHERE j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING " +
           "AND j.leaseExpiresAt <= :now ORDER BY j.leaseExpiresAt ASC")
    List<ScheduledJob> findStaleJobs(@Param("now") LocalDateTime now, Pageable pageable);

    @Query("SELECT j FROM ScheduledJob j WHERE j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.FAILED " +
           "AND j.escalated = false AND j.attemptCount >= j.maxAttempts")
    List<ScheduledJob> findUnescalatedFailedJobs(Pageable pageable);

    @Query("SELECT j FROM ScheduledJob j WHERE j.status IN (com.hyrrapp.notification.entity.ScheduledJobStatus.SCHEDULED, com.hyrrapp.notification.entity.ScheduledJobStatus.RETRY_WAIT) " +
           "AND j.escalated = false AND j.scheduledTime <= :overdueThreshold")
    List<ScheduledJob> findOverdueJobsForEscalation(@Param("overdueThreshold") LocalDateTime overdueThreshold, Pageable pageable);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING, " +
           "j.leaseOwner = :workerId, j.leaseExpiresAt = :leaseExpiresAt, " +
           "j.fencingToken = j.fencingToken + 1, j.attemptCount = j.attemptCount + 1, " +
           "j.updatedAt = :now " +
           "WHERE j.id = :id AND (j.status IN (com.hyrrapp.notification.entity.ScheduledJobStatus.SCHEDULED, com.hyrrapp.notification.entity.ScheduledJobStatus.RETRY_WAIT) " +
           "OR (j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING AND j.leaseExpiresAt <= :now))")
    int claimJobAtomic(@Param("id") Long id, @Param("workerId") String workerId,
                       @Param("leaseExpiresAt") LocalDateTime leaseExpiresAt, @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = :targetStatus, j.completedAt = :completedAt, " +
           "j.lastError = :lastError, j.lastErrorCategory = :lastErrorCategory, " +
           "j.leaseOwner = null, j.leaseExpiresAt = null, j.updatedAt = :now " +
           "WHERE j.id = :id AND j.fencingToken = :claimedFencingToken AND j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING")
    int finalizeJobAtomic(@Param("id") Long id, @Param("claimedFencingToken") Long claimedFencingToken,
                          @Param("targetStatus") ScheduledJobStatus targetStatus,
                          @Param("completedAt") LocalDateTime completedAt,
                          @Param("lastError") String lastError,
                          @Param("lastErrorCategory") FailureClassification lastErrorCategory,
                          @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RETRY_WAIT, " +
           "j.nextAttemptTime = :nextAttemptTime, j.lastError = :lastError, " +
           "j.lastErrorCategory = :lastErrorCategory, j.leaseOwner = null, j.leaseExpiresAt = null, j.updatedAt = :now " +
           "WHERE j.id = :id AND j.fencingToken = :claimedFencingToken AND j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING")
    int recordRetryWaitAtomic(@Param("id") Long id, @Param("claimedFencingToken") Long claimedFencingToken,
                              @Param("nextAttemptTime") LocalDateTime nextAttemptTime,
                              @Param("lastError") String lastError,
                              @Param("lastErrorCategory") FailureClassification lastErrorCategory,
                              @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = :targetStatus, j.leaseOwner = null, j.leaseExpiresAt = null, " +
           "j.fencingToken = j.fencingToken + 1, j.nextAttemptTime = :nextAttemptTime, " +
           "j.lastError = :lastError, j.lastErrorCategory = :lastErrorCategory, j.updatedAt = :now " +
           "WHERE j.id = :id AND j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.RUNNING AND j.leaseExpiresAt <= :now")
    int recoverStaleJobAtomic(@Param("id") Long id, @Param("targetStatus") ScheduledJobStatus targetStatus,
                              @Param("nextAttemptTime") LocalDateTime nextAttemptTime,
                              @Param("lastError") String lastError,
                              @Param("lastErrorCategory") FailureClassification lastErrorCategory,
                              @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.CANCELLED, " +
           "j.cancelledAt = :now, j.cancelledBy = :actor, j.lastError = :reason, j.updatedAt = :now " +
           "WHERE j.id = :id AND j.status NOT IN (com.hyrrapp.notification.entity.ScheduledJobStatus.COMPLETED, com.hyrrapp.notification.entity.ScheduledJobStatus.CANCELLED)")
    int cancelJobAtomic(@Param("id") Long id, @Param("actor") String actor, @Param("reason") String reason, @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE ScheduledJob j SET j.status = com.hyrrapp.notification.entity.ScheduledJobStatus.CANCELLED, " +
           "j.cancelledAt = :now, j.cancelledBy = :actor, j.lastError = :reason, j.updatedAt = :now " +
           "WHERE j.businessEntityType = :entityType AND j.businessEntityId = :entityId " +
           "AND j.status NOT IN (com.hyrrapp.notification.entity.ScheduledJobStatus.COMPLETED, com.hyrrapp.notification.entity.ScheduledJobStatus.CANCELLED)")
    int cancelJobsByBusinessEntity(@Param("entityType") String entityType, @Param("entityId") String entityId,
                                  @Param("actor") String actor, @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Query("SELECT j FROM ScheduledJob j WHERE " +
           "(:tenantId IS NULL OR j.tenantId = :tenantId) AND " +
           "(:status IS NULL OR j.status = :status) AND " +
           "(:jobType IS NULL OR j.jobType = :jobType) AND " +
           "(:search IS NULL OR :search = '' OR LOWER(j.jobKey) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(j.businessEntityId) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(j.recipientEmail) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<ScheduledJob> filterJobs(@Param("tenantId") Long tenantId,
                                  @Param("status") ScheduledJobStatus status,
                                  @Param("jobType") ScheduledJobType jobType,
                                  @Param("search") String search,
                                  Pageable pageable);

    long countByStatus(ScheduledJobStatus status);

    long countByEscalatedTrue();
}

