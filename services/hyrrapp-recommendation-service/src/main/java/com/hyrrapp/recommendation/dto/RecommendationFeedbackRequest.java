package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.FeedbackType;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationFeedbackRequest {

    @NotNull(message = "Category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target ID is required")
    private Long targetId;

    @NotNull(message = "Feedback type is required")
    private FeedbackType feedbackType;

    private String reason;
    private String trackingId;
    private Long companyId;
}
