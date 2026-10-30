package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationFunnelStageDto {
    private String stageKey;
    private String stageLabel;
    private int order;
    private long count;
    private double percentageOfTotal;
    private double conversionFromPrevious;
    private long dropOffCount;
    private Double avgDaysInStage;
}

