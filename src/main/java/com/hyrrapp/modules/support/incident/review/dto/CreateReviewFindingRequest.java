package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReviewFindingRequest {

    @NotBlank(message = "Finding type is required")
    private String findingType; // ROOT_CAUSE, CONTRIBUTING_FACTOR, TRIGGER, CATALYST, SYSTEMIC_GAP, ORGANIZATIONAL_GAP, UNDETERMINED

    @NotBlank(message = "Category is required")
    private String category; // SOFTWARE_DEFECT, INFRASTRUCTURE_FAILURE, DEPENDENCY_OUTAGE, CONFIG_ERROR, SECURITY_BREACH, HUMAN_ERROR, PROCESS_GAP, CAPACITY_LIMITATION, MONITORING_BLINDSPOT, EXTERNAL_FACTOR, UNKNOWN

    @NotBlank(message = "Description is required")
    private String description;

    private String detailedExplanation;

    private Integer sequenceOrder;

    private String confidenceLevel; // CONFIRMED, PROBABLE, HYPOTHESIS, INCONCLUSIVE

    private Boolean isPrimaryRootCause;

    private String evidenceSummary;
}

