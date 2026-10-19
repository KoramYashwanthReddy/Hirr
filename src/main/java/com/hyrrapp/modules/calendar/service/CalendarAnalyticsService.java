package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.*;

import java.util.List;

public interface CalendarAnalyticsService {

    CalendarBiOverviewDto getBiOverview(CalendarAnalyticsFilter filter, String currentUserEmail);

    List<CalendarTrendPointDto> getTrends(CalendarAnalyticsFilter filter, String currentUserEmail);

    List<InterviewerWorkloadDto> getInterviewerWorkload(CalendarAnalyticsFilter filter, String currentUserEmail);

    CalendarEfficiencyMetricsDto getEfficiencyMetrics(CalendarAnalyticsFilter filter, String currentUserEmail);

    CalendarOperationalHealthDto getOperationalHealth(CalendarAnalyticsFilter filter, String currentUserEmail);

    PageResponse<CalendarDetailedReportRowDto> getDetailedReport(CalendarAnalyticsFilter filter, String currentUserEmail);

    byte[] exportReportCsv(CalendarAnalyticsFilter filter, String currentUserEmail);

    List<CalendarMetricDefinitionDto> getMetricDefinitions();
}
