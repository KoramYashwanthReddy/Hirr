package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExperimentGuardrailReportDto {

    private Double observedP95LatencyMs;
    private Double p95LatencyThresholdMs;
    private Boolean latencyPassed;

    private Double observedErrorRate;
    private Double maxErrorRateThreshold;
    private Boolean errorRatePassed;

    private Double observedDismissalRate;
    private Double maxDismissalRateThreshold;
    private Boolean dismissalRatePassed;

    private Boolean allGuardrailsPassed;
    private String breachDetails;
}
