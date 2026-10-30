package com.hyrrapp.modules.billing.catalog.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageMetricDefinitionDto {
    private String metricKey;
    private String displayName;
    private String description;
    private String measurementUnit;
    private String metricType;
    private String aggregationMethod;
    private Boolean isBillable;
    private Boolean isQuotaLimited;
    private String status;
}

