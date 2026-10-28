package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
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

/**
 * Data access and query repository for JobPromotion persistence (Module 18).
 */
@Repository
public interface JobPromotionRepository extends JpaRepository<JobPromotion, Long> {

    Optional<JobPromotion> findByIdempotencyKey(String idempotencyKey);

    Optional<JobPromotion> findFirstByJobIdAndStatus(Long jobId, JobPromotionStatus status);

    Optional<JobPromotion> findFirstByJobIdOrderByCreatedAtDesc(Long jobId);

    List<JobPromotion> findByJobIdOrderByCreatedAtDesc(Long jobId);

    Page<JobPromotion> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<JobPromotion> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    long countByUserIdAndStatus(Long userId, JobPromotionStatus status);

    long countByCompanyIdAndStatus(Long companyId, JobPromotionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM JobPromotion p WHERE p.id = :id")
    Optional<JobPromotion> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT p FROM JobPromotion p WHERE p.status = 'SCHEDULED' AND p.scheduledStartAt IS NOT NULL AND p.scheduledStartAt <= :now AND p.expiresAt > :now")
    List<JobPromotion> findDueScheduledPromotions(@Param("now") LocalDateTime now);

    @Query("SELECT p FROM JobPromotion p WHERE p.status = 'ACTIVE' AND p.expiresAt <= :now")
    List<JobPromotion> findExpiredPromotions(@Param("now") LocalDateTime now);

    @Query("SELECT p FROM JobPromotion p WHERE p.jobId = :jobId AND p.status IN ('ACTIVE', 'SCHEDULED')")
    List<JobPromotion> findActiveOrScheduledByJobId(@Param("jobId") Long jobId);
}
