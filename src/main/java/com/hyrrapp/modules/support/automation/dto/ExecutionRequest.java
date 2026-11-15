package com.hyrrapp.modules.support.automation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutionRequest {

    @NotBlank(message = "targetEntityReference is required (e.g. ticket publicReference)")
    private String targetEntityReference;

    @Builder.Default
    private String executionMode = "MANUAL_RUN"; // MANUAL_RUN, DRY_RUN

    private String triggerType; // Optional, overrides default event trigger
}

