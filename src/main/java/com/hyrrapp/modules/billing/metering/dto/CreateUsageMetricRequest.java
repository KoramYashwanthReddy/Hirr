package com.hyrrapp.modules.billing.metering.dto;

import com.hyrrapp.modules.billing.metering.UsageAggregationMethod;
import com.hyrrapp.modules.billing.metering.UsageMetricStatus;
import com.hyrrapp.modules.billing.metering.UsageMetricType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateUsageMetricRequest {

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    @NotBlank(message = "Display name is required")
    private String displayName;

    private String description;

    @NotBlank(message = "Measurement unit is required")
    private String measurementUnit;

    @NotNull(message = "Metric type is required")
    @Builder.Default
    private UsageMetricType metricType = UsageMetricType.EVENT_COUNT;

    @NotNull(message = "Aggregation method is required")
    @Builder.Default
    private UsageAggregationMethod aggregationMethod = UsageAggregationMethod.SUM;

    @Builder.Default
    private Boolean isBillable = true;

    @Builder.Default
    private Boolean isQuotaLimited = true;

    @Builder.Default
    private UsageMetricStatus status = UsageMetricStatus.ACTIVE;
}
