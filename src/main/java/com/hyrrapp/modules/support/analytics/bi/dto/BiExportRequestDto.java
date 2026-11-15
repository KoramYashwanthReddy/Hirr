package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiExportRequestDto {
    private String idempotencyKey;
    @Builder.Default
    private String dashboardRole = "COMPANY_OWNER_ADMIN";
    @Builder.Default
    private String reportType = "EXECUTIVE_SUMMARY"; // EXECUTIVE_SUMMARY, SLA_AND_RESPONSE, BACKLOG_AND_QUEUE, CROSS_MODULE_EFFECTIVENESS
    @Builder.Default
    private String exportFormat = "CSV"; // CSV, JSON
    private BiAnalyticsFilterRequest filter;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BiExportResponseDto {
        private String exportJobId;
        private String idempotencyKey;
        private boolean deduplicated;
        private String companyScope;
        private String dashboardRole;
        private String reportType;
        private String exportFormat;
        private int rowCount;
        private int sanitizedFormulaCells;
        private String sha256Checksum;
        private String status;
        private Instant createdAt;
        private String content;
    }
}

