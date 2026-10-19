package com.hyrrapp.modules.billing.metering.dto;

import com.hyrrapp.modules.billing.metering.UsageAggregationMethod;
import com.hyrrapp.modules.billing.metering.UsageMetricStatus;
import com.hyrrapp.modules.billing.metering.UsageMetricType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageMetricDto {

    private Long id;
    private String metricKey;
    private String displayName;
    private String description;
    private String measurementUnit;
    private UsageMetricType metricType;
    private UsageAggregationMethod aggregationMethod;
    private Boolean isBillable;
    private Boolean isQuotaLimited;
    private UsageMetricStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
