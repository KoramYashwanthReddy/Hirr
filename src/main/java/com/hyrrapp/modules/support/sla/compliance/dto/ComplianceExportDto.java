package com.hyrrapp.modules.support.sla.compliance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceExportDto {

    private String exportId;
    private String reportingPeriod;
    private Instant fromTime;
    private Instant toTime;
    private String companyId;
    private String exportedBy;
    private Instant exportedAt;
    private SlaComplianceOverviewDto overview;
    private List<BreachReportItemDto> breachRecords;
    private String format;
    private String csvContent;
}

