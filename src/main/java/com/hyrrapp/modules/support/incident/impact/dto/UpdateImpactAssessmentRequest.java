package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateImpactAssessmentRequest {

    private String summary;
    private String confidenceLevel;
    private Long confirmedUserCount;
    private Long estimatedUserCount;
    private String countEstimationMethod;
    private Boolean isUserCountUnknown;
    private String limitationsNotes;

    @NotNull(message = "Expected version is required for concurrency control")
    private Long expectedVersion;
}

