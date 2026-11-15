package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CloseIncidentRequest {

    @NotBlank(message = "Closure reason is required")
    private String closureReason;

    private String rootCauseSummary;

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;

    private String lessonsLearned;
}

