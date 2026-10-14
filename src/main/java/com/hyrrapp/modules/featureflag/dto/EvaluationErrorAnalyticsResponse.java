package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationErrorAnalyticsResponse {

    private long totalErrors;
    private double errorRatePercentage;
    private Map<String, Long> errorReasonDistribution;
    private List<EvaluationEventItemDto> recentErrors;
}
