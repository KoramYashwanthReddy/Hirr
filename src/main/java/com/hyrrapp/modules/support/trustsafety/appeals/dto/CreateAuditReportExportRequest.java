package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAuditReportExportRequest {

    @NotBlank(message = "Report type is required")
    private String reportType; // APPEALS_SUMMARY, INVESTIGATIONS_METRICS, ENFORCEMENT_AUDIT, EVIDENCE_INTEGRITY_AUDIT, FULL_OPERATIONAL_QUALITY

    private LocalDateTime dateRangeStart;

    private LocalDateTime dateRangeEnd;

    private String filtersAppliedJson;

    @Builder.Default
    private String fileFormat = "CSV";
}

