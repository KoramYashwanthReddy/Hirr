package com.hyrrapp.modules.jobs.syndication.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "job_syndication_publications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSyndicationPublication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(nullable = false, length = 64)
    private String provider; // GOOGLE_JOBS, LINKEDIN_LIMITED_LISTINGS, INDEED_FEED, CUSTOM_WEBHOOK

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String status = "PENDING"; // PENDING, SYNCED, FAILED, REMOVED

    @Column(name = "external_job_id", length = 255)
    private String externalJobId;

    @Column(name = "external_url", length = 1000)
    private String externalUrl;

    @Column(name = "feed_export_count", nullable = false)
    @Builder.Default
    private Integer feedExportCount = 0;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 5;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "payload_snapshot_json", columnDefinition = "TEXT")
    private String payloadSnapshotJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = "PENDING";
        if (this.feedExportCount == null) this.feedExportCount = 0;
        if (this.retryCount == null) this.retryCount = 0;
        if (this.maxRetries == null) this.maxRetries = 5;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
