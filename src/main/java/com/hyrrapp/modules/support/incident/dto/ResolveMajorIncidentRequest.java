package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveMajorIncidentRequest {

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;

    @Builder.Default
    private String resolutionType = "PERMANENT_FIX";

    private Long expectedVersion;
}

