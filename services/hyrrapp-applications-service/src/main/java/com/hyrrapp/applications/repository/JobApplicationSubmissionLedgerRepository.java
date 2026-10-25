package com.hyrrapp.applications.repository;

import com.hyrrapp.applications.model.JobApplicationSubmissionLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobApplicationSubmissionLedgerRepository extends JpaRepository<JobApplicationSubmissionLedger, Long> {

    Optional<JobApplicationSubmissionLedger> findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(
            Long jobId, Long applicantUserId, String idempotencyKeyHash);

    long countByJobId(Long jobId);
}
