package com.hyrrapp.modules.referral.superadmin.audit.dto;

import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceReportRequestDto {

    @NotNull(message = "Report type is required")
    private ComplianceReportType reportType;

    @Builder.Default
    private ReportExportFormat exportFormat = ReportExportFormat.CSV;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toDate;

    private Long companyId;
    private ReferralAuditEventCategory category;
    private String notes;

    @Builder.Default
    private Integer limit = 5000;
}

