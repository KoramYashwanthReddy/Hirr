package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request payload for explicitly dismissing or hiding a recommendation item.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationDismissalRequest {

    @NotNull(message = "Recommendation category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target identifier is required")
    @Positive(message = "Target identifier must be a positive integer")
    private Long targetId;

    @Builder.Default
    private FeedbackType feedbackType = FeedbackType.DISMISS;

    @Size(max = 250, message = "Reason cannot exceed 250 characters")
    private String reason;

    private String trackingId;

    @Min(value = 1, message = "Duration must be at least 1 day")
    @Max(value = 365, message = "Duration cannot exceed 365 days")
    private Integer durationDays;
}
