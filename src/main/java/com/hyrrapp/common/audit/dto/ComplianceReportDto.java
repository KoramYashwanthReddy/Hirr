package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditComplianceReportEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceReportDto {
    private String reportId;
    private String reportType;
    private String title;
    private Instant reportingPeriodStart;
    private Instant reportingPeriodEnd;
    private String generatedBy;
    private Long companyId;
    private String companyScope;
    private String filtersJson;
    private String completenessStatus;
    private String verificationStatus;
    private int totalEventsAnalyzed;
    private String contentHash;
    private String summaryJson;
    private String reportFormat;
    private Instant createdAt;

    public static ComplianceReportDto fromEntity(AuditComplianceReportEntity entity) {
        if (entity == null) return null;
        return ComplianceReportDto.builder()
                .reportId(entity.getReportId())
                .reportType(entity.getReportType())
                .title(entity.getTitle())
                .reportingPeriodStart(entity.getReportingPeriodStart())
                .reportingPeriodEnd(entity.getReportingPeriodEnd())
                .generatedBy(entity.getGeneratedBy())
                .companyId(entity.getCompanyId())
                .companyScope(entity.getCompanyScope())
                .filtersJson(entity.getFiltersJson())
                .completenessStatus(entity.getCompletenessStatus())
                .verificationStatus(entity.getVerificationStatus())
                .totalEventsAnalyzed(entity.getTotalEventsAnalyzed())
                .contentHash(entity.getContentHash())
                .summaryJson(entity.getSummaryJson())
                .reportFormat(entity.getReportFormat())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

