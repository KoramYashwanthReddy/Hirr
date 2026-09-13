package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.analytics.dto.MonthlyReportResponse;
import com.hyrrapp.modules.analytics.dto.PerformanceReportResponse;

public interface ReportService {

    MonthlyReportResponse getMonthlyReport(int year, int month, String userEmail);

    PerformanceReportResponse getPerformanceReport(AnalyticsFilterRequest filter, String userEmail);

    byte[] exportApplicationsCsv(AnalyticsFilterRequest filter, String userEmail);
}
