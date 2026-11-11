package com.hyrrapp.modules.referral.superadmin.audit.dto;

import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceReportSummaryDto {

    private String reportReference;
    private ComplianceReportType reportType;
    private String reportDisplayName;
    private ReportExportFormat exportFormat;
    private Long requestingUserId;
    private String requestingUserEmail;
    private Long companyId;
    private Integer recordCount;
    private String fileChecksumSha256;
    private String status;
    private String disclaimerNotes;
    private LocalDateTime generatedAt;
}

