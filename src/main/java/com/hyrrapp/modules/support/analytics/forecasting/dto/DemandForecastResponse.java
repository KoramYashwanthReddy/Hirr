package com.hyrrapp.modules.support.analytics.forecasting.dto;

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
public class DemandForecastResponse {

    private String forecastingMethod;
    private int horizonDays;
    private String interval;
    private String dimension;
    private int historicalSampleSizeDays;
    private boolean predictionIntervalCalibrated;
    private String dataCompleteness;

    private List<ObservationPointDto> historicalObservations;
    private List<ForecastPointDto> forecastPoints;
    private Map<String, List<ForecastPointDto>> dimensionForecasts;
    private List<String> limitations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ObservationPointDto {
        private String date;
        private long actualDemand;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForecastPointDto {
        private String date;
        private double predictedDemand;
        private Double lowerBound;
        private Double upperBound;
    }
}

