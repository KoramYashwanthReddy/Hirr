package com.hyrrapp.modules.support.analytics.intelligence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossDomainIntelligenceDto {
    private Map<String, Double> slaBreachVsAvgCsat;
    private Map<String, Double> escalatedVsAvgResolutionDuration;
    private Map<String, Double> reopenedVsAvgCsat;
    private Map<String, Long> topRepeatContactCategories;
    private String descriptiveNotice;
}

