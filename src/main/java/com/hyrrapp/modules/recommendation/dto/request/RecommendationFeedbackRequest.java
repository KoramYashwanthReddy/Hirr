package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Payload submitted when a user or recruiter reacts to, saves, dismisses, or provides feedback on a recommendation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationFeedbackRequest {

    @NotNull(message = "Recommendation category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target identifier is required")
    @Positive(message = "Target identifier must be a positive integer")
    private Long targetId;

    @NotNull(message = "Feedback type is required")
    private FeedbackType feedbackType;

    @Size(max = 250, message = "Reason cannot exceed 250 characters")
    private String reason;

    private String recommendationTrackingId;

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
}
