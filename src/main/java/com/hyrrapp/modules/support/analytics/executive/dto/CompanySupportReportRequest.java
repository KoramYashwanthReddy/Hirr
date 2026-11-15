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
public class CompanySupportReportRequest {

    @Builder.Default
    private String reportType = "EXECUTIVE_SUMMARY"; // EXECUTIVE_SUMMARY, OPERATIONAL_PERFORMANCE, SLA_AND_ESCALATION, CUSTOMER_EXPERIENCE, CAPACITY_AND_RECURRING

    @Builder.Default
    private String preset = "LAST_30_DAYS";

    private Instant startDate;
    private Instant endDate;
    private String companyId;
    private String department;
    private String queueId;
    private String teamId;
    private String priority;
    private String category;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;
}
