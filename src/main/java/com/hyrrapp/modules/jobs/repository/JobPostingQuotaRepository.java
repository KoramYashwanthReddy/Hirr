package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Spring Data JPA repository for Job Posting Quota ledger.
 */
@Repository
public interface JobPostingQuotaRepository extends JpaRepository<JobPostingQuota, Long> {

    Optional<JobPostingQuota> findByUserIdAndBillingPeriodStart(Long userId, LocalDateTime billingPeriodStart);

    Optional<JobPostingQuota> findByCompanyIdAndBillingPeriodStart(Long companyId, LocalDateTime billingPeriodStart);

    @Query("SELECT q FROM JobPostingQuota q WHERE q.userId = :userId AND (q.billingPeriodEnd IS NULL OR q.billingPeriodEnd >= :now) ORDER BY q.billingPeriodStart DESC")
    Optional<JobPostingQuota> findActiveQuotaByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM JobPostingQuota q WHERE q.userId = :userId AND (q.billingPeriodEnd IS NULL OR q.billingPeriodEnd >= :now) ORDER BY q.billingPeriodStart DESC")
    Optional<JobPostingQuota> findActiveQuotaByUserIdForUpdate(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Query("SELECT q FROM JobPostingQuota q WHERE q.companyId = :companyId AND (q.billingPeriodEnd IS NULL OR q.billingPeriodEnd >= :now) ORDER BY q.billingPeriodStart DESC")
    Optional<JobPostingQuota> findActiveQuotaByCompanyId(@Param("companyId") Long companyId, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM JobPostingQuota q WHERE q.companyId = :companyId AND (q.billingPeriodEnd IS NULL OR q.billingPeriodEnd >= :now) ORDER BY q.billingPeriodStart DESC")
    Optional<JobPostingQuota> findActiveQuotaByCompanyIdForUpdate(@Param("companyId") Long companyId, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM JobPostingQuota q WHERE q.id = :id")
    Optional<JobPostingQuota> findByIdWithPessimisticLock(@Param("id") Long id);
}
