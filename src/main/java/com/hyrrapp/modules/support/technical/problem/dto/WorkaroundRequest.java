package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkaroundRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    private String applicabilityConditions;

    @NotBlank(message = "Implementation instructions are required")
    private String implementationInstructions;

    private String knownLimitations;
    private String safetyConsiderations;
}
