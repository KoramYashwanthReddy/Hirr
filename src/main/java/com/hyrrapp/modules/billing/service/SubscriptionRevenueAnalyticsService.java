package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.analytics.*;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.RevenueMetricSnapshotEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SubscriptionRevenueAnalyticsService {

    RevenueExecutiveSummaryDto getRevenueSummary(String period, String currency, LocalDate startDate, LocalDate endDate);

    List<RevenueTrendPointDto> getRevenueTrends(String currency, int months);

    List<RevenuePlanBreakdownDto> getRevenueByPlan(String currency);

    List<RevenueIntervalBreakdownDto> getRevenueByInterval(String currency);

    List<RevenueSegmentBreakdownDto> getRevenueBySegment(String currency);

    Page<ContributingSubscriptionDto> getContributingSubscriptions(String currency, Long planId, String status, Pageable pageable);

    List<RevenueMetricSnapshotEntity> getRecentSnapshots(String currency);

    RevenueMetricSnapshotEntity generateSnapshot(RevenueSnapshotGenerateRequest request);

    byte[] exportRevenueReportCsv(String period, String currency, String actorEmail);

    BigDecimal normalizeToMonthly(BigDecimal price, BillingInterval interval);
}
