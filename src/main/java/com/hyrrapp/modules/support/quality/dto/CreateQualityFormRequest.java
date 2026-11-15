package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateQualityFormRequest {

    @NotBlank(message = "name is required")
    private String name;

    private String description;

    private String applicableCategory; // ALL, TECHNICAL, BILLING, GENERAL

    private String reviewType; // POST_RESOLUTION, IN_FLIGHT, ESCALATION, ACCURACY_AUDIT

    private String scoringModel; // WEIGHTED_PERCENTAGE

    private Double passThreshold;

    private List<CreateCriterionRequest> criteria;
}

