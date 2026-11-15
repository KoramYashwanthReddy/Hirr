package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditReportExportResponse {

    private Long id;
    private String exportReference;
    private String reportType;
    private String requestedById;
    private String requestedByName;
    private LocalDateTime dateRangeStart;
    private LocalDateTime dateRangeEnd;
    private String filtersAppliedJson;
    private Integer recordCount;
    private String fileFormat;
    private String downloadStatus;
    private String csvContent;
    private LocalDateTime createdAt;
}

