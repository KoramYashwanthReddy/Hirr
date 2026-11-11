package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Request DTO for generating and exporting analytics reports.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsExportRequestDto {

    @NotBlank(message = "Report type is required")
    private String reportType; // OVERVIEW, FUNNEL, STATUS_DISTRIBUTION, CAMPAIGNS, REFERRERS, CREDITS

    @Builder.Default
    private String format = "CSV"; // CSV, JSON

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endDate;

    private Long companyId;

    private Long campaignId;
}

