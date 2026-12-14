package com.hyrrapp.modules.jobs.syndication.document;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyndicationSnapshot {


    private Long id;

    private Long jobId;

    private Long companyId;

    private String provider; // GOOGLE_JOBS, LINKEDIN_LIMITED_LISTINGS, INDEED_FEED, CUSTOM_WEBHOOK

    @Builder.Default
    private String status = "PENDING"; // PENDING, SYNCED, FAILED, REMOVED

    private String externalJobId;

    private String externalUrl;

    @Builder.Default
    private Integer feedExportCount = 0;

    @Builder.Default
    private Integer retryCount = 0;

    @Builder.Default
    private Integer maxRetries = 5;

    private LocalDateTime lastSyncedAt;

    private LocalDateTime lastAttemptAt;

    private LocalDateTime nextRetryAt;

    private String errorMessage;

    private String payloadSnapshotJson;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = "PENDING";
        if (this.feedExportCount == null) this.feedExportCount = 0;
        if (this.retryCount == null) this.retryCount = 0;
        if (this.maxRetries == null) this.maxRetries = 5;
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
