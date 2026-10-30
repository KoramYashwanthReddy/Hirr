package com.hyrrapp.modules.candidate.analytics.service;

import com.hyrrapp.modules.candidate.analytics.dto.*;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface CandidateCareerAnalyticsService {

    CandidateAnalyticsOverviewDto getOverview(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd);

    ApplicationFunnelMetricsDto getApplicationFunnel(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd);

    InterviewAnalyticsSummaryDto getInterviewAnalytics(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd);

    ResponseTimeMetricsDto getResponseTimeMetrics(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd);

    List<TimeSeriesDataPointDto> getTimeSeries(Long userId, int lookbackMonths);

    PeriodComparisonDto comparePeriods(Long userId, String periodA, String periodB);

    AnalyticsDrillDownPageDto getDrillDown(Long userId, String stageOrStatus, Pageable pageable);

    byte[] exportAnalyticsCsv(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd);

    CandidateAnalyticsPreferencesDto getPreferences(Long userId);

    CandidateAnalyticsPreferencesDto updatePreferences(Long userId, CandidateAnalyticsPreferencesDto dto);

    AnalyticsEntitlementsDto getEntitlements(Long userId);
}

