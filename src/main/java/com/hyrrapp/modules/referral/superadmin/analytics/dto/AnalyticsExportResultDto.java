package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result binary wrapper for exported analytics reports.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsExportResultDto {

    private String fileName;
    private String contentType;
    private byte[] content;
    private long recordCount;
    private String checksumSha256;
}

