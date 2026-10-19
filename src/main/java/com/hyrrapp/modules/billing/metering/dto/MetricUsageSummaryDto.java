package com.hyrrapp.modules.billing.metering.dto;

import com.hyrrapp.modules.billing.metering.UsageMetricType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetricUsageSummaryDto {

    private String metricKey;
    private String displayName;
    private String measurementUnit;
    private UsageMetricType metricType;
    private BigDecimal currentUsage;
    private Long configuredLimit; // -1 for unlimited
    private boolean unlimited;
    private BigDecimal remainingUsage;
    private Double percentConsumed;
    private boolean quotaExceeded;
    private LocalDateTime lastRecordedAt;
}
