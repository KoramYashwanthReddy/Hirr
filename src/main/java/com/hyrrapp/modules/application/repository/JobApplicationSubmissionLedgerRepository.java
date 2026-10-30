package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobApplicationSubmissionLedgerRepository extends JpaRepository<JobApplicationSubmissionLedger, Long> {

    Optional<JobApplicationSubmissionLedger> findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(
            Long jobId, Long applicantUserId, String idempotencyKeyHash);

    Optional<JobApplicationSubmissionLedger> findByApplicantUserIdAndIdempotencyKeyHash(
            Long applicantUserId, String idempotencyKeyHash);
}
