package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForecastEvaluationResponse {

    private String method;
    private String baselineMethod;
    private int trainWindowDays;
    private int testWindowDays;
    private Double mae;
    private Double rmse;
    private Double wapePercent;

    private Double baselineMae;
    private Double baselineRmse;
    private Double baselineWapePercent;

    private List<EvaluationPairDto> evaluationPoints;
    private List<String> limitations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EvaluationPairDto {
        private String date;
        private double actual;
        private double predicted;
        private double baseline;
    }
}

