package com.hyrrapp.modules.support.job.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_job_dead_letter")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobDeadLetterEntity {

    @Id
    @Column(name = "dead_letter_id", length = 64)
    private String deadLetterId;

    @Column(name = "job_id", length = 64, nullable = false)
    private String jobId;

    @Column(name = "job_type", length = 100, nullable = false)
    private String jobType;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "reason", length = 255, nullable = false)
    private String reason;

    @Column(name = "final_error_category", length = 64)
    private String finalErrorCategory;

    @Column(name = "safe_error_summary", length = 500)
    private String safeErrorSummary;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount;

    @Column(name = "quarantined_at")
    private Instant quarantinedAt;

    @Column(name = "requeued_at")
    private Instant requeuedAt;

    @Column(name = "requeued_by", length = 100)
    private String requeuedBy;

    @Column(name = "requeue_reason", length = 255)
    private String requeueReason;

    @PrePersist
    public void onPrePersist() {
        if (quarantinedAt == null) quarantinedAt = Instant.now();
    }
}

