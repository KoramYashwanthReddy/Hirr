package com.hyrrapp.modules.billing.metering;

import com.hyrrapp.modules.billing.metering.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

public interface UsageMeteringService {

    UsageRecordDto recordUsage(RecordUsageRequest request);

    UsageRecordDto recordUsageAuthoritative(
            Long billingAccountId,
            Long companyId,
            Long userId,
            String metricKey,
            long quantity,
            String sourceType,
            String sourceEventId,
            String idempotencyKey,
            String resourceId
    );

    UsageAdjustmentDto createAdjustment(CreateUsageAdjustmentRequest request, String actorEmail);

    List<UsageMetricDto> getAllMetrics();

    List<UsageMetricDto> getActiveMetrics();

    UsageMetricDto getMetric(String metricKey);

    UsageMetricDto createOrUpdateMetric(CreateUsageMetricRequest request, String actorEmail);

    Page<UsageRecordDto> getHistoricalUsage(Long billingAccountId, String metricKey, Pageable pageable);

    Map<String, Object> getOperationalStats();
}
