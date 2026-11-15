package com.hyrrapp.modules.support.trustsafety.appeals.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.AuditReportExportResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.CreateAuditReportExportRequest;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.TrustSafetyAuditOverviewDto;

import java.time.LocalDateTime;

public interface TrustSafetyAuditReportingService {

    TrustSafetyAuditOverviewDto getOperationalOverview(LocalDateTime startDate, LocalDateTime endDate, UserPrincipal principal);

    AuditReportExportResponse generateReportExport(CreateAuditReportExportRequest request, UserPrincipal principal);
}

