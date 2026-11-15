package com.hyrrapp.modules.support.analytics.executive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportRequestSummaryDto {

    private String exportId;
    private String reportType;
    private String format;
    private String status;
    private long recordCount;
    private long fileSizeBytes;
    private String sha256Hash;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant completedAt;
    private boolean isDownloadable;
    private String companyScope;
    private String filterSummary;
}

