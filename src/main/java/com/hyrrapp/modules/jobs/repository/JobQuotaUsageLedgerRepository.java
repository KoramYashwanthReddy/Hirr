package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobQuotaUsageLedger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for the immutable Job Quota Usage Ledger.
 */
@Repository
public interface JobQuotaUsageLedgerRepository extends JpaRepository<JobQuotaUsageLedger, Long> {

    Optional<JobQuotaUsageLedger> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    Page<JobQuotaUsageLedger> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<JobQuotaUsageLedger> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    List<JobQuotaUsageLedger> findByJobIdOrderByCreatedAtDesc(Long jobId);
}
