package com.hyrrapp.modules.jobs.authenticity.entity;

import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_fraud_reports",
        indexes = {
                @Index(name = "idx_job_fraud_reports_job_id", columnList = "job_id"),
                @Index(name = "idx_job_fraud_reports_reporter_user_id", columnList = "reporter_user_id"),
                @Index(name = "idx_job_fraud_reports_status", columnList = "status"),
                @Index(name = "idx_job_fraud_reports_category", columnList = "category"),
                @Index(name = "idx_job_fraud_reports_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobFraudReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_code", nullable = false, unique = true, length = 64)
    private String reportCode;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "reporter_user_id")
    private Long reporterUserId;

    @Column(name = "reporter_email")
    private String reporterEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 100)
    private JobFraudReportCategory category;

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Column(name = "evidence_url", length = 1000)
    private String evidenceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private JobFraudReportStatus status = JobFraudReportStatus.SUBMITTED;

    @Column(name = "assigned_to")
    private String assignedTo;

    @Column(name = "resolution_category", length = 100)
    private String resolutionCategory;

    @Column(name = "reviewer_notes", length = 2000)
    private String reviewerNotes;

    @Column(name = "resolved_by")
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
