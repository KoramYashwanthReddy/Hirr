package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdoptionTrendDto {
    private Long companyId;
    private String metricKey;
    private String period;
    private List<DataPoint> dataPoints;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataPoint {
        private LocalDate date;
        private Double value;
        private boolean isEstimated;
    }
}

