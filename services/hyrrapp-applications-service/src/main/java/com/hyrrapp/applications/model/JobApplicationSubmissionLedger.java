package com.hyrrapp.applications.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Durable count and idempotency record for one successful job application submission.
 * Deliberately has no foreign keys so deleting an application, user, or job does not
 * erase the cumulative historical submission count.
 */
@Entity
@Table(
        name = "job_application_submission_ledger",
        indexes = {
                @Index(name = "idx_ledger_job_user_key", columnList = "job_id, applicant_user_id, idempotency_key_hash"),
                @Index(name = "idx_ledger_job_id", columnList = "job_id"),
                @Index(name = "idx_ledger_app_id", columnList = "application_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplicationSubmissionLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "applicant_user_id", nullable = false)
    private Long applicantUserId;

    @Column(name = "idempotency_key_hash", length = 64)
    private String idempotencyKeyHash;

    @Column(name = "request_hash", length = 64)
    private String requestHash;

    @Column(name = "record_type", nullable = false, length = 20)
    @Builder.Default
    private String recordType = "SUBMISSION";

    @Column(name = "submission_count", nullable = false)
    @Builder.Default
    private Long submissionCount = 1L;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @PrePersist
    protected void onCreate() {
        if (this.submittedAt == null) {
            this.submittedAt = Instant.now();
        }
    }
}
