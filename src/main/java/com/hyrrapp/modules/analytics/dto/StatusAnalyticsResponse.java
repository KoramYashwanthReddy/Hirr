package com.hyrrapp.modules.analytics.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatusAnalyticsResponse {
    private ApplicationStatus status;
    private long count;
    private BigDecimal percentage;
}
