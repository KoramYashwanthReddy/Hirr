package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportExportRequestDto {

    private String reportType; // OPERATIONAL_SUMMARY, RESOLUTION_PERFORMANCE, FINANCIAL_OUTCOMES, VERIFICATION_STATUS
    private ReportFilterDto filters;
    private String format; // CSV, JSON
}
