package com.hyrrapp.common.performance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunBenchmarkRequest {

    @NotBlank(message = "workloadProfile is required")
    private String workloadProfile; // SMOKE, LOAD, STRESS, SPIKE, ENDURANCE

    private String targetEndpoint;

    @Positive
    private Integer concurrencyLevel;

    @Positive
    private Integer totalRequests;
}

