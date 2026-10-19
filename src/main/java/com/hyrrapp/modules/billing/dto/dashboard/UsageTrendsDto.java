package com.hyrrapp.modules.billing.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageTrendsDto {
    private Long billingAccountId;
    private Long companyId;
    private String range;
    private List<String> metricKeys;
    private List<String> labels;
    private Map<String, List<BigDecimal>> series;
    private List<UsageTrendPointDto> points;
}
