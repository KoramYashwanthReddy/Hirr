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
public class CreatePostReviewRequest {

    @NotBlank(message = "Root cause analysis is required")
    private String rootCauseAnalysis;

    private String detectionEffectiveness;

    private String responseEffectiveness;

    private String preventiveActions;

    private String lessonsLearned;
}

