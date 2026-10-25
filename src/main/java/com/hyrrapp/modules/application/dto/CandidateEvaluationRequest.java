package com.hyrrapp.modules.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEvaluationRequest {

    private String stage;

    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating cannot exceed 5")
    private Integer rating;

    private String recommendation; // STRONG_HIRE, HIRE, NEUTRAL, DO_NOT_HIRE, STRONG_NO

    private String summaryNotes;

    @Min(value = 0, message = "Technical score must be at least 0")
    @Max(value = 100, message = "Technical score cannot exceed 100")
    private Integer technicalScore;

    @Min(value = 0, message = "Cultural score must be at least 0")
    @Max(value = 100, message = "Cultural score cannot exceed 100")
    private Integer culturalScore;

    private String strengths;

    private String weaknesses;
}
