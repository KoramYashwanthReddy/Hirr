package com.hyrrapp.modules.analytics.dto;

import com.hyrrapp.modules.application.entity.EmploymentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmploymentTypeAnalyticsResponse {
    private EmploymentType employmentType;
    private long applicationCount;
    private long offerCount;
    private BigDecimal offerRate;
}
