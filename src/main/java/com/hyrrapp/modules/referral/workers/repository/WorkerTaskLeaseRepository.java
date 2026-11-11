package com.hyrrapp.modules.referral.workers.repository;

import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface WorkerTaskLeaseRepository extends JpaRepository<WorkerTaskLeaseEntity, Long> {

    Optional<WorkerTaskLeaseEntity> findByTaskKey(String taskKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM WorkerTaskLeaseEntity l WHERE l.taskKey = :taskKey")
    Optional<WorkerTaskLeaseEntity> findWithLockByTaskKey(@Param("taskKey") String taskKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM WorkerTaskLeaseEntity l WHERE l.workerType = :workerType AND " +
           "(l.status = 'READY' OR (l.status = 'RETRY_WAIT' AND l.nextRetryAt <= :now) OR " +
           "(l.status = 'CLAIMED' AND l.leaseExpiresAt < :now)) ORDER BY l.id ASC")
    List<WorkerTaskLeaseEntity> findEligibleForClaimWithLock(
            @Param("workerType") WorkerType workerType,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    List<WorkerTaskLeaseEntity> findByStatusAndLeaseExpiresAtBefore(
            WorkerTaskStatus status,
            LocalDateTime now
    );

    Page<WorkerTaskLeaseEntity> findByStatusOrderByUpdatedAtDesc(WorkerTaskStatus status, Pageable pageable);

    Page<WorkerTaskLeaseEntity> findByWorkerTypeOrderByUpdatedAtDesc(WorkerType workerType, Pageable pageable);

    long countByStatus(WorkerTaskStatus status);
}

