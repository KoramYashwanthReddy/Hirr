package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationTestSuiteDto {
    private String suiteId;
    private String suiteName;
    private String targetBoundary;
    private String status;
    private Integer totalScenarios;
    private Integer passedScenarios;
    private Integer failedScenarios;
    private Long durationMs;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private String executedBy;
    private String summary;
    private List<IntegrationTestScenarioDto> scenarios;
}

