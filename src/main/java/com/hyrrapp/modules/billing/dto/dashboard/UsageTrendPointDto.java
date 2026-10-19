package com.hyrrapp.modules.billing.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageTrendPointDto {
    private String dateLabel;
    private String metricKey;
    private BigDecimal quantity;
}
