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
public class CreateExportRequest {

    @Builder.Default
    private String reportType = "EXECUTIVE_SUMMARY";

    @Builder.Default
    private String format = "CSV"; // CSV, JSON

    @Builder.Default
    private String preset = "LAST_30_DAYS";

    private Instant startDate;
    private Instant endDate;
    private String companyId;
    private String companyScope;
    private String department;
    private String queueId;
    private String teamId;
    private String priority;
    private String category;
}
