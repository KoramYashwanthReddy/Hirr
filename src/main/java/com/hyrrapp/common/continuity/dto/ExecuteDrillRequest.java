package com.hyrrapp.common.continuity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteDrillRequest {

    @NotBlank(message = "scenarioCode is required")
    private String scenarioCode;

    @NotBlank(message = "runbookId is required")
    private String runbookId;

    @Builder.Default
    private String targetEnvironment = "ISOLATED_SANDBOX";

    @NotBlank(message = "backupReference is required")
    private String backupReference;

    private Integer durationSeconds;
    private Integer rtoAchievedSeconds;
    private Integer rpoAchievedSeconds;
    private String notes;
}
