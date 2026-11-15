package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateImpactAssessmentRequest {

    @NotBlank(message = "Assessment summary is required")
    private String summary;

    @Builder.Default
    private String confidenceLevel = "MEDIUM";

    private Long confirmedUserCount;
    private Long estimatedUserCount;
    private String countEstimationMethod;

    @Builder.Default
    private Boolean isUserCountUnknown = false;

    private String limitationsNotes;
}

