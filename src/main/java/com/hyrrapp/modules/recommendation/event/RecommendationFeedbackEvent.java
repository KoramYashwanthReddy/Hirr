package com.hyrrapp.modules.recommendation.event;

import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Domain application event emitted whenever recommendation feedback is recorded, updated, dismissed, or restored.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationFeedbackEvent {

    private Long userId;
    private RecommendationCategory category;
    private Long targetId;
    private FeedbackType feedbackType;
    private boolean active;
    private String reason;
    private String trackingId;
    private LocalDateTime timestamp;
}
