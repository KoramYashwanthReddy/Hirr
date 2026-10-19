package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationBackgroundJobRepository extends JpaRepository<VerificationBackgroundJob, Long> {

    Optional<VerificationBackgroundJob> findByJobId(String jobId);

    Optional<VerificationBackgroundJob> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT j FROM VerificationBackgroundJob j " +
           "WHERE j.status IN ('QUEUED', 'RETRY_WAIT') " +
           "AND j.scheduledAt <= :now " +
           "ORDER BY j.priority DESC, j.scheduledAt ASC")
    List<VerificationBackgroundJob> findClaimableJobs(@Param("now") LocalDateTime now, Pageable pageable);

    List<VerificationBackgroundJob> findByStatusAndLeaseExpiresAtBefore(
            VerificationJobStatus status,
            LocalDateTime now
    );

    Page<VerificationBackgroundJob> findByStatusOrderByCreatedAtDesc(
            VerificationJobStatus status,
            Pageable pageable
    );

    Page<VerificationBackgroundJob> findByCompanyIdOrderByCreatedAtDesc(
            Long companyId,
            Pageable pageable
    );

    Page<VerificationBackgroundJob> findByJobTypeAndStatusOrderByCreatedAtDesc(
            VerificationJobType jobType,
            VerificationJobStatus status,
            Pageable pageable
    );

    Page<VerificationBackgroundJob> findByStatusInOrderByCreatedAtDesc(
            Collection<VerificationJobStatus> statuses,
            Pageable pageable
    );

    long countByStatus(VerificationJobStatus status);

    long countByJobType(VerificationJobType jobType);

    @Query("SELECT MIN(j.scheduledAt) FROM VerificationBackgroundJob j " +
           "WHERE j.status IN ('QUEUED', 'RETRY_WAIT')")
    Optional<LocalDateTime> findOldestPendingScheduledAt();

    @Modifying
    @Query("DELETE FROM VerificationBackgroundJob j WHERE j.status IN ('COMPLETED', 'CANCELLED') AND j.completedAt IS NOT NULL AND j.completedAt < :cutoff")
    int deleteCompletedJobsBefore(@Param("cutoff") LocalDateTime cutoff);

    @Modifying
    @Query("DELETE FROM VerificationBackgroundJob j WHERE j.status = 'DEAD_LETTERED' AND j.updatedAt < :cutoff")
    int deleteDeadLetteredJobsBefore(@Param("cutoff") LocalDateTime cutoff);
}
