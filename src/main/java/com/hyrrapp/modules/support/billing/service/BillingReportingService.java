package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;

import java.util.List;

public interface BillingReportingService {

    OperationalCaseSummaryDto getOperationalCaseSummary(ReportFilterDto filter, UserPrincipal principal);

    ResolutionPerformanceDto getResolutionPerformanceMetrics(ReportFilterDto filter, UserPrincipal principal);

    FinancialCaseOutcomesDto getFinancialCaseOutcomes(ReportFilterDto filter, UserPrincipal principal);

    List<FinancialAmountSummaryDto> getFinancialAmountSummaries(ReportFilterDto filter, UserPrincipal principal);

    byte[] exportReportToCsv(ReportFilterDto filter, String reportType, UserPrincipal principal);
}
