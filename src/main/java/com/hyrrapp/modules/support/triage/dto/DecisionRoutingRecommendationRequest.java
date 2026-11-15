package com.hyrrapp.modules.support.triage.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionRoutingRecommendationRequest {
    @NotBlank(message = "decision is required (ACCEPTED, REJECTED)")
    private String decision;

    private String decisionNotes;
}

