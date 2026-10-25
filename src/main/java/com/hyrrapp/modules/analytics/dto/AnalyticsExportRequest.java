package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsExportRequest {
    @Builder.Default
    private String exportType = "RECRUITMENT"; // RECRUITMENT, COMPANY, PLATFORM, CANDIDATE, USAGE
    @Builder.Default
    private String format = "CSV";
    private LocalDate from;
    private LocalDate to;
    private Long jobId;
    private String status;
}
