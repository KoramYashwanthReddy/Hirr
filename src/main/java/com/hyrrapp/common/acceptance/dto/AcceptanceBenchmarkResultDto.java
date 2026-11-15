package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceBenchmarkResultDto {
    private String benchmarkId;
    private String workflow;
    private Integer sampleCount;
    private Integer concurrencyLevel;
    private Double p50Ms;
    private Double p95Ms;
    private Double p99Ms;
    private Double targetBudgetMs;
    private Boolean withinBudget;
    private Double errorRate;
    private String notes;
}

