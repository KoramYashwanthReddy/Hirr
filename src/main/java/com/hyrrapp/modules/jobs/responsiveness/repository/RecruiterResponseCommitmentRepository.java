package com.hyrrapp.modules.jobs.responsiveness.repository;

import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruiterResponseCommitmentRepository extends JpaRepository<RecruiterResponseCommitment, Long> {

    List<RecruiterResponseCommitment> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<RecruiterResponseCommitment> findByCompanyIdAndStatus(Long companyId, CommitmentLifecycleStatus status);

    List<RecruiterResponseCommitment> findByJobIdAndStatus(Long jobId, CommitmentLifecycleStatus status);

    @Query("SELECT c FROM RecruiterResponseCommitment c " +
            "WHERE c.jobId = :jobId " +
            "AND c.status = 'ACTIVE' " +
            "AND c.effectiveFrom <= :now " +
            "AND (c.effectiveTo IS NULL OR c.effectiveTo >= :now) " +
            "ORDER BY c.createdAt DESC")
    List<RecruiterResponseCommitment> findActiveByJobId(@Param("jobId") Long jobId, @Param("now") LocalDateTime now);

    default Optional<RecruiterResponseCommitment> findFirstActiveByJobId(Long jobId, LocalDateTime now) {
        List<RecruiterResponseCommitment> list = findActiveByJobId(jobId, now);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Query("SELECT c FROM RecruiterResponseCommitment c " +
            "WHERE c.companyId = :companyId " +
            "AND c.scope = 'COMPANY' " +
            "AND c.status = 'ACTIVE' " +
            "AND c.effectiveFrom <= :now " +
            "AND (c.effectiveTo IS NULL OR c.effectiveTo >= :now) " +
            "ORDER BY c.createdAt DESC")
    List<RecruiterResponseCommitment> findActiveByCompanyId(@Param("companyId") Long companyId, @Param("now") LocalDateTime now);

    default Optional<RecruiterResponseCommitment> findFirstActiveByCompanyId(Long companyId, LocalDateTime now) {
        List<RecruiterResponseCommitment> list = findActiveByCompanyId(companyId, now);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    long countByCompanyIdAndStatus(Long companyId, CommitmentLifecycleStatus status);
}

