package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.retention.*;
import com.hyrrapp.modules.billing.entity.RetentionMetricSnapshotEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface SubscriptionRetentionAnalyticsService {

    RetentionExecutiveSummaryDto getExecutiveSummary(String period, String currency, LocalDate startDate, LocalDate endDate);

    CohortMatrixDto getCohortRetentionMatrix(String cohortType, int lookbackMonths);

    RenewalPerformanceDto getRenewalPerformance(String period);

    List<PlanChurnBreakdownDto> getChurnByPlan(String currency);

    List<SegmentChurnBreakdownDto> getChurnBySegment(String currency);

    Page<ChurnedSubscriberDrilldownDto> getChurnedSubscribersDrilldown(String status, Pageable pageable);

    List<RetentionMetricSnapshotEntity> getRecentSnapshots();

    RetentionMetricSnapshotEntity generateSnapshot(RetentionSnapshotGenerateRequest request);

    byte[] exportRetentionReportCsv(String period, String currency, String actorEmail);
}
