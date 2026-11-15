package com.hyrrapp.modules.support.analytics.executive.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.executive.dto.*;

import java.time.Instant;
import java.util.List;

public interface SupportExecutiveDashboardExportService {

    ExecutiveDashboardOverviewDto getExecutiveOverview(String preset, Instant startDate, Instant endDate, String companyId, String authorizedCompanyScope);

    List<CompanySupportHealthDto> getCompanyHealthCards(String authorizedCompanyScope);

    CompanySupportReportResponse getCompanyReport(CompanySupportReportRequest request, String authorizedCompanyScope);

    ExportRequestSummaryDto createExportRequest(CreateExportRequest request, UserPrincipal principal, String authorizedCompanyScope);

    List<ExportRequestSummaryDto> listExportRequests(UserPrincipal principal, String authorizedCompanyScope);

    ExportRequestSummaryDto getExportStatus(String exportId, UserPrincipal principal, String authorizedCompanyScope);

    ExportDownloadDto downloadExport(String exportId, UserPrincipal principal, String authorizedCompanyScope);

    List<ExportAuditLogDto> listExportAuditLogs(String companyScope, String authorizedCompanyScope);

    List<ExecutiveMetricDefinitionDto> getMetricDefinitions();
}

