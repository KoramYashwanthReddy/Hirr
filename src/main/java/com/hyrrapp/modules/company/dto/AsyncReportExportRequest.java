package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AsyncReportExportRequest {

    @NotBlank(message = "reportType is required (e.g. CASES, SLA, REVIEWERS)")
    private String reportType;

    @Builder.Default
    private String format = "CSV";

    private VerificationReportFilter filter;
}
