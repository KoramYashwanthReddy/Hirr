package com.hyrrapp.modules.support.sla.compliance.service;

import com.hyrrapp.modules.support.sla.compliance.dto.*;

import java.time.Instant;
import java.util.List;

public interface SlaComplianceAnalyticsService {

    SlaComplianceOverviewDto getComplianceOverview(String period, Instant fromTime, Instant toTime, String companyId, String callerCompanyScope);

    SlaMetricBreakdownDto getFirstResponseCompliance(Instant fromTime, Instant toTime, String companyId, String callerCompanyScope);

    SlaMetricBreakdownDto getResolutionCompliance(Instant fromTime, Instant toTime, String companyId, String callerCompanyScope);

    List<BreachReportItemDto> listBreachRecords(String period, Instant fromTime, Instant toTime, String companyId, String queueId, String priority, int page, int size, String callerCompanyScope);

    ComplianceExportDto exportComplianceReport(String period, Instant fromTime, Instant toTime, String companyId, String format, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);
}

