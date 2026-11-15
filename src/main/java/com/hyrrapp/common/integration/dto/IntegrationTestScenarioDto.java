package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationTestScenarioDto {
    private String scenarioId;
    private String suiteId;
    private String integrationBoundary;
    private String scenarioName;
    private String status;
    private Long durationMs;
    private String requestPayload;
    private String expectedOutcome;
    private String actualOutcome;
    private Integer assertionsPassed;
    private Integer assertionsFailed;
    private String details;
    private OffsetDateTime executedAt;
}

