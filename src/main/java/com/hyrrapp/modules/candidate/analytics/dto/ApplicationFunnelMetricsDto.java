package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationFunnelMetricsDto {
    private Long candidateId;
    private String timeWindow;
    private long totalApplications;
    private List<ApplicationFunnelStageDto> stages;
    private double overallFunnelConversionRate; // (Hired / Applied) * 100
    private String keyStageDropOff; // Stage with greatest absolute or relative drop-off
    private LocalDateTime calculatedAt;
    private String calculationExplanation;
}

