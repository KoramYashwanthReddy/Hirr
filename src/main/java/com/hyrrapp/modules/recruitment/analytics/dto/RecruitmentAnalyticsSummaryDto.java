package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentAnalyticsSummaryDto {

    private Map<String, Object> metrics;
    private Map<String, Double> conversions;
    private Long companyId;
    private String period;
}

