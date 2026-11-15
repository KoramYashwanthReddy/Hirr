package com.hyrrapp.modules.support.knowledge.search.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitRecommendationFeedbackRequest {

    @NotBlank(message = "Article ID is required")
    private String articleId;

    private String articleTitle;

    @NotBlank(message = "Context type is required")
    private String contextType;

    @NotBlank(message = "Feedback type is required")
    private String feedbackType; // HELPFUL, NOT_HELPFUL, IRRELEVANT, DEFLECTED_TICKET

    private Integer rating;

    @Size(max = 500, message = "Feedback notes cannot exceed 500 characters")
    private String feedbackNotes;
}

