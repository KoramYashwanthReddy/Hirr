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
public class ExportAuditLogDto {

    private String eventId;
    private String exportId;
    private Long userId;
    private String userEmail;
    private String companyScope;
    private String action;
    private String reportType;
    private String clientIp;
    private Long executionDurationMs;
    private Instant createdAt;
}

