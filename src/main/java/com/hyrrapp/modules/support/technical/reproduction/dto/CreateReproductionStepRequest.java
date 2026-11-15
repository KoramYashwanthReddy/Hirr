package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReproductionStepRequest {
    private Integer stepOrder;

    @NotBlank(message = "actionPerformed is required")
    private String actionPerformed;

    private String inputPrecondition;

    @NotBlank(message = "expectedBehavior is required")
    private String expectedBehavior;

    @NotBlank(message = "observedBehavior is required")
    private String observedBehavior;

    private String evidenceReferenceId;

    private String notes;
}

