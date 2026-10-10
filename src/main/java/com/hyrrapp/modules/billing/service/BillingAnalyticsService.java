package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.BillingAnalyticsSummaryDTO;
import com.hyrrapp.modules.billing.dto.PlanPerformanceDTO;
import com.hyrrapp.modules.billing.dto.RevenueTimeSeriesPointDTO;

import java.util.List;
import java.util.Map;

public interface BillingAnalyticsService {

    BillingAnalyticsSummaryDTO getAnalyticsSummary(String period, String startDateStr, String endDateStr, boolean compare);

    List<RevenueTimeSeriesPointDTO> getTimeSeries(String period, String startDateStr, String endDateStr);

    List<PlanPerformanceDTO> getPlanPerformance(String startDateStr, String endDateStr);

    Map<String, Object> getUsageAnalytics();

    byte[] exportAnalyticsCsv(String period, String startDateStr, String endDateStr, String actorEmail);
}
