package com.hyrrapp.modules.jobs.syndication.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSyndicationStatusDto {

    private Long id;
    private Long jobId;
    private Long companyId;
    private String provider;
    private String status;
    private String externalJobId;
    private String externalUrl;
    private Integer feedExportCount;
    private Integer retryCount;
    private Integer maxRetries;
    private LocalDateTime lastSyncedAt;
    private LocalDateTime lastAttemptAt;
    private String errorMessage;
    private boolean isEligible;
    private String eligibilityReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SyndicationJobItemDto {
        private Long jobId;
        private String title;
        private String company;
        private String location;
        private String employmentType;
        private String description;
        private String url;
        private String salary;
        private LocalDateTime publishedAt;
        private LocalDateTime expiresAt;
    }
}
