package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityScenarioDto {
    private Long id;
    private String scenarioId;
    private String scenarioCode;
    private String title;
    private String category;
    private String severity;
    private String recoveryStrategy;
    private String primaryRunbookId;
    private Instant lastDrillAt;
    private String testedStatus;
}
