package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloAlertRuleDto {
    private Long id;
    private String ruleId;
    private String sloId;
    private String name;
    private String alertType;
    private String severity;
    private Integer windowMinutes;
    private BigDecimal burnRateThreshold;
    private Integer cooldownMinutes;
    private String runbookUrl;
    private Boolean isEnabled;
    private Instant createdAt;
}

