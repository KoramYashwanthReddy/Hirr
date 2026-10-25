package com.hyrrapp.modules.application.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Durable count and idempotency record for one successful job application submission.
 * Deliberately has no foreign keys so deleting an application, user, or job does not
 * erase the historical submission count.
 */
@Entity
@Table(name = "job_application_submission_ledger")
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

    @Column(name = "applicant_user_id")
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
    private LocalDateTime submittedAt;

    @PrePersist
    protected void onCreate() {
        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }
    }
}
